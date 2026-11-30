const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  OTP_EXPIRY_MS,
  RESEND_COOLDOWN_MS,
  MAX_ATTACHMENT_BATCH_SIZE,
  validateName,
  validateEmail,
  validateStrongPassword,
  validateGender,
  validateDateOfBirth,
  validateUsername,
  generateSixDigitOtp,
  generateSaltHex,
  hashOtp,
  maskEmailAddress,
  evaluateOtpChallengeVerification,
  evaluateResendEligibility,
  validateAttachmentBatch,
} = require("../authCore");

const TEST_SECRET = "0123456789abcdef0123456789abcdef";

test("Validators: enforce 18+ minimum age and strict calendar dates", () => {
  const fixedNow = new Date(Date.UTC(2026, 10, 29)); // 2026-11-29
  assert.equal(validateDateOfBirth("29/11/2008", fixedNow), null);
  assert.match(
    validateDateOfBirth("30/11/2008", fixedNow),
    /at least 18 years old/i
  );
  assert.match(
    validateDateOfBirth("31/02/2000", fixedNow),
    /valid calendar date/i
  );
  assert.match(
    validateDateOfBirth("01/01/2030", fixedNow),
    /future/i
  );
});

test("Validators: enforce strong password, gender allowlist, and username charset", () => {
  assert.equal(validateName("A"), "Name must be at least 2 characters.");
  assert.equal(validateEmail("bad@domain"), "Enter a valid email address.");
  assert.equal(validateStrongPassword("weakpass1"), "Include at least one uppercase letter.");
  assert.equal(validateStrongPassword("ValidPass1"), null);

  assert.equal(validateGender("Male"), null);
  assert.equal(validateGender("Unknown"), "Please select a valid gender option.");

  assert.equal(validateUsername("alex_morgan"), null);
  assert.match(validateUsername("ab"), /at least 5/i);
  assert.match(validateUsername("alex morgan"), /Spaces are not allowed/i);
  assert.match(validateUsername("alex@morgan"), /Only letters, numbers, and underscores/i);
});

test("OTP security: HMAC hashing, timing-safe match, 5m expiry, 5-attempt lockout, single-use", () => {
  const otp = generateSixDigitOtp();
  assert.match(otp, /^\d{6}$/);
  const salt = generateSaltHex();
  const target = "user@example.com";
  const otpHash = hashOtp({
    otp,
    salt,
    purpose: "SIGNUP",
    targetKey: target,
    secret: TEST_SECRET,
  });

  // Never plaintext in hash
  assert.notEqual(otpHash, otp);
  assert.equal(otpHash.length, 64);

  const now = 1_700_000_000_000;
  const baseChallenge = {
    purpose: "SIGNUP",
    targetEmailNormalized: target,
    otpHash,
    otpSalt: salt,
    attempts: 0,
    maxAttempts: 5,
    expiresAtMs: now + OTP_EXPIRY_MS,
    used: false,
    invalidated: false,
    isDecoy: false,
  };

  // Wrong OTP increments attempts
  const wrong = evaluateOtpChallengeVerification({
    challenge: baseChallenge,
    otpInput: otp === "000000" ? "111111" : "000000",
    purpose: "SIGNUP",
    secret: TEST_SECRET,
    nowMs: now + 1000,
  });
  assert.equal(wrong.ok, false);
  assert.equal(wrong.incrementAttempts, true);
  assert.equal(wrong.nextAttempts, 1);
  assert.equal(wrong.code, "invalid-argument");

  // Lockout on 5th wrong attempt
  const fifthWrong = evaluateOtpChallengeVerification({
    challenge: { ...baseChallenge, attempts: 4 },
    otpInput: otp === "000000" ? "111111" : "000000",
    purpose: "SIGNUP",
    secret: TEST_SECRET,
    nowMs: now + 1000,
  });
  assert.equal(fifthWrong.ok, false);
  assert.equal(fifthWrong.code, "resource-exhausted");

  // Purpose mismatch rejected
  const wrongPurpose = evaluateOtpChallengeVerification({
    challenge: baseChallenge,
    otpInput: otp,
    purpose: "FORGOT_PASSWORD",
    secret: TEST_SECRET,
    nowMs: now + 1000,
  });
  assert.equal(wrongPurpose.ok, false);

  // Expiry rejected
  const expired = evaluateOtpChallengeVerification({
    challenge: baseChallenge,
    otpInput: otp,
    purpose: "SIGNUP",
    secret: TEST_SECRET,
    nowMs: now + OTP_EXPIRY_MS + 1,
  });
  assert.equal(expired.ok, false);
  assert.equal(expired.code, "deadline-exceeded");

  // Valid OTP succeeds
  const valid = evaluateOtpChallengeVerification({
    challenge: baseChallenge,
    otpInput: otp,
    purpose: "SIGNUP",
    secret: TEST_SECRET,
    nowMs: now + 5000,
  });
  assert.equal(valid.ok, true);

  // Used challenge rejected (single-use)
  const reused = evaluateOtpChallengeVerification({
    challenge: { ...baseChallenge, used: true },
    otpInput: otp,
    purpose: "SIGNUP",
    secret: TEST_SECRET,
    nowMs: now + 6000,
  });
  assert.equal(reused.ok, false);
});

test("Resend OTP: enforces 60s cooldown and rate window", () => {
  const now = 1_700_000_000_000;
  const challenge = {
    used: false,
    invalidated: false,
    lastSentAtMs: now,
    resendCount: 1,
    resendWindowStartMs: now,
  };

  const tooSoon = evaluateResendEligibility(challenge, now + 30_000);
  assert.equal(tooSoon.ok, false);
  assert.equal(tooSoon.code, "resource-exhausted");

  const allowed = evaluateResendEligibility(challenge, now + RESEND_COOLDOWN_MS);
  assert.equal(allowed.ok, true);
  assert.equal(allowed.nextResendCount, 2);

  const capped = evaluateResendEligibility(
    { ...challenge, resendCount: 5 },
    now + RESEND_COOLDOWN_MS
  );
  assert.equal(capped.ok, false);
  assert.equal(capped.code, "resource-exhausted");
});

test("Mask email obscures local part while keeping domain", () => {
  assert.equal(maskEmailAddress("alex.morgan@example.com"), "al*****@example.com");
  assert.equal(maskEmailAddress("ab@example.com"), "a***@example.com");
});

test("Attachment batch validator enforces max 25 items and View Once media rules", () => {
  const validItem = (idx) => ({
    messageType: "IMAGE",
    mediaUrl: `https://firebasestorage.googleapis.com/v0/b/soulmate/o/photo_${idx}.jpg`,
    storagePath: `chat_media/chat1/uid1/photo_${idx}.jpg`,
    fileName: `photo_${idx}.jpg`,
    mimeType: "image/jpeg",
    fileSizeBytes: 12000,
  });

  const emptyRes = validateAttachmentBatch([], false);
  assert.equal(emptyRes.ok, false);

  const twentyFive = Array.from({ length: MAX_ATTACHMENT_BATCH_SIZE }, (_, idx) => validItem(idx));
  assert.equal(validateAttachmentBatch(twentyFive, false).ok, true);
  assert.equal(validateAttachmentBatch(twentyFive, true).ok, true);

  const twentySix = Array.from({ length: 26 }, (_, idx) => validItem(idx));
  const overflowRes = validateAttachmentBatch(twentySix, false);
  assert.equal(overflowRes.ok, false);
  assert.match(overflowRes.message, /Maximum 25 items/i);

  const viewOnceDocRes = validateAttachmentBatch(
    [
      {
        messageType: "DOCUMENT",
        mediaUrl: "https://firebasestorage.googleapis.com/v0/b/soulmate/o/doc.pdf",
        storagePath: "chat_media/chat1/uid1/doc.pdf",
        fileName: "doc.pdf",
        mimeType: "application/pdf",
        fileSizeBytes: 24000,
      },
    ],
    true
  );
  assert.equal(viewOnceDocRes.ok, false);
  assert.match(viewOnceDocRes.message, /photos and videos/i);
});
