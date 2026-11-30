const { test, mock } = require("node:test");
const assert = require("node:assert/strict");
const adminApp = require("firebase-admin/app");
const adminAuth = require("firebase-admin/auth");
const adminFirestore = require("firebase-admin/firestore");
const adminStorage = require("firebase-admin/storage");
const nodemailer = require("nodemailer");

process.env.OTP_HMAC_SECRET = "test-secret-at-least-16-characters";
process.env.SMTP_HOST = "smtp.example.test";
process.env.SMTP_USER = "test";
process.env.SMTP_PASS = "test";

let user;
let lookupError;
let usernameExists;
let sent;
let challengeWrites;
const ref = {
  get: async () => ({ exists: usernameExists, get: () => "user-1" }),
};
const query = {
  where: () => query,
  get: async () => ({ forEach: () => {} }),
};
const db = {
  collection: (name) => ({
    doc: () => ({ ...ref, collectionName: name }),
    where: () => query,
  }),
  runTransaction: async (fn) => fn({
    get: async () => ({ exists: false }),
    set: () => {},
  }),
  batch: () => ({
    update: () => {},
    set: () => { challengeWrites += 1; },
    commit: async () => {},
  }),
};
const auth = {
  getUserByEmail: async () => {
    if (lookupError) throw lookupError;
    return user;
  },
  getUser: async () => {
    if (lookupError) throw lookupError;
    return user;
  },
};

Object.defineProperty(adminApp, "getApps", { value: () => [{}] });
mock.method(adminAuth, "getAuth", () => auth);
mock.method(adminFirestore, "getFirestore", () => db);
mock.method(adminStorage, "getStorage", () => ({ bucket: () => ({}) }));
mock.method(nodemailer, "createTransport", () => ({
  sendMail: async () => { sent += 1; },
}));
const { initiateForgotPassword } = require("../index");

function reset() {
  user = { uid: "user-1", email: "known@example.com", emailVerified: true, disabled: false };
  lookupError = null;
  usernameExists = true;
  sent = 0;
  challengeWrites = 0;
}

test("unknown email and username return not-found without issuing a challenge", async () => {
  reset();
  lookupError = Object.assign(new Error("not found"), { code: "auth/user-not-found" });
  await assert.rejects(initiateForgotPassword.run({ data: { identifier: "missing@example.com" } }),
    { code: "not-found", message: "No users found, try again." });
  assert.equal(challengeWrites, 0);
  assert.equal(sent, 0);
  reset();
  usernameExists = false;
  await assert.rejects(initiateForgotPassword.run({ data: { identifier: "missing_user" } }),
    { code: "not-found", message: "No users found, try again." });
  assert.equal(challengeWrites, 0);
  assert.equal(sent, 0);
});

test("a lookup failure is not misreported as a missing user", async () => {
  reset();
  lookupError = new Error("backend unavailable");
  await assert.rejects(initiateForgotPassword.run({ data: { identifier: "known@example.com" } }),
    { message: "backend unavailable" });
});

test("a registered account still receives a reset challenge", async () => {
  reset();
  const result = await initiateForgotPassword.run({ data: { identifier: "known@example.com" } });
  assert.ok(result.challengeId);
  assert.equal(challengeWrites, 1);
  assert.equal(sent, 1);
});

test("an unavailable account is not reported as missing", async () => {
  reset();
  user.disabled = true;
  await assert.rejects(initiateForgotPassword.run({ data: { identifier: "known@example.com" } }),
    { code: "failed-precondition", message: "This account cannot reset its password. Please contact support." });
  assert.equal(challengeWrites, 0);
  assert.equal(sent, 0);
});
