const crypto = require("node:crypto");

const ALLOWED_GENDERS = new Set([
  "Male",
  "Female",
  "Transmen",
  "Transwomen",
  "I don't want to say",
]);

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
const USERNAME_REGEX = /^[A-Za-z0-9_]{5,40}$/;
const DOB_REGEX = /^(\d{2})\/(\d{2})\/(\d{4})$/;
const OTP_REGEX = /^\d{6}$/;

const OTP_EXPIRY_MS = 5 * 60 * 1000; // 5 minutes
const TOKEN_EXPIRY_MS = 15 * 60 * 1000; // 15 minutes
const RESEND_COOLDOWN_MS = 60 * 1000; // 60 seconds
const MAX_OTP_ATTEMPTS = 5;
const MAX_RESENDS_PER_WINDOW = 5;
const RESEND_WINDOW_MS = 30 * 60 * 1000; // 30 minutes
const MIN_AGE_YEARS = 18;

function normalizeEmail(email) {
  return String(email || "").trim().toLowerCase();
}

function normalizeUsername(username) {
  return String(username || "").trim().toLowerCase();
}

function validateName(name) {
  const trimmed = String(name || "").trim();
  if (!trimmed) return "Full name is required.";
  if (trimmed.length < 2) return "Name must be at least 2 characters.";
  if (trimmed.length > 60) return "Name cannot exceed 60 characters.";
  return null;
}

function validateEmail(email) {
  const trimmed = String(email || "").trim();
  if (!trimmed) return "Email address is required.";
  if (trimmed.length > 120 || !EMAIL_REGEX.test(trimmed)) {
    return "Enter a valid email address.";
  }
  return null;
}

function validateStrongPassword(password) {
  const value = String(password || "");
  if (!value) return "Password is required.";
  if (value.length < 8) return "Password must be at least 8 characters.";
  if (value.length > 128) return "Password cannot exceed 128 characters.";
  if (!/[A-Z]/.test(value)) return "Include at least one uppercase letter.";
  if (!/[a-z]/.test(value)) return "Include at least one lowercase letter.";
  if (!/\d/.test(value)) return "Include at least one number.";
  return null;
}

function validateGender(gender) {
  const trimmed = String(gender || "").trim();
  if (!ALLOWED_GENDERS.has(trimmed)) {
    return "Please select a valid gender option.";
  }
  return null;
}

function validateDateOfBirth(dob, nowDate = new Date()) {
  const trimmed = String(dob || "").trim();
  if (!trimmed) return "Date of birth is required.";
  const match = DOB_REGEX.exec(trimmed);
  if (!match) {
    return "Enter date of birth in DD/MM/YYYY format.";
  }
  const day = Number.parseInt(match[1], 10);
  const month = Number.parseInt(match[2], 10);
  const year = Number.parseInt(match[3], 10);

  if (month < 1 || month > 12 || day < 1 || day > 31) {
    return "Enter a valid calendar date (DD/MM/YYYY).";
  }

  const parsed = new Date(Date.UTC(year, month - 1, day));
  if (
    parsed.getUTCFullYear() !== year ||
    parsed.getUTCMonth() !== month - 1 ||
    parsed.getUTCDate() !== day
  ) {
    return "Enter a valid calendar date (DD/MM/YYYY).";
  }

  const todayUtc = new Date(
    Date.UTC(nowDate.getUTCFullYear(), nowDate.getUTCMonth(), nowDate.getUTCDate())
  );
  if (parsed.getTime() > todayUtc.getTime()) {
    return "Date of birth cannot be in the future.";
  }

  let age = todayUtc.getUTCFullYear() - year;
  const currentMonth = todayUtc.getUTCMonth() + 1;
  const currentDay = todayUtc.getUTCDate();
  if (currentMonth < month || (currentMonth === month && currentDay < day)) {
    age -= 1;
  }

  if (age < MIN_AGE_YEARS) {
    return `You must be at least ${MIN_AGE_YEARS} years old to join Soulmate.`;
  }
  if (age > 120) {
    return "Please enter a valid birth year.";
  }
  return null;
}

function validateUsername(username) {
  const trimmed = String(username || "").trim();
  if (!trimmed) return "Username is required.";
  if (/\s/.test(trimmed)) return "Spaces are not allowed. Use _ instead.";
  if (trimmed.length < 5) return "Username must be at least 5 characters.";
  if (trimmed.length > 40) return "Username cannot exceed 40 characters.";
  if (!USERNAME_REGEX.test(trimmed)) {
    return "Only letters, numbers, and underscores (_) are allowed.";
  }
  return null;
}

function validateOtpFormat(otp) {
  const value = String(otp || "").trim();
  if (!OTP_REGEX.test(value)) {
    return "Enter the complete 6-digit code.";
  }
  return null;
}

function generateSixDigitOtp() {
  return String(crypto.randomInt(100000, 1000000));
}

function generateRandomTokenHex(bytes = 32) {
  return crypto.randomBytes(bytes).toString("hex");
}

function generateSaltHex(bytes = 16) {
  return crypto.randomBytes(bytes).toString("hex");
}

function hashOtp({ otp, salt, purpose, targetKey, secret }) {
  if (!secret || secret.length < 16) {
    throw new Error("OTP_HMAC_SECRET is not configured.");
  }
  return crypto
    .createHmac("sha256", secret)
    .update(`otp:${purpose}:${targetKey}:${salt}:${otp}`)
    .digest("hex");
}

function hashToken({ token, salt, purpose, secret }) {
  if (!secret || secret.length < 16) {
    throw new Error("OTP_HMAC_SECRET is not configured.");
  }
  return crypto
    .createHmac("sha256", secret)
    .update(`token:${purpose}:${salt}:${token}`)
    .digest("hex");
}

function timingSafeHexEquals(hexA, hexB) {
  if (typeof hexA !== "string" || typeof hexB !== "string") return false;
  if (hexA.length !== hexB.length || hexA.length === 0) return false;
  const bufA = Buffer.from(hexA, "hex");
  const bufB = Buffer.from(hexB, "hex");
  if (bufA.length !== bufB.length || bufA.length === 0) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function maskEmailAddress(email) {
  const normalized = normalizeEmail(email);
  const parts = normalized.split("@");
  if (parts.length !== 2) return "***";
  const [local, domain] = parts;
  if (local.length <= 2) {
    return `${local[0] || "*"}***@${domain}`;
  }
  return `${local.slice(0, 2)}${"*".repeat(Math.min(local.length - 2, 5))}@${domain}`;
}

function evaluateOtpChallengeVerification({
  challenge,
  otpInput,
  purpose,
  secret,
  nowMs = Date.now(),
}) {
  if (!challenge || challenge.invalidated || challenge.used || challenge.purpose !== purpose) {
    return { ok: false, code: "invalid-argument", message: "Incorrect OTP." };
  }
  if (challenge.isDecoy) {
    return { ok: false, code: "invalid-argument", message: "Incorrect OTP." };
  }
  const expiresAtMs =
    typeof challenge.expiresAtMs === "number"
      ? challenge.expiresAtMs
      : challenge.expiresAt?.toMillis?.() ?? 0;
  if (nowMs > expiresAtMs) {
    return { ok: false, code: "deadline-exceeded", message: "OTP expired." };
  }
  const attempts = Number(challenge.attempts || 0);
  const maxAttempts = Number(challenge.maxAttempts || MAX_OTP_ATTEMPTS);
  if (attempts >= maxAttempts) {
    return {
      ok: false,
      code: "resource-exhausted",
      message: "Too many attempts. Please request a new verification code.",
    };
  }
  const expectedHash = hashOtp({
    otp: String(otpInput).trim(),
    salt: challenge.otpSalt,
    purpose,
    targetKey: challenge.targetEmailNormalized,
    secret,
  });
  const matches = timingSafeHexEquals(expectedHash, challenge.otpHash);
  if (!matches) {
    const nextAttempts = attempts + 1;
    if (nextAttempts >= maxAttempts) {
      return {
        ok: false,
        incrementAttempts: true,
        nextAttempts,
        code: "resource-exhausted",
        message: "Too many attempts. Please request a new verification code.",
      };
    }
    return {
      ok: false,
      incrementAttempts: true,
      nextAttempts,
      code: "invalid-argument",
      message: "Incorrect OTP.",
    };
  }
  return { ok: true };
}

function evaluateResendEligibility(challenge, nowMs = Date.now()) {
  if (!challenge || challenge.invalidated || challenge.used) {
    return {
      ok: false,
      code: "failed-precondition",
      message: "Verification session is no longer active. Please restart.",
    };
  }
  const lastSentAtMs =
    typeof challenge.lastSentAtMs === "number"
      ? challenge.lastSentAtMs
      : challenge.lastSentAt?.toMillis?.() ?? 0;
  const elapsedMs = nowMs - lastSentAtMs;
  if (elapsedMs < RESEND_COOLDOWN_MS) {
    const waitSeconds = Math.ceil((RESEND_COOLDOWN_MS - elapsedMs) / 1000);
    return {
      ok: false,
      code: "resource-exhausted",
      message: `Please wait ${waitSeconds}s before requesting another OTP.`,
    };
  }
  const windowStartMs =
    typeof challenge.resendWindowStartMs === "number"
      ? challenge.resendWindowStartMs
      : challenge.resendWindowStart?.toMillis?.() ?? nowMs;
  const inSameWindow = nowMs - windowStartMs < RESEND_WINDOW_MS;
  const currentResends = inSameWindow ? Number(challenge.resendCount || 0) : 0;
  if (currentResends >= MAX_RESENDS_PER_WINDOW) {
    return {
      ok: false,
      code: "resource-exhausted",
      message: "Too many OTP resend requests. Please try again later.",
    };
  }
  return {
    ok: true,
    nextResendCount: currentResends + 1,
    nextWindowStartMs: inSameWindow ? windowStartMs : nowMs,
  };
}

const MAX_ATTACHMENT_BATCH_SIZE = 25;
const MAX_ATTACHMENT_FILE_BYTES = 50 * 1024 * 1024;
const ALLOWED_ATTACHMENT_TYPES = new Set(["IMAGE", "VIDEO", "DOCUMENT", "AUDIO"]);

function validateAttachmentBatch(items, viewOnce = false) {
  if (!Array.isArray(items) || items.length === 0) {
    return {
      ok: false,
      code: "invalid-argument",
      message: "Select at least 1 item to send.",
    };
  }
  if (items.length > MAX_ATTACHMENT_BATCH_SIZE) {
    return {
      ok: false,
      code: "invalid-argument",
      message: `Maximum ${MAX_ATTACHMENT_BATCH_SIZE} items allowed per send.`,
    };
  }

  const normalizedItems = [];
  for (let i = 0; i < items.length; i += 1) {
    const raw = items[i] || {};
    const messageType = String(raw.messageType || "").trim().toUpperCase();
    if (!ALLOWED_ATTACHMENT_TYPES.has(messageType)) {
      return {
        ok: false,
        code: "invalid-argument",
        message: `Unsupported attachment type at item ${i + 1}.`,
      };
    }
    if (viewOnce && messageType !== "IMAGE" && messageType !== "VIDEO") {
      return {
        ok: false,
        code: "invalid-argument",
        message: "View once is only supported for photos and videos.",
      };
    }
    const mediaUrl = String(raw.mediaUrl || "").trim();
    const storagePath = String(raw.storagePath || "").trim();
    if (!mediaUrl || mediaUrl.length > 2048 || !mediaUrl.startsWith("https://")) {
      return {
        ok: false,
        code: "invalid-argument",
        message: `Invalid uploaded media URL at item ${i + 1}.`,
      };
    }
    if (!storagePath || storagePath.length > 512 || !storagePath.startsWith("chat_media/")) {
      return {
        ok: false,
        code: "invalid-argument",
        message: `Invalid storage path at item ${i + 1}.`,
      };
    }
    const fileName = String(raw.fileName || "").trim().slice(0, 255) || "attachment";
    const mimeType = String(raw.mimeType || "").trim().slice(0, 128) || "application/octet-stream";
    const fileSizeBytes = Number(raw.fileSizeBytes || 0);
    if (!Number.isFinite(fileSizeBytes) || fileSizeBytes < 0 || fileSizeBytes > MAX_ATTACHMENT_FILE_BYTES) {
      return {
        ok: false,
        code: "invalid-argument",
        message: `Attachment size exceeds limit at item ${i + 1}.`,
      };
    }
    const durationRaw = raw.durationMillis;
    const durationMillis =
      durationRaw === null || durationRaw === undefined
        ? null
        : Math.max(0, Math.round(Number(durationRaw)));
    const caption = String(raw.caption || "").trim().slice(0, 1000);

    normalizedItems.push({
      messageType,
      mediaUrl,
      storagePath,
      fileName,
      mimeType,
      fileSizeBytes: Math.round(fileSizeBytes),
      durationMillis,
      caption,
    });
  }

  return {
    ok: true,
    items: normalizedItems,
  };
}

module.exports = {
  ALLOWED_GENDERS,
  MIN_AGE_YEARS,
  OTP_EXPIRY_MS,
  TOKEN_EXPIRY_MS,
  RESEND_COOLDOWN_MS,
  MAX_OTP_ATTEMPTS,
  MAX_RESENDS_PER_WINDOW,
  RESEND_WINDOW_MS,
  MAX_ATTACHMENT_BATCH_SIZE,
  MAX_ATTACHMENT_FILE_BYTES,
  ALLOWED_ATTACHMENT_TYPES,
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
};
