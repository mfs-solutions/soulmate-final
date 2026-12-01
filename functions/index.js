const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret, defineString } = require("firebase-functions/params");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");
const nodemailer = require("nodemailer");

const {
  OTP_EXPIRY_MS,
  TOKEN_EXPIRY_MS,
  RESEND_COOLDOWN_MS,
  MAX_OTP_ATTEMPTS,
  normalizeEmail,
  normalizeUsername,
  validateName,
  validateEmail,
  validateStrongPassword,
  validateGender,
  validateDateOfBirth,
  validateUsername,
  validateOtpFormat,
  generateSixDigitOtp,
  generateRandomTokenHex,
  generateSaltHex,
  hashOtp,
  hashToken,
  timingSafeHexEquals,
  maskEmailAddress,
  evaluateOtpChallengeVerification,
  evaluateResendEligibility,
  validateAttachmentBatch,
} = require("./authCore");

const DEFAULT_DATABASE_ID =
  "ai-studio-android-soulmate-d6016722-e8ba-4fb7-bb2e-03d4642ca560";

const otpHmacSecret = defineSecret("OTP_HMAC_SECRET");
const firebaseWebApiKey = defineSecret("IDENTITY_TOOLKIT_API_KEY");
const smtpUser = defineSecret("SMTP_USER");
const smtpPass = defineSecret("SMTP_PASS");
const smtpHost = defineString("SMTP_HOST", { default: "" });
const smtpPort = defineString("SMTP_PORT", { default: "587" });
const smtpSecure = defineString("SMTP_SECURE", { default: "false" });
const smtpFrom = defineString("SMTP_FROM", { default: "Soulmate <no-reply@soulmate.app>" });
const firestoreDatabaseIdParam = defineString("FIRESTORE_DATABASE_ID", {
  default: DEFAULT_DATABASE_ID,
});

function getFirebaseServices() {
  const app = getApps().length > 0 ? getApps()[0] : initializeApp();
  const databaseId =
    process.env.FIRESTORE_DATABASE_ID ||
    firestoreDatabaseIdParam.value() ||
    DEFAULT_DATABASE_ID;
  const db = getFirestore(app, databaseId);
  const auth = getAuth(app);
  const storageBucket =
    process.env.FIREBASE_STORAGE_BUCKET || "soulmate-9de56.firebasestorage.app";
  const bucket = getStorage(app).bucket(storageBucket);
  return { app, db, auth, bucket };
}

function getOtpPepper() {
  const secretVal = process.env.OTP_HMAC_SECRET || otpHmacSecret.value();
  if (!secretVal || secretVal.length < 16) {
    throw new HttpsError(
      "failed-precondition",
      "Verification service security key is not configured."
    );
  }
  return secretVal;
}

async function sendOtpEmail({ toEmail, recipientName, otp, purpose }) {
  const host = process.env.SMTP_HOST || smtpHost.value();
  const user = process.env.SMTP_USER || smtpUser.value();
  const pass = process.env.SMTP_PASS || smtpPass.value();
  const from = process.env.SMTP_FROM || smtpFrom.value() || "Soulmate <no-reply@soulmate.app>";
  const port = Number.parseInt(process.env.SMTP_PORT || smtpPort.value() || "587", 10);
  const secure = (process.env.SMTP_SECURE || smtpSecure.value() || "false") === "true";

  if (!host || !user || !pass) {
    throw new HttpsError(
      "unavailable",
      "Email verification delivery service is not configured yet."
    );
  }

  const transporter = nodemailer.createTransport({
    host,
    port,
    secure,
    // Port 587 uses STARTTLS, so require the TLS upgrade when implicit TLS is off.
    requireTLS: !secure,
    auth: { user, pass },
  });

  const isSignup = purpose === "SIGNUP";
  const subject = isSignup
    ? "Your Soulmate verification code"
    : "Your Soulmate password reset code";
  const greeting = recipientName ? `Hi ${recipientName},` : "Hi,";
  const actionLine = isSignup
    ? "Use the 6-digit verification code below to verify your email address for Soulmate."
    : "Use the 6-digit verification code below to reset your Soulmate password.";

  const textBody = [
    greeting,
    "",
    actionLine,
    "",
    `Verification code: ${otp}`,
    "",
    "This code expires in 5 minutes and can only be used once.",
    "If you did not request this, you can safely ignore this email.",
  ].join("\n");

  const htmlBody = `
    <div style="font-family:Arial,sans-serif;background:#0D0E1B;color:#F8F7FC;padding:28px;border-radius:16px;max-width:480px;margin:auto;">
      <h2 style="margin:0 0 12px;color:#00BF63;">Soulmate</h2>
      <p style="margin:0 0 12px;color:#F8F7FC;">${greeting}</p>
      <p style="margin:0 0 20px;color:#A6A4C2;">${actionLine}</p>
      <div style="background:#151426;border:1px solid #333154;border-radius:12px;padding:18px;text-align:center;font-size:32px;letter-spacing:8px;font-weight:bold;color:#FFFFFF;">
        ${otp}
      </div>
      <p style="margin:18px 0 0;font-size:13px;color:#A6A4C2;">
        This code expires in 5 minutes and can only be used once. If you didn't request this, please ignore this email.
      </p>
    </div>
  `;

  try {
    await transporter.sendMail({
      from,
      to: toEmail,
      subject,
      text: textBody,
      html: htmlBody,
    });
  } catch (err) {
    // Never log OTP value!
    console.error("Failed to dispatch OTP email", { purpose, errorCode: err?.code || "SMTP_ERROR" });
    throw new HttpsError(
      "unavailable",
      "Verification service unavailable. Please try again shortly."
    );
  }
}

async function enforceRateLimit(db, key, maxRequests, windowMs) {
  const nowMs = Date.now();
  const ref = db.collection("auth_rate_limits").doc(key);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const data = snap.exists ? snap.data() : null;
    const windowStartMs = data?.windowStartMs ?? nowMs;
    const inWindow = nowMs - windowStartMs < windowMs;
    const count = inWindow ? Number(data?.count || 0) : 0;
    if (count >= maxRequests) {
      throw new HttpsError(
        "resource-exhausted",
        "Too many requests. Please wait a few minutes and try again."
      );
    }
    tx.set(ref, {
      count: count + 1,
      windowStartMs: inWindow ? windowStartMs : nowMs,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
}

function hashRateKey(prefix, rawKey) {
  const digest = cryptoDigest(rawKey);
  return `${prefix}_${digest}`;
}

function cryptoDigest(val) {
  const crypto = require("node:crypto");
  return crypto.createHash("sha256").update(String(val)).digest("hex").slice(0, 32);
}

const CALL_OPTIONS = {
  region: "us-central1",
  enforceAppCheck: true,
  secrets: [otpHmacSecret, firebaseWebApiKey, smtpUser, smtpPass],
};

/**
 * Step 1: Initiate email signup, validate details, rate-limit, and dispatch single-use 6-digit OTP.
 * Never persists password or plaintext OTP in Firestore.
 */
exports.initiateSignup = onCall(CALL_OPTIONS, async (request) => {
  const { db, auth } = getFirebaseServices();
  const pepper = getOtpPepper();

  const name = String(request.data?.name || "").trim();
  const email = normalizeEmail(request.data?.email);
  const password = String(request.data?.password || "");

  const nameErr = validateName(name);
  if (nameErr) throw new HttpsError("invalid-argument", nameErr);
  const emailErr = validateEmail(email);
  if (emailErr) throw new HttpsError("invalid-argument", emailErr);
  const passwordErr = validateStrongPassword(password);
  if (passwordErr) throw new HttpsError("invalid-argument", passwordErr);

  await enforceRateLimit(db, hashRateKey("signup_email", email), 6, 30 * 60 * 1000);

  let existingUser = null;
  try {
    existingUser = await auth.getUserByEmail(email);
  } catch (err) {
    if (err?.code !== "auth/user-not-found") {
      throw new HttpsError("internal", "Unable to start registration right now.");
    }
  }
  if (existingUser) {
    throw new HttpsError(
      "already-exists",
      "Unable to register with this email address. Please sign in or reset your password."
    );
  }

  // Invalidate prior pending SIGNUP OTP challenges for this email
  const priorSnaps = await db
    .collection("auth_otp_challenges")
    .where("targetEmailNormalized", "==", email)
    .where("purpose", "==", "SIGNUP")
    .where("used", "==", false)
    .where("invalidated", "==", false)
    .get();

  const batch = db.batch();
  priorSnaps.forEach((doc) => {
    batch.update(doc.ref, {
      invalidated: true,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  const challengeId = generateRandomTokenHex(20);
  const otp = generateSixDigitOtp();
  const salt = generateSaltHex(16);
  const otpHash = hashOtp({
    otp,
    salt,
    purpose: "SIGNUP",
    targetKey: email,
    secret: pepper,
  });

  const nowMs = Date.now();
  const challengeRef = db.collection("auth_otp_challenges").doc(challengeId);
  batch.set(challengeRef, {
    purpose: "SIGNUP",
    targetEmailNormalized: email,
    displayName: name,
    otpHash,
    otpSalt: salt,
    attempts: 0,
    maxAttempts: MAX_OTP_ATTEMPTS,
    resendCount: 1,
    resendWindowStartMs: nowMs,
    lastSentAtMs: nowMs,
    expiresAtMs: nowMs + OTP_EXPIRY_MS,
    expiresAt: Timestamp.fromMillis(nowMs + OTP_EXPIRY_MS),
    used: false,
    invalidated: false,
    isDecoy: false,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();

  await sendOtpEmail({
    toEmail: email,
    recipientName: name,
    otp,
    purpose: "SIGNUP",
  });

  return {
    challengeId,
    maskedEmail: maskEmailAddress(email),
    expiresInSeconds: Math.floor(OTP_EXPIRY_MS / 1000),
    cooldownSeconds: Math.floor(RESEND_COOLDOWN_MS / 1000),
  };
});

/**
 * Resend OTP for either SIGNUP or FORGOT_PASSWORD.
 * Enforces 60s cooldown, max resends, and immediately invalidates the prior OTP.
 */
exports.resendOtp = onCall(CALL_OPTIONS, async (request) => {
  const { db } = getFirebaseServices();
  const pepper = getOtpPepper();

  const challengeId = String(request.data?.challengeId || "").trim();
  const purpose = String(request.data?.purpose || "").trim();
  if (!challengeId || (purpose !== "SIGNUP" && purpose !== "FORGOT_PASSWORD")) {
    throw new HttpsError("invalid-argument", "Invalid verification session.");
  }

  const nowMs = Date.now();
  const challengeRef = db.collection("auth_otp_challenges").doc(challengeId);
  const newOtp = generateSixDigitOtp();
  const newSalt = generateSaltHex(16);

  const txResult = await db.runTransaction(async (tx) => {
    const snap = await tx.get(challengeRef);
    if (!snap.exists) {
      throw new HttpsError("failed-precondition", "Verification session expired. Please restart.");
    }
    const data = snap.data();
    if (data.purpose !== purpose) {
      throw new HttpsError("invalid-argument", "Verification purpose mismatch.");
    }
    const eligibility = evaluateResendEligibility(data, nowMs);
    if (!eligibility.ok) {
      throw new HttpsError(eligibility.code, eligibility.message);
    }

    if (data.isDecoy) {
      tx.update(challengeRef, {
        resendCount: eligibility.nextResendCount,
        resendWindowStartMs: eligibility.nextWindowStartMs,
        lastSentAtMs: nowMs,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { isDecoy: true };
    }

    const newHash = hashOtp({
      otp: newOtp,
      salt: newSalt,
      purpose,
      targetKey: data.targetEmailNormalized,
      secret: pepper,
    });

    tx.update(challengeRef, {
      otpHash: newHash,
      otpSalt: newSalt,
      attempts: 0,
      resendCount: eligibility.nextResendCount,
      resendWindowStartMs: eligibility.nextWindowStartMs,
      lastSentAtMs: nowMs,
      expiresAtMs: nowMs + OTP_EXPIRY_MS,
      expiresAt: Timestamp.fromMillis(nowMs + OTP_EXPIRY_MS),
      updatedAt: FieldValue.serverTimestamp(),
    });

    return {
      isDecoy: false,
      email: data.targetEmailNormalized,
      displayName: data.displayName || "",
    };
  });

  if (!txResult.isDecoy) {
    await sendOtpEmail({
      toEmail: txResult.email,
      recipientName: txResult.displayName,
      otp: newOtp,
      purpose,
    });
  }

  return {
    challengeId,
    expiresInSeconds: Math.floor(OTP_EXPIRY_MS / 1000),
    cooldownSeconds: Math.floor(RESEND_COOLDOWN_MS / 1000),
  };
});

/**
 * Verify 6-digit OTP server-side (single-use, max 5 attempts, 5m expiry).
 * Issues a short-lived single-use verificationToken stored hashed in `auth_tokens`.
 */
exports.verifyOtp = onCall(CALL_OPTIONS, async (request) => {
  const { db } = getFirebaseServices();
  const pepper = getOtpPepper();

  const challengeId = String(request.data?.challengeId || "").trim();
  const purpose = String(request.data?.purpose || "").trim();
  const otpInput = String(request.data?.otp || "").trim();

  if (!challengeId || (purpose !== "SIGNUP" && purpose !== "FORGOT_PASSWORD")) {
    throw new HttpsError("invalid-argument", "Invalid verification session.");
  }
  const otpErr = validateOtpFormat(otpInput);
  if (otpErr) throw new HttpsError("invalid-argument", otpErr);

  const nowMs = Date.now();
  const challengeRef = db.collection("auth_otp_challenges").doc(challengeId);
  const rawVerificationToken = generateRandomTokenHex(32);
  const tokenId = generateRandomTokenHex(20);
  const tokenSalt = generateSaltHex(16);
  const tokenHash = hashToken({
    token: rawVerificationToken,
    salt: tokenSalt,
    purpose,
    secret: pepper,
  });

  const result = await db.runTransaction(async (tx) => {
    const snap = await tx.get(challengeRef);
    const data = snap.exists ? snap.data() : null;
    const check = evaluateOtpChallengeVerification({
      challenge: data,
      otpInput,
      purpose,
      secret: pepper,
      nowMs,
    });

    if (!check.ok) {
      if (check.incrementAttempts && snap.exists) {
        tx.update(challengeRef, {
          attempts: check.nextAttempts,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      return check;
    }

    tx.update(challengeRef, {
      used: true,
      verifiedAtMs: nowMs,
      updatedAt: FieldValue.serverTimestamp(),
    });

    const tokenRef = db.collection("auth_tokens").doc(tokenId);
    tx.set(tokenRef, {
      tokenHash,
      tokenSalt,
      purpose,
      emailNormalized: data.targetEmailNormalized,
      displayName: data.displayName || "",
      uid: data.uid || null,
      detailsValidated: false,
      used: false,
      expiresAtMs: nowMs + TOKEN_EXPIRY_MS,
      expiresAt: Timestamp.fromMillis(nowMs + TOKEN_EXPIRY_MS),
      createdAt: FieldValue.serverTimestamp(),
    });

    return { ok: true };
  });

  if (!result.ok) {
    throw new HttpsError(result.code, result.message);
  }

  return {
    verificationToken: `${tokenId}.${rawVerificationToken}`,
    purpose,
    expiresInSeconds: Math.floor(TOKEN_EXPIRY_MS / 1000),
  };
});

async function loadAndVerifyToken(tx, db, compositeToken, expectedPurpose, pepper, nowMs) {
  const parts = String(compositeToken || "").split(".");
  if (parts.length !== 2 || !parts[0] || !parts[1]) {
    throw new HttpsError("permission-denied", "Verification session is invalid or expired.");
  }
  const [tokenId, rawToken] = parts;
  const tokenRef = db.collection("auth_tokens").doc(tokenId);
  const snap = await tx.get(tokenRef);
  if (!snap.exists) {
    throw new HttpsError("permission-denied", "Verification session is invalid or expired.");
  }
  const data = snap.data();
  if (data.used || data.purpose !== expectedPurpose || nowMs > Number(data.expiresAtMs || 0)) {
    throw new HttpsError("permission-denied", "Verification session expired. Please verify again.");
  }
  const expectedHash = hashToken({
    token: rawToken,
    salt: data.tokenSalt,
    purpose: expectedPurpose,
    secret: pepper,
  });
  if (!timingSafeHexEquals(expectedHash, data.tokenHash)) {
    throw new HttpsError("permission-denied", "Invalid verification credentials.");
  }
  return { tokenRef, tokenData: data };
}

/**
 * Step 3: Validate gender and DOB (minimum age 18) server-side before Username step.
 */
exports.saveSignupDetails = onCall(CALL_OPTIONS, async (request) => {
  const { db } = getFirebaseServices();
  const pepper = getOtpPepper();

  const verificationToken = String(request.data?.verificationToken || "");
  const gender = String(request.data?.gender || "").trim();
  const dateOfBirth = String(request.data?.dateOfBirth || "").trim();

  const genderErr = validateGender(gender);
  if (genderErr) throw new HttpsError("invalid-argument", genderErr);
  const dobErr = validateDateOfBirth(dateOfBirth);
  if (dobErr) throw new HttpsError("invalid-argument", dobErr);

  const nowMs = Date.now();
  try {
    await db.runTransaction(async (tx) => {
      const { tokenRef } = await loadAndVerifyToken(
        tx,
        db,
        verificationToken,
        "SIGNUP",
        pepper,
        nowMs
      );
      tx.update(tokenRef, {
        gender,
        dateOfBirth,
        detailsValidated: true,
        updatedAt: FieldValue.serverTimestamp(),
      });
    });
  } catch (err) {
    if (err instanceof HttpsError) throw err;
    console.error("saveSignupDetails unexpected failure", {
      code: err?.code,
      message: err?.message,
    });
    throw new HttpsError(
      "internal",
      "We couldn't save your details right now. Please try again."
    );
  }

  return { validated: true };
});

/**
 * Step 4: Atomically check & reserve username, create verified Firebase Auth user,
 * persist complete profile, create Personal Space chat, and return a custom auth token.
 * Rolls back Firebase Auth user if Firestore transaction fails.
 */
exports.completeSignup = onCall(CALL_OPTIONS, async (request) => {
  const { db, auth } = getFirebaseServices();
  const pepper = getOtpPepper();

  const verificationToken = String(request.data?.verificationToken || "");
  const name = String(request.data?.name || "").trim();
  const email = normalizeEmail(request.data?.email);
  const password = String(request.data?.password || "");
  const gender = String(request.data?.gender || "").trim();
  const dateOfBirth = String(request.data?.dateOfBirth || "").trim();
  const username = String(request.data?.username || "").trim();
  const usernameNormalized = normalizeUsername(username);

  const nameErr = validateName(name);
  if (nameErr) throw new HttpsError("invalid-argument", nameErr);
  const emailErr = validateEmail(email);
  if (emailErr) throw new HttpsError("invalid-argument", emailErr);
  const passErr = validateStrongPassword(password);
  if (passErr) throw new HttpsError("invalid-argument", passErr);
  const genderErr = validateGender(gender);
  if (genderErr) throw new HttpsError("invalid-argument", genderErr);
  const dobErr = validateDateOfBirth(dateOfBirth);
  if (dobErr) throw new HttpsError("invalid-argument", dobErr);
  const usernameErr = validateUsername(username);
  if (usernameErr) throw new HttpsError("invalid-argument", usernameErr);

  const nowMs = Date.now();

  // Pre-check verification token and username availability before provisioning Auth user.
  // If a previous attempt already consumed the session but completed the account
  // (e.g. the client lost the response), return an actionable message instead of
  // the generic "session expired" dead end.
  try {
    await db.runTransaction(async (tx) => {
      const { tokenData } = await loadAndVerifyToken(
        tx,
        db,
        verificationToken,
        "SIGNUP",
        pepper,
        nowMs
      );
      if (tokenData.emailNormalized !== email) {
        throw new HttpsError("permission-denied", "Verified email does not match registration email.");
      }
      const existingHandle = await tx.get(db.collection("usernames").doc(usernameNormalized));
      if (existingHandle.exists) {
        throw new HttpsError("already-exists", "Username already used. Create another one.");
      }
    });
  } catch (err) {
    if (err instanceof HttpsError && err.code === "permission-denied") {
      const tokenId = String(verificationToken || "").split(".")[0] || "";
      if (tokenId && /^[A-Za-z0-9_-]{6,64}$/.test(tokenId)) {
        const usedSnap = await db.collection("auth_tokens").doc(tokenId).get();
        const usedData = usedSnap.exists ? usedSnap.data() : null;
        if (usedData && usedData.used && usedData.purpose === "SIGNUP" && usedData.uid) {
          throw new HttpsError(
            "failed-precondition",
            "This signup was already completed. Please sign in with your email and password."
          );
        }
      }
    }
    throw err;
  }

  let createdAuthUser;
  try {
    createdAuthUser = await auth.createUser({
      email,
      password,
      displayName: name,
      emailVerified: true,
    });
  } catch (err) {
    if (err?.code === "auth/email-already-exists") {
      throw new HttpsError(
        "already-exists",
        "An account with this email already exists. Please sign in."
      );
    }
    throw new HttpsError("internal", "Could not create your account. Please try again.");
  }

  const uid = createdAuthUser.uid;
  try {
    await db.runTransaction(async (tx) => {
      const { tokenRef, tokenData } = await loadAndVerifyToken(
        tx,
        db,
        verificationToken,
        "SIGNUP",
        pepper,
        Date.now()
      );
      if (tokenData.emailNormalized !== email) {
        throw new HttpsError("permission-denied", "Verified email mismatch.");
      }
      const usernameRef = db.collection("usernames").doc(usernameNormalized);
      const usernameSnap = await tx.get(usernameRef);
      if (usernameSnap.exists) {
        throw new HttpsError("already-exists", "Username already used. Create another one.");
      }

      const userRef = db.collection("users").doc(uid);
      const welcomeChatRef = db.collection("chats").doc();

      tx.set(usernameRef, {
        userId: uid,
        username,
        displayName: name,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(userRef, {
        userId: uid,
        name,
        email,
        emailVerified: true,
        profileCompleted: true,
        username,
        usernameNormalized,
        gender,
        dateOfBirth,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(welcomeChatRef, {
        title: "Personal Space",
        createdBy: uid,
        memberUids: [uid],
        lastMessage: "Your private Soulmate space is ready.",
        lastSenderName: name,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.update(tokenRef, {
        used: true,
        uid,
        usedAt: FieldValue.serverTimestamp(),
      });
    });
  } catch (err) {
    // Compensating rollback: prevent orphaned Firebase Auth user if Firestore fails
    try {
      await auth.deleteUser(uid);
    } catch (cleanupErr) {
      console.error("Failed to rollback Auth user after signup failure", { uid });
    }
    if (err instanceof HttpsError) throw err;
    throw new HttpsError("internal", "Unable to finalize profile setup. Please try again.");
  }

  // The account is fully created at this point. Minting the custom sign-in token
  // must never fail the call after the session was consumed — if it does, the
  // client falls back to normal email/password sign-in.
  let customToken = null;
  try {
    customToken = await auth.createCustomToken(uid);
  } catch (err) {
    console.error("createCustomToken failed after successful signup", {
      uid,
      code: err?.code,
      message: err?.message,
    });
    try {
      await new Promise((resolve) => setTimeout(resolve, 750));
      customToken = await auth.createCustomToken(uid);
    } catch (retryErr) {
      console.error("createCustomToken retry also failed", {
        uid,
        code: retryErr?.code,
        message: retryErr?.message,
      });
    }
  }
  return {
    customToken,
    uid,
    username,
    requiresSignIn: customToken === null,
  };
});

/**
 * Login with Email OR Username + Password.
 * Never exposes a user's email address for a username lookup and prevents account enumeration.
 */
exports.loginWithIdentifier = onCall(CALL_OPTIONS, async (request) => {
  const { db, auth } = getFirebaseServices();

  const rawIdentifier = String(request.data?.identifier || "").trim();
  const password = String(request.data?.password || "");
  if (!rawIdentifier || !password) {
    throw new HttpsError("invalid-argument", "Email or username and password are required.");
  }

  const apiKey = process.env.IDENTITY_TOOLKIT_API_KEY || firebaseWebApiKey.value();
  if (!apiKey) {
    throw new HttpsError(
      "failed-precondition",
      "Server authentication configuration is incomplete."
    );
  }

  const isEmail = rawIdentifier.includes("@");
  const normalizedKey = isEmail ? normalizeEmail(rawIdentifier) : normalizeUsername(rawIdentifier);
  await enforceRateLimit(db, hashRateKey("login", normalizedKey), 12, 15 * 60 * 1000);

  let targetUid = null;
  let targetEmail = null;

  try {
    if (isEmail) {
      const userRecord = await auth.getUserByEmail(normalizedKey);
      targetUid = userRecord.uid;
      targetEmail = userRecord.email;
    } else {
      const handleSnap = await db.collection("usernames").doc(normalizedKey).get();
      if (handleSnap.exists) {
        const uid = handleSnap.get("userId");
        if (uid) {
          const userRecord = await auth.getUser(uid);
          targetUid = userRecord.uid;
          targetEmail = userRecord.email;
        }
      }
    }
  } catch (_err) {
    // Intentionally swallow lookup errors to return a non-enumerating credential error below
  }

  if (!targetUid || !targetEmail) {
    throw new HttpsError("unauthenticated", "Invalid email/username or password.");
  }

  // Verify password against Firebase Auth Identity Toolkit REST endpoint
  const verifyResp = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${encodeURIComponent(apiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: targetEmail,
        password,
        returnSecureToken: false,
      }),
    }
  );

  if (!verifyResp.ok) {
    throw new HttpsError("unauthenticated", "Invalid email/username or password.");
  }

  const userRecord = await auth.getUser(targetUid);
  if (userRecord.disabled || !userRecord.emailVerified) {
    throw new HttpsError("permission-denied", "Account verification is incomplete.");
  }

  const profileSnap = await db.collection("users").doc(targetUid).get();
  if (!profileSnap.exists || profileSnap.get("profileCompleted") !== true) {
    throw new HttpsError("failed-precondition", "Account registration is incomplete.");
  }

  await db.collection("users").doc(targetUid).update({
    lastLoginAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });

  const customToken = await auth.createCustomToken(targetUid);
  return {
    customToken,
    uid: targetUid,
  };
});

/**
 * Initiate Forgot Password OTP flow for Email or Username.
 * Reports missing accounts before creating a verification challenge.
 */
exports.initiateForgotPassword = onCall(CALL_OPTIONS, async (request) => {
  const { db, auth } = getFirebaseServices();
  const pepper = getOtpPepper();

  const rawIdentifier = String(request.data?.identifier || "").trim();
  if (!rawIdentifier) {
    throw new HttpsError("invalid-argument", "Email or username is required.");
  }

  const isEmail = rawIdentifier.includes("@");
  if (isEmail) {
    const emailErr = validateEmail(rawIdentifier);
    if (emailErr) throw new HttpsError("invalid-argument", emailErr);
  } else {
    const userErr = validateUsername(rawIdentifier);
    if (userErr) throw new HttpsError("invalid-argument", userErr);
  }

  const normalizedKey = isEmail ? normalizeEmail(rawIdentifier) : normalizeUsername(rawIdentifier);
  await enforceRateLimit(db, hashRateKey("forgot", normalizedKey), 5, 30 * 60 * 1000);

  let targetUser = null;
  try {
    if (isEmail) {
      targetUser = await auth.getUserByEmail(normalizedKey);
    } else {
      const handleSnap = await db.collection("usernames").doc(normalizedKey).get();
      const uid = handleSnap.exists ? handleSnap.get("userId") : null;
      if (uid) {
        targetUser = await auth.getUser(uid);
      }
    }
  } catch (err) {
    if (err?.code !== "auth/user-not-found") throw err;
  }

  if (!targetUser) {
    throw new HttpsError("not-found", "No users found, try again.");
  }
  if (!targetUser.email || targetUser.disabled || !targetUser.emailVerified) {
    throw new HttpsError("failed-precondition", "This account cannot reset its password. Please contact support.");
  }

  const challengeId = generateRandomTokenHex(20);
  const nowMs = Date.now();
  const targetEmail = normalizeEmail(targetUser.email);
  const priorSnaps = await db
    .collection("auth_otp_challenges")
    .where("targetEmailNormalized", "==", targetEmail)
    .where("purpose", "==", "FORGOT_PASSWORD")
    .where("used", "==", false)
    .where("invalidated", "==", false)
    .get();

  const batch = db.batch();
  priorSnaps.forEach((doc) => {
    batch.update(doc.ref, {
      invalidated: true,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  const otp = generateSixDigitOtp();
  const salt = generateSaltHex(16);
  const otpHash = hashOtp({
    otp,
    salt,
    purpose: "FORGOT_PASSWORD",
    targetKey: targetEmail,
    secret: pepper,
  });

  batch.set(db.collection("auth_otp_challenges").doc(challengeId), {
    purpose: "FORGOT_PASSWORD",
    targetEmailNormalized: targetEmail,
    displayName: targetUser.displayName || "",
    uid: targetUser.uid,
    otpHash,
    otpSalt: salt,
    attempts: 0,
    maxAttempts: MAX_OTP_ATTEMPTS,
    resendCount: 1,
    resendWindowStartMs: nowMs,
    lastSentAtMs: nowMs,
    expiresAtMs: nowMs + OTP_EXPIRY_MS,
    expiresAt: Timestamp.fromMillis(nowMs + OTP_EXPIRY_MS),
    used: false,
    invalidated: false,
    isDecoy: false,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();

  await sendOtpEmail({
    toEmail: targetEmail,
    recipientName: targetUser.displayName || "",
    otp,
    purpose: "FORGOT_PASSWORD",
  });

  return {
    challengeId,
    maskedDestination: maskEmailAddress(targetEmail),
    expiresInSeconds: Math.floor(OTP_EXPIRY_MS / 1000),
    cooldownSeconds: Math.floor(RESEND_COOLDOWN_MS / 1000),
  };
});

/**
 * Reset password using single-use reset verificationToken, then revoke existing refresh tokens.
 */
exports.resetPasswordWithToken = onCall(CALL_OPTIONS, async (request) => {
  const { db, auth } = getFirebaseServices();
  const pepper = getOtpPepper();

  const verificationToken = String(request.data?.verificationToken || "");
  const newPassword = String(request.data?.newPassword || "");
  const confirmPassword = String(request.data?.confirmPassword || "");

  const passErr = validateStrongPassword(newPassword);
  if (passErr) throw new HttpsError("invalid-argument", passErr);
  if (newPassword !== confirmPassword) {
    throw new HttpsError("invalid-argument", "Passwords do not match.");
  }

  const nowMs = Date.now();
  const uid = await db.runTransaction(async (tx) => {
    const { tokenRef, tokenData } = await loadAndVerifyToken(
      tx,
      db,
      verificationToken,
      "FORGOT_PASSWORD",
      pepper,
      nowMs
    );
    if (!tokenData.uid) {
      throw new HttpsError("permission-denied", "Invalid password reset authorization.");
    }
    tx.update(tokenRef, {
      used: true,
      usedAt: FieldValue.serverTimestamp(),
    });
    return tokenData.uid;
  });

  await auth.updateUser(uid, { password: newPassword });
  await auth.revokeRefreshTokens(uid);

  return { reset: true };
});

const PROFILE_CALL_OPTIONS = {
  region: "us-central1",
  enforceAppCheck: true,
};

/**
 * Atomically change the authenticated user's username in both `usernames` and `users`.
 */
exports.updateUsername = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again to update your username.");
  }

  const { db } = getFirebaseServices();
  const nextUsername = String(request.data?.username || "").trim();
  const usernameErr = validateUsername(nextUsername);
  if (usernameErr) throw new HttpsError("invalid-argument", usernameErr);

  const nextNormalized = normalizeUsername(nextUsername);

  await db.runTransaction(async (tx) => {
    const userRef = db.collection("users").doc(uid);
    const userSnap = await tx.get(userRef);
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "User profile not found.");
    }

    const userData = userSnap.data();
    const oldNormalized = normalizeUsername(userData.usernameNormalized || userData.username);
    const displayName = String(userData.name || nextUsername).trim();

    if (oldNormalized === nextNormalized) {
      if (userData.username !== nextUsername) {
        tx.update(db.collection("usernames").doc(oldNormalized), {
          username: nextUsername,
          displayName,
        });
        tx.update(userRef, {
          username: nextUsername,
          usernameNormalized: nextNormalized,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      return;
    }

    const newHandleRef = db.collection("usernames").doc(nextNormalized);
    const newHandleSnap = await tx.get(newHandleRef);
    if (newHandleSnap.exists) {
      throw new HttpsError("already-exists", "Username already used. Create another one.");
    }

    if (oldNormalized) {
      tx.delete(db.collection("usernames").doc(oldNormalized));
    }

    tx.set(newHandleRef, {
      userId: uid,
      username: nextUsername,
      displayName,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      username: nextUsername,
      usernameNormalized: nextNormalized,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  return { username: nextUsername };
});

/**
 * Update dateOfBirth after enforcing DD/MM/YYYY format and 18+ age policy server-side.
 */
exports.updateDateOfBirth = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again to update your date of birth.");
  }

  const { db } = getFirebaseServices();
  const nextDob = String(request.data?.dateOfBirth || "").trim();
  const dobErr = validateDateOfBirth(nextDob);
  if (dobErr) throw new HttpsError("invalid-argument", dobErr);

  await db.collection("users").doc(uid).update({
    dateOfBirth: nextDob,
    updatedAt: FieldValue.serverTimestamp(),
  });

  return { dateOfBirth: nextDob };
});

async function assertChatMembershipAndNoBlock(db, chatId, uid) {
  const cleanChatId = String(chatId || "").trim();
  if (!cleanChatId || !/^[a-zA-Z0-9_-]{1,128}$/.test(cleanChatId)) {
    throw new HttpsError("invalid-argument", "Invalid conversation ID.");
  }
  const chatRef = db.collection("chats").doc(cleanChatId);
  const chatSnap = await chatRef.get();
  if (!chatSnap.exists) {
    throw new HttpsError("not-found", "Conversation not found.");
  }
  const chatData = chatSnap.data();
  const memberUids = Array.isArray(chatData.memberUids) ? chatData.memberUids : [];
  if (!memberUids.includes(uid)) {
    throw new HttpsError("permission-denied", "You are not a member of this conversation.");
  }

  for (const memberUid of memberUids) {
    if (memberUid === uid) continue;
    const myBlock = await db
      .collection("users")
      .doc(uid)
      .collection("blocked")
      .doc(memberUid)
      .get();
    if (myBlock.exists) {
      throw new HttpsError(
        "failed-precondition",
        "You have blocked this user. Unblock them from the menu to message again."
      );
    }
    const peerBlock = await db
      .collection("users")
      .doc(memberUid)
      .collection("blocked")
      .doc(uid)
      .get();
    if (peerBlock.exists) {
      throw new HttpsError(
        "permission-denied",
        "Unable to send message to this conversation."
      );
    }
  }

  return { chatRef, chatData, memberUids };
}

function summaryForMessage(item, viewOnce) {
  if (viewOnce) {
    return item.messageType === "VIDEO" ? "1 View once video" : "1 View once photo";
  }
  switch (item.messageType) {
    case "IMAGE":
      return "Photo";
    case "VIDEO":
      return "Video";
    case "AUDIO":
      return `Audio: ${item.fileName}`;
    case "DOCUMENT":
      return `Document: ${item.fileName}`;
    default:
      return "Attachment";
  }
}

/**
 * Validate and commit up to 25 attachments in a single batch.
 * Enforces server-side 25-item cap and stores View Once URLs in server-only secrets.
 */
exports.sendAttachmentBatch = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again to send attachments.");
  }

  const { db } = getFirebaseServices();
  const chatId = String(request.data?.chatId || "").trim();
  const viewOnce = Boolean(request.data?.viewOnce);
  const validation = validateAttachmentBatch(request.data?.items, viewOnce);
  if (!validation.ok) {
    throw new HttpsError(validation.code, validation.message);
  }

  const { chatRef, memberUids } = await assertChatMembershipAndNoBlock(db, chatId, uid);
  const userSnap = await db.collection("users").doc(uid).get();
  if (!userSnap.exists) {
    throw new HttpsError("failed-precondition", "User profile is missing.");
  }
  const userData = userSnap.data();
  const senderName = String(userData.name || "Soulmate User").trim().slice(0, 60) || "Soulmate User";
  const senderUsername =
    String(userData.username || "soulmate_user").trim().slice(0, 40) || "soulmate_user";

  const batchId = generateRandomTokenHex(12);
  const batch = db.batch();
  const createdIds = [];
  let lastSummary = "Attachment";

  for (const item of validation.items) {
    if (!item.storagePath.startsWith(`chat_media/${chatId}/${uid}/`)) {
      throw new HttpsError(
        "permission-denied",
        "Attachment storage path does not match authenticated sender."
      );
    }

    const msgRef = chatRef.collection("messages").doc();
    createdIds.push(msgRef.id);
    const defaultLabel = summaryForMessage(item, viewOnce);
    const displayText = item.caption || defaultLabel;
    lastSummary = defaultLabel;

    if (viewOnce) {
      batch.set(msgRef, {
        chatId,
        senderId: uid,
        senderName,
        senderUsername,
        text: displayText,
        messageType: item.messageType,
        mediaUrl: null,
        storagePath: null,
        fileName: item.fileName,
        mimeType: item.mimeType,
        fileSizeBytes: item.fileSizeBytes,
        durationMillis: item.durationMillis,
        viewOnce: true,
        viewOnceOpened: false,
        viewOnceOpenedBy: null,
        batchId,
        deliveredTo: [],
        readBy: [],
        memberUids,
        createdAt: FieldValue.serverTimestamp(),
      });

      const secretRef = chatRef.collection("view_once_secrets").doc(msgRef.id);
      batch.set(secretRef, {
        messageId: msgRef.id,
        chatId,
        senderId: uid,
        messageType: item.messageType,
        mediaUrl: item.mediaUrl,
        storagePath: item.storagePath,
        fileName: item.fileName,
        mimeType: item.mimeType,
        fileSizeBytes: item.fileSizeBytes,
        durationMillis: item.durationMillis,
        consumed: false,
        createdAt: FieldValue.serverTimestamp(),
      });
    } else {
      batch.set(msgRef, {
        chatId,
        senderId: uid,
        senderName,
        senderUsername,
        text: displayText,
        messageType: item.messageType,
        mediaUrl: item.mediaUrl,
        storagePath: item.storagePath,
        fileName: item.fileName,
        mimeType: item.mimeType,
        fileSizeBytes: item.fileSizeBytes,
        durationMillis: item.durationMillis,
        viewOnce: false,
        viewOnceOpened: false,
        batchId,
        deliveredTo: [],
        readBy: [],
        memberUids,
        createdAt: FieldValue.serverTimestamp(),
      });
    }
  }

  const batchSummary =
    validation.items.length > 1
      ? viewOnce
        ? `${validation.items.length} View once items`
        : `${validation.items.length} attachments`
      : lastSummary;

  batch.update(chatRef, {
    lastMessage: batchSummary.slice(0, 500),
    lastSenderName: senderName,
    updatedAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();

  return {
    messageIds: createdIds,
    count: createdIds.length,
    batchId,
  };
});

/**
 * Single-use View Once opener. Atomically consumes the secret and marks the message opened.
 */
exports.openViewOnceMedia = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again.");
  }

  const { db } = getFirebaseServices();
  const chatId = String(request.data?.chatId || "").trim();
  const messageId = String(request.data?.messageId || "").trim();
  if (!chatId || !messageId) {
    throw new HttpsError("invalid-argument", "Chat and message IDs are required.");
  }

  const chatRef = db.collection("chats").doc(chatId);
  const msgRef = chatRef.collection("messages").doc(messageId);
  const secretRef = chatRef.collection("view_once_secrets").doc(messageId);

  const payload = await db.runTransaction(async (tx) => {
    const chatSnap = await tx.get(chatRef);
    if (!chatSnap.exists) {
      throw new HttpsError("not-found", "Conversation not found.");
    }
    const members = chatSnap.data()?.memberUids || [];
    if (!members.includes(uid)) {
      throw new HttpsError("permission-denied", "You are not allowed to open this media.");
    }

    const msgSnap = await tx.get(msgRef);
    if (!msgSnap.exists) {
      throw new HttpsError("not-found", "Message not found.");
    }
    const msgData = msgSnap.data();
    if (!msgData.viewOnce) {
      throw new HttpsError("failed-precondition", "This message is not view-once media.");
    }
    if (msgData.viewOnceOpened) {
      throw new HttpsError(
        "failed-precondition",
        "This view-once media has already been viewed and removed."
      );
    }

    const secretSnap = await tx.get(secretRef);
    if (!secretSnap.exists) {
      throw new HttpsError("failed-precondition", "View-once media is no longer available.");
    }
    const secretData = secretSnap.data();
    if (secretData.consumed || !secretData.mediaUrl) {
      throw new HttpsError("failed-precondition", "View-once media has already been consumed.");
    }

    tx.update(secretRef, {
      consumed: true,
      consumedBy: uid,
      consumedAt: FieldValue.serverTimestamp(),
      mediaUrl: FieldValue.delete(),
    });

    tx.update(msgRef, {
      viewOnceOpened: true,
      viewOnceOpenedBy: uid,
      text: "Opened",
      mediaUrl: null,
      updatedAt: FieldValue.serverTimestamp(),
    });

    return {
      mediaUrl: secretData.mediaUrl,
      storagePath: secretData.storagePath || "",
      messageType: secretData.messageType || "IMAGE",
      fileName: secretData.fileName || "view_once",
      mimeType: secretData.mimeType || "image/jpeg",
    };
  });

  return payload;
});

/**
 * Deletes the underlying Firebase Storage object and View Once secret document once viewer exits.
 */
exports.finalizeViewOnceCleanup = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again.");
  }

  const { db, bucket } = getFirebaseServices();
  const chatId = String(request.data?.chatId || "").trim();
  const messageId = String(request.data?.messageId || "").trim();
  if (!chatId || !messageId) {
    throw new HttpsError("invalid-argument", "Chat and message IDs are required.");
  }

  const chatSnap = await db.collection("chats").doc(chatId).get();
  if (!chatSnap.exists || !(chatSnap.data()?.memberUids || []).includes(uid)) {
    throw new HttpsError("permission-denied", "Access denied.");
  }

  const msgSnap = await db
    .collection("chats")
    .doc(chatId)
    .collection("messages")
    .doc(messageId)
    .get();
  if (!msgSnap.exists || msgSnap.get("viewOnce") !== true || msgSnap.get("viewOnceOpened") !== true) {
    return { cleaned: false };
  }

  const secretRef = db
    .collection("chats")
    .doc(chatId)
    .collection("view_once_secrets")
    .doc(messageId);
  const secretSnap = await secretRef.get();
  const storagePath = secretSnap.exists ? secretSnap.get("storagePath") : null;

  if (typeof storagePath === "string" && storagePath.startsWith(`chat_media/${chatId}/`)) {
    try {
      await bucket.file(storagePath).delete({ ignoreNotFound: true });
    } catch (err) {
      console.warn("Could not delete view-once storage object", { chatId, messageId });
    }
  }

  if (secretSnap.exists) {
    await secretRef.delete();
  }

  return { cleaned: true };
});

/**
 * Forward a standard (non-view-once) message/media to another conversation.
 */
exports.forwardMessage = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) {
    throw new HttpsError("unauthenticated", "Please sign in again.");
  }

  const { db } = getFirebaseServices();
  const sourceChatId = String(request.data?.sourceChatId || "").trim();
  const sourceMessageId = String(request.data?.sourceMessageId || "").trim();
  const targetChatId = String(request.data?.targetChatId || "").trim();

  if (!sourceChatId || !sourceMessageId || !targetChatId) {
    throw new HttpsError("invalid-argument", "Source and target conversation IDs are required.");
  }

  const sourceChat = await db.collection("chats").doc(sourceChatId).get();
  if (!sourceChat.exists || !(sourceChat.data()?.memberUids || []).includes(uid)) {
    throw new HttpsError("permission-denied", "Access denied for source conversation.");
  }

  const sourceMsgSnap = await db
    .collection("chats")
    .doc(sourceChatId)
    .collection("messages")
    .doc(sourceMessageId)
    .get();
  if (!sourceMsgSnap.exists) {
    throw new HttpsError("not-found", "Message to forward was not found.");
  }
  const sourceMsg = sourceMsgSnap.data();
  if (sourceMsg.viewOnce) {
    throw new HttpsError("failed-precondition", "View-once media cannot be forwarded.");
  }

  const { chatRef: targetChatRef, memberUids: targetMembers } =
    await assertChatMembershipAndNoBlock(db, targetChatId, uid);

  const userSnap = await db.collection("users").doc(uid).get();
  const userData = userSnap.exists ? userSnap.data() : {};
  const senderName = String(userData.name || "Soulmate User").trim().slice(0, 60) || "Soulmate User";
  const senderUsername =
    String(userData.username || "soulmate_user").trim().slice(0, 40) || "soulmate_user";

  const forwardRef = targetChatRef.collection("messages").doc();
  const forwardedText = String(sourceMsg.text || "Forwarded").slice(0, 1000);

  const batch = db.batch();
  batch.set(forwardRef, {
    chatId: targetChatId,
    senderId: uid,
    senderName,
    senderUsername,
    text: forwardedText,
    messageType: sourceMsg.messageType || "TEXT",
    mediaUrl: sourceMsg.mediaUrl || null,
    storagePath: sourceMsg.storagePath || null,
    fileName: sourceMsg.fileName || null,
    mimeType: sourceMsg.mimeType || null,
    fileSizeBytes: sourceMsg.fileSizeBytes ?? null,
    durationMillis: sourceMsg.durationMillis ?? null,
    latitude: sourceMsg.latitude ?? null,
    longitude: sourceMsg.longitude ?? null,
    locationAddress: sourceMsg.locationAddress || null,
    liveLocationActive: false,
    viewOnce: false,
    viewOnceOpened: false,
    deliveredTo: [],
    readBy: [],
    memberUids: targetMembers,
    createdAt: FieldValue.serverTimestamp(),
  });

  batch.update(targetChatRef, {
    lastMessage: forwardedText.slice(0, 500),
    lastSenderName: senderName,
    updatedAt: FieldValue.serverTimestamp(),
  });

  await batch.commit();

  return { forwardedMessageId: forwardRef.id };
});

async function deleteCollectionInBatches(db, collectionRef) {
  let snapshot = await collectionRef.limit(300).get();
  while (!snapshot.empty) {
    const batch = db.batch();
    snapshot.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    if (snapshot.size < 300) break;
    snapshot = await collectionRef.limit(300).get();
  }
}

/**
 * Clear all messages inside a chat room.
 */
exports.clearChatMessages = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in again.");

  const { db, bucket } = getFirebaseServices();
  const chatId = String(request.data?.chatId || "").trim();
  if (!chatId) throw new HttpsError("invalid-argument", "Chat ID is required.");

  const chatRef = db.collection("chats").doc(chatId);
  const chatSnap = await chatRef.get();
  if (!chatSnap.exists || !(chatSnap.data()?.memberUids || []).includes(uid)) {
    throw new HttpsError("permission-denied", "Access denied.");
  }

  await deleteCollectionInBatches(db, chatRef.collection("messages"));
  await deleteCollectionInBatches(db, chatRef.collection("view_once_secrets"));
  await deleteCollectionInBatches(db, chatRef.collection("typing"));

  try {
    await bucket.deleteFiles({ prefix: `chat_media/${chatId}/` });
  } catch (err) {
    console.warn("Non-fatal error clearing chat storage files", { chatId });
  }

  await chatRef.update({
    lastMessage: "Chat cleared",
    updatedAt: FieldValue.serverTimestamp(),
  });

  return { cleared: true };
});

/**
 * Delete a chat room along with its messages and media.
 */
exports.deleteChatRoom = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in again.");

  const { db, bucket } = getFirebaseServices();
  const chatId = String(request.data?.chatId || "").trim();
  if (!chatId) throw new HttpsError("invalid-argument", "Chat ID is required.");

  const chatRef = db.collection("chats").doc(chatId);
  const chatSnap = await chatRef.get();
  if (!chatSnap.exists || !(chatSnap.data()?.memberUids || []).includes(uid)) {
    throw new HttpsError("permission-denied", "Access denied.");
  }

  await deleteCollectionInBatches(db, chatRef.collection("messages"));
  await deleteCollectionInBatches(db, chatRef.collection("view_once_secrets"));
  await deleteCollectionInBatches(db, chatRef.collection("typing"));
  await chatRef.delete();

  try {
    await bucket.deleteFiles({ prefix: `chat_media/${chatId}/` });
  } catch (err) {
    console.warn("Non-fatal error deleting chat storage files", { chatId });
  }

  return { deleted: true };
});

/**
 * Submit a user report to server-only `/user_reports`.
 */
exports.reportUser = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in again.");

  const { db } = getFirebaseServices();
  const targetUid = String(request.data?.targetUid || "").trim();
  const chatId = String(request.data?.chatId || "").trim();
  const reason = String(request.data?.reason || "").trim().slice(0, 120);
  const details = String(request.data?.details || "").trim().slice(0, 500);

  if (!targetUid || !reason) {
    throw new HttpsError("invalid-argument", "Target user and reason are required.");
  }
  if (targetUid === uid) {
    throw new HttpsError("invalid-argument", "You cannot report yourself.");
  }

  const reportRef = db.collection("user_reports").doc();
  await reportRef.set({
    reporterUid: uid,
    targetUid,
    chatId: chatId || null,
    reason,
    details: details || null,
    status: "OPEN",
    createdAt: FieldValue.serverTimestamp(),
  });

  return { reported: true, reportId: reportRef.id };
});

/**
 * Block a user inside `/users/{uid}/blocked/{targetUid}`.
 */
exports.blockUser = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in again.");

  const { db } = getFirebaseServices();
  const targetUid = String(request.data?.targetUid || "").trim();
  const chatId = String(request.data?.chatId || "").trim();
  if (!targetUid || targetUid === uid) {
    throw new HttpsError("invalid-argument", "A valid user to block is required.");
  }

  await db
    .collection("users")
    .doc(uid)
    .collection("blocked")
    .doc(targetUid)
    .set({
      blockedUid: targetUid,
      chatId: chatId || null,
      createdAt: FieldValue.serverTimestamp(),
    });

  return { blocked: true };
});

/**
 * Unblock a previously blocked user.
 */
exports.unblockUser = onCall(PROFILE_CALL_OPTIONS, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in again.");

  const { db } = getFirebaseServices();
  const targetUid = String(request.data?.targetUid || "").trim();
  if (!targetUid) {
    throw new HttpsError("invalid-argument", "User ID is required.");
  }

  await db
    .collection("users")
    .doc(uid)
    .collection("blocked")
    .doc(targetUid)
    .delete();

  return { blocked: false };
});

