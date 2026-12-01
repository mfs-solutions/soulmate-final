# Soulmate release build record

## Build 4

| Item | Recorded value |
| --- | --- |
| Application ID | `com.metricfluxsolutions.soulmate` |
| Build variant | `release` |
| Version code | **4** |
| Version name | `1.2` |
| Created | 2026-12-01 (signed) |
| Publication/upload status | **Signed with the real upload key — fixes the v3 username-creation failure** |
| Source state | Signup error-handling hardening (server + client), see below |

Build 4 fixes the failure found in first real-device testing of Build 3
(2026-12-01 ~04:19 UTC): email OTP verification passed, but the username step
showed a raw "Failed, INTERNAL" and a retry said "verification session
expired".

**Root cause (confirmed in Cloud Logging):** `completeSignup` created the
Firebase Auth user, reserved the username, wrote the profile and the Personal
Space chat, and consumed the verification session — then crashed on the very
last line, `auth.createCustomToken(uid)`, with
`Permission 'iam.serviceAccounts.signBlob' denied`. Because the crash happened
AFTER the session was consumed, the retry could only say "session expired".
The generic gen2-functions cause: the runtime service account
(`249793527056-compute@developer.gserviceaccount.com`) lacked
`roles/iam.serviceAccountTokenCreator` on itself; the role was granted on
2026-12-01 via the IAM API (script `scripts/grant-signblob.sh`).

**Server fixes (functions/index.js, deployed 2026-12-01):**

- `createCustomToken` is wrapped with one retry; on failure the call still
  succeeds (`customToken: null`, `requiresSignIn: true`) because the account
  already exists — the client falls back to credential sign-in instead of
  failing.
- `completeSignup` pre-check: a retry against an already-consumed SIGNUP
  session whose token doc has `uid` now returns
  `failed-precondition` "This signup was already completed. Please sign in
  with your email and password." instead of the misleading "session expired".
- `saveSignupDetails` wraps unexpected failures in a clean internal error
  message.

**Client fixes:**

- `FirebaseAuthRepository.mapAuthException` now maps
  `INTERNAL`/`UNKNOWN`/`DATA_LOSS` (and bare code strings) to
  "Something went wrong on our side. Please try again." — raw codes can never
  reach the UI.
- `completeSignup` falls back to `signInWithEmailAndPassword` when the server
  could not mint a custom token, so signup still ends signed-in.
- The username and details screens route instead of dead-ending: "already
  created" errors show "Go to Sign In" (email prefilled), expired sessions
  show "Start Signup Again".

**E2E proof (2026-12-01, against the deployed functions):** with a debug
App Check JWT and a synthetic `auth_tokens` doc written directly into the
app's Firestore database
(`ai-studio-android-soulmate-d6016722-e8ba-4fb7-bb2e-03d4642ca560` — note both
the app and the functions use this named database, NOT `(default)`):
saveSignupDetails validated, completeSignup returned a non-null customToken,
the repeat call returned the "already completed" precondition error, and the
profile/username/welcome-chat docs were all created. Test data was deleted
afterwards (script `scripts/e2e-signup-v4.py`).

**Important consequence for Build 3 testers:** signup DID complete server-side
even though the app showed INTERNAL. The account (uid `9CHce8r60CViYgJx0pM9GMZ5KUy2`,
username `founder`) exists with email verified — it can be used to sign in
directly; no re-signup needed.

Version code `4` is the next free code; verify in Play Console before upload.

| Artifact | SHA-256 checksum (signed) |
| --- | --- |
| APK | `3ba47fbd9e248f40f9e3caea0f21bba3a41b4515be5464607fff217bd76fab39` |
| AAB | `ec0e2adead16bf4058bc41ade8096928ab5b04fc13093481548c638ed4b7da4b` |

## Build 3

| Item | Recorded value |
| --- | --- |
| Application ID | `com.metricfluxsolutions.soulmate` |
| Build variant | `release` |
| Version code | **3** |
| Version name | `1.1` |
| APK created | 2026-11-30 22:52 UTC (signed) |
| AAB created | 2026-11-30 22:52 UTC (signed) |
| Timestamp source | Local output-file modification times |
| Publication/upload status | **Signed with the real upload key — ready for Play closed testing upload** |
| Source state | Working tree with the auth fixes described below |

Build 3 contains the complete signup/login auth fix. Both artifacts were
produced by the same source state.

**Auth fixes included in Build 3 (all verified server-side before packaging):**

- `SMTP_USER` secret was stored as `resend\n` (trailing newline) and failed
  Resend SMTP auth (`EAUTH`). Fixed and redeployed; SMTP `verify()` passes.
- `IDENTITY_TOOLKIT_API_KEY` and `OTP_HMAC_SECRET` had the same trailing
  newline; both normalized and the seven auth functions redeployed with the
  new secret versions. Use `printf 'value' | firebase functions:secrets:set`,
  never `echo`, to avoid re-introducing this.
- The reCAPTCHA Enterprise API (`recaptchaenterprise.googleapis.com`) was
  **disabled** for the project and **no reCAPTCHA key existed** — the site key
  baked into previous builds (`6LfkiDku…`) was not owned by this project, so
  release builds could never complete App Check attestation. The API is now
  enabled and a project-owned Android key was created:
  `6LcYlTouAAAAAO43JjRCp-Awr96-IA3rY43uZyWv`
  (display name `soulmate-android-appcheck`, package-restricted to
  `com.metricfluxsolutions.soulmate`). Firebase App Check
  `recaptchaEnterpriseConfig.siteKey` and
  `app/src/main/res/values/firebase_applet_config.xml` both point to it.
- End-to-end proof on 2026-11-30 22:00 UTC: a real App Check JWT passed
  `initiateSignup`, the OTP challenge was created, and the email dispatched
  without SMTP errors (App Check `app: VALID` in Cloud Logging).
- A debug-token fallback was added for developer builds
  (`app/src/debug/res/values/app_check_debug.xml` + `AppCheckInitializer.kt`);
  it is inert in release builds because debug variants are disabled.

**Signing:** an initial build at 22:29 UTC was unsigned because the keystore
was absent on that build machine, and `app/build.gradle.kts` falls back to
unsigned release outputs when `signing/soulmate-release.jks` is absent. The
keystore and its password file were then restored into `signing/` (they are
Git-ignored; keep backups outside Git), and the build was repeated at
22:52 UTC with the same source state. `apksigner verify --print-certs` on the
APK and `jarsigner -verify` on the AAB both report the upload certificate
matching the one recorded under Build 1:

- Certificate SHA-256:
  `93:7B:32:91:C3:02:69:E7:97:65:F5:D1:AB:F0:6C:FE:82:E1:DF:30:8E:50:44:B0:5B:72:55:25:E1:9D:53:8B`
- Key alias: `upload` (PKCS12 keystore)
- The uploaded `google-services (2).json` checked at build time was
  byte-identical to `app/google-services.json`, so no configuration swap was
  needed.

On any machine that has the keystore, a plain
`gradle :app:assembleRelease :app:bundleRelease` signs automatically. If you
must sign unsigned outputs manually instead:

```sh
# APK (zipalign must run before apksigner)
zipalign -f -p 4 app-release-unsigned.apk soulmate-aligned.apk
apksigner sign --ks signing/soulmate-release.jks --ks-key-alias upload \
  --ks-pass pass:"$(cat signing/keystore-password.txt)" \
  --key-pass pass:"$(cat signing/keystore-password.txt)" \
  --out soulmate-v3-release.apk soulmate-aligned.apk

# AAB
jarsigner -keystore signing/soulmate-release.jks -storepass "$(cat signing/keystore-password.txt)" \
  -keypass "$(cat signing/keystore-password.txt)" -signedjar soulmate-v3-release.aab app-release.aab upload
```

Version code `3` was chosen because code `2` is already used by the closed
testing release; verify in Play Console that `3` is unused before uploading.

| Artifact | SHA-256 checksum (signed) |
| --- | --- |
| APK | `e1561924d2c1de9a46a6cf1b52ba7ce43558baba029e839d18862d9e4ce6354c` |
| AAB | `ee52b7acc60ec8bc91eb60293a8017d280dee0de4abf8d6b57ba8dd73f674325` |

For reference, the superseded unsigned outputs were
`cf9e201d…a01d2` (APK) and `93542a52…7abc` (AAB); they were replaced by the
signed artifacts above and should not be uploaded.

## Build 1

| Item | Recorded value |
| --- | --- |
| Application ID | `com.metricfluxsolutions.soulmate` |
| Build variant | `release` |
| Version code | **1** |
| Version name | `1.0` |
| APK created | 2026-11-30 09:21:15 UTC |
| AAB created | 2026-11-30 09:21:16 UTC |
| Timestamp source | Local output-file modification times |
| Publication/upload status | Not verified |
| Source state | Based on commit `c0ba788`, with uncommitted release-signing and follower-screen build fixes |

Both artifacts were produced by the same release build, so they share version
code `1`. A successful build does not mean either artifact was uploaded or
published.

| Artifact | Output path | SHA-256 checksum |
| --- | --- | --- |
| APK | `app/build/outputs/apk/release/app-release.apk` | `1508a5dd8d9b5ef0e53099c33df0fb0e2e3e5b4cb5fdb5cea926c9cb10873d40` |
| AAB | `app/build/outputs/bundle/release/app-release.aab` | `e4bfa39a9f625c7cfc7168235c92e75b34e285c191ea8cf13f13c0a542cb70bd` |

These are Gradle build outputs and can be overwritten by a subsequent build.
Save copies and record their checksums when retaining a release.

## Build environment

- Command: `gradle :app:assembleRelease :app:bundleRelease`
- Gradle actually used: `9.8.2`; the repository's wrapper configuration specifies
  `9.3.1`, but the wrapper script and JAR were absent.
- Android Gradle plugin: `9.1.1`; Kotlin plugin: `2.4.21`.
- Java: Microsoft OpenJDK `25.0.5`; Java source/target compatibility: `11`.
- Android SDK platform: `36.1` revision `1`; build tools used: `36.0.0`.
- Minimum SDK: `24`; target SDK: `36`.
- SDK location in this workspace: `/home/codespace/Android/Sdk`, configured in
  ignored `local.properties`.
- Release signing: local `signing/soulmate-release.jks`, alias `upload`;
  the keystore and its password file are Git-ignored. Environment variables
  can override the local settings; see [`app/build.gradle.kts`](app/build.gradle.kts).
- Signing certificate SHA-256:
  `93:7B:32:91:C3:02:69:E7:97:65:F5:D1:AB:F0:6C:FE:82:E1:DF:30:8E:50:44:B0:5B:72:55:25:E1:9D:53:8B`.
- APK signature was verified with `apksigner`; the AAB signature was verified
  with `jarsigner`. Both certificates matched the local upload key.

## Avoiding version-code conflicts

The version is set in `defaultConfig` in
[`app/build.gradle.kts`](app/build.gradle.kts). Android updates require a
higher version code than the installed version, and Google Play requires a
new version code for each uploaded release artifact.

Before the next release build:

1. Check Google Play Console for the highest version code already used for
   this application across all tracks, including testing and drafts. Also
   check any other release records or builds distributed outside Play. This
   file does not establish what has been uploaded.
2. Set `versionCode` to a **previously unused integer greater than the highest
   relevant code**. If `1` is the highest used code, use `2`; if another build
   has already used `2`, choose a higher unused number. Update `versionName`
   as appropriate.
3. Use the same release signing key as required for the distribution channel.
   The local key is the upload key; if Play App Signing is enabled, verify the
   Play app-signing certificate separately in Play Console.
4. Build and verify the outputs, then append a new row to the build history
   below with the actual code, version name, UTC time, artifact checksums, and
   upload status. Update this record whenever another build consumes a version
   code.

For a local rebuild that is not uploaded or distributed, code `1` can still be
used for testing. Do not treat this file alone as a guarantee of an unused
code: other machines or Play Console may have newer releases.

## Build history

| Version code | Version name | Built (UTC) | Status |
| --- | --- | --- | --- |
| 1 | 1.0 | 2026-11-30 09:21 | Signed APK and AAB built; upload status not verified |
| 2 | 1.0 | 2026-11-30 10:15 | Local build superseded; upload status not verified |
| 2 | 1.0 | 2026-11-30 10:21 | Signed APK and AAB rebuilt; upload status not verified; real-device OTP test pending |
| 3 | 1.1 | 2026-11-30 22:29 | Unsigned APK and AAB built (keystore absent); superseded |
| 3 | 1.1 | 2026-11-30 22:52 | Signed APK and AAB rebuilt with the real upload key (certificate verified); deployed to closed testing and device-tested |
| 4 | 1.2 | 2026-12-01 | **Fixes v3 username-creation INTERNAL: signBlob IAM granted to runtime SA, createCustomToken failure made non-fatal, raw error codes removed from UI; server E2E-verified end to end** |

Build 2 includes the registered reCAPTCHA App Check site key and clearer
authentication errors. It uses the build environment and signing certificate
above. Verify in Play Console that version code `2` has not already been used
before uploading. Its output-file checksums are:

| Artifact | SHA-256 checksum |
| --- | --- |
| APK | `f083c8b142ab77d861489d33caa1252e5eca3a9f461325fa3f6a6fab3b7fb293` |
| AAB | `91f0034b2405e4ae1a077e7d881829d11982e4a84911d8cec9b086f6359ff858` |
