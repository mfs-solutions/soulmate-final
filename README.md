# Soulmate app

This document describes the repository configuration and implementation. Deployment
status can change independently of the files in this repository; verify it in the
Firebase project before making operational changes.

## App identity

| Setting | Value |
| --- | --- |
| Android application ID / installed package | `com.metricfluxsolutions.soulmate` |
| Android code and resource namespace | `com.example` |
| App version | `1.2`, version code `4` |
| Minimum / target Android SDK | 24 / 36 |
| Firebase project | `soulmate-9de56` |
| Firebase project number | `249793527056` |
| Firebase Android client package | `com.metricfluxsolutions.soulmate` |
| Firestore database ID | `ai-studio-android-soulmate-d6016722-e8ba-4fb7-bb2e-03d4642ca560` |
| Default Storage bucket in configuration | `soulmate-9de56.firebasestorage.app` |
| Cloud Functions region | `us-central1` |

Version code `1` and version name `1.0` were documented on
**2026-11-30 at 09:04 UTC**. This is the configuration date, not a release
publication date.

The application ID and namespace have different purposes: the application ID
identifies the installed app and its Firebase Android client; `com.example` is
the namespace used by the Kotlin sources and generated resources. See
[`app/build.gradle.kts`](app/build.gradle.kts),
[`app/google-services.json`](app/google-services.json), and
[`firebase_applet_config.xml`](app/src/main/res/values/firebase_applet_config.xml).

## Architecture and features

- The Android app uses Kotlin, Jetpack Compose, Navigation Compose, coroutines,
  Firebase Authentication, Firestore, Cloud Functions, Cloud Storage, and App
  Check. [`MainActivity.kt`](app/src/main/java/com/example/MainActivity.kt)
  initializes App Check and the Compose application.
- [`SoulmateNavGraph.kt`](app/src/main/java/com/example/ui/navigation/SoulmateNavGraph.kt)
  defines splash, sign-up, OTP, login, password reset, dashboard, user search,
  and profile navigation. UI screens are in
  [`ui/screens/`](app/src/main/java/com/example/ui/screens/).
- [`FirebaseAuthRepository.kt`](app/src/main/java/com/example/data/FirebaseAuthRepository.kt)
  calls the authentication functions and signs users in using Firebase custom
  tokens. [`SoulmateRepository.kt`](app/src/main/java/com/example/data/SoulmateRepository.kt)
  contains Firestore, Storage, chat, profile, and follow operations.
- Chat code includes text, media, location, view-once media, typing, presence,
  delivery/read receipts, message forwarding, reporting, and blocking. See
  [`SoulmateModels.kt`](app/src/main/java/com/example/data/SoulmateModels.kt)
  and the repository for the available operations.
- The source logo is
  [`Soulmateappicon.png`](public/assets/logo&appicon/Soulmateappicon.png).
  Android uses copied drawable and launcher resources in
  [`app/src/main/res/`](app/src/main/res/); changing the source PNG alone does
  not automatically regenerate them.

### Follow/following status and known limitations

The UI and Android repository contain follow/following labels, counts, and
operations using `users/{uid}/followers` and `users/{uid}/following`. There are
no follow/unfollow Cloud Functions. The current
[`firestore.rules`](firestore.rules) has no allow rules for those subcollections
and only allows profile owners to update a limited set of fields; consequently
the client transactions cannot be assumed to succeed under those rules. The
transactions also issue writes before some reads, which conflicts with
Firestore transaction ordering. The rules still contain legacy `friends` and
`friend_requests` paths.

The Android source contains frontend validation in
[`AuthValidators.kt`](app/src/main/java/com/example/ui/validation/AuthValidators.kt)
as well as backend validation. No Create Exclusive implementation was found in
the Android source. These are outstanding gaps, not completed functionality.

## Authentication and email

The callable functions validate and process signup, six-digit email OTPs,
username/password login, and password reset. The backend stores OTP hashes
using an HMAC secret, limits attempts and resends, and issues short-lived
verification tokens. Signup completes by creating the Firebase Auth user and
profile. The Android app invokes these functions in `us-central1`.

Email verification for signup and password reset uses a **six-digit email
OTP**, not an email verification or sign-in link. Google sign-in and Google
sign-up are not implemented in the app. Regular login uses an email or
username and password; it does not require an OTP on each login.

Password reset reports `No users found, try again.` for an unknown email or
username and does not open the OTP screen. This intentionally reveals whether
an account exists; the backend retains rate limiting on reset requests.
App Check failures are shown as an app-verification error rather than as an
incorrect-credentials message.

The functions use Nodemailer with Resend SMTP, independently of Firebase
Authentication's own SMTP settings. Configuring SMTP in the Firebase console
does **not** configure the custom OTP functions. Function settings are:

| Parameter | Value / purpose |
| --- | --- |
| `SMTP_HOST` | `smtp.resend.com` |
| `SMTP_PORT` | `587` |
| `SMTP_SECURE` | `false`: connect using STARTTLS rather than implicit TLS |
| `SMTP_FROM` | `Soulmate <no-reply@metricfluxsolutions.com>`; the domain must be verified with Resend |
| `SMTP_USER` | `resend`, stored as a Functions secret |
| `SMTP_PASS` | Resend API key, stored as a Functions secret |
| `OTP_HMAC_SECRET` | Secret used for OTP and verification-token HMACs |
| `IDENTITY_TOOLKIT_API_KEY` | Firebase API key used by the backend login flow |
| `FIRESTORE_DATABASE_ID` | Named Firestore database above |

With `SMTP_SECURE=false`, the function sets `requireTLS: true`, requiring a
STARTTLS upgrade. Port 465 instead uses implicit TLS and would require
`SMTP_SECURE=true`. See [`functions/index.js`](functions/index.js) and
[`functions/.env.example`](functions/.env.example).

For a new deployment, configure the four secret names without putting their
values in source control:

```sh
firebase functions:secrets:set OTP_HMAC_SECRET --project soulmate-9de56
firebase functions:secrets:set IDENTITY_TOOLKIT_API_KEY --project soulmate-9de56
firebase functions:secrets:set SMTP_USER --project soulmate-9de56
firebase functions:secrets:set SMTP_PASS --project soulmate-9de56
```

Pipe the values with `printf 'value' |`, never with `echo`: the CLI stores
what stdin gives it, and on 30 November 2026 all four secrets had been stored
with a trailing newline, which made Resend SMTP authentication fail with
`EAUTH` and would have broken the Identity Toolkit login call. The affected
functions must be redeployed after changing a secret so the new version is
bound. Changing the OTP HMAC secret invalidates outstanding OTPs and
verification tokens.

Set the non-secret parameters in the ignored
`functions/.env.soulmate-9de56` file, using the example as a reference. That
project-specific file is local and is not included in the repository; it must
be configured separately in each deployment environment. Do not copy secret
values into the tracked example file. Changing the OTP HMAC secret invalidates
outstanding OTPs and verification tokens. SMTP delivery and sender-domain
verification should be tested end to end; a successful deploy alone does not
verify email delivery.

## Cloud Functions

[`functions/index.js`](functions/index.js) exports 19 second-generation
callable functions. The `CALL_OPTIONS` and `PROFILE_CALL_OPTIONS` enforce App
Check and use `us-central1`.

| Area | Functions |
| --- | --- |
| Signup and OTP | `initiateSignup`, `resendOtp`, `verifyOtp`, `saveSignupDetails`, `completeSignup` |
| Login and password reset | `loginWithIdentifier`, `initiateForgotPassword`, `resetPasswordWithToken` |
| Profile | `updateUsername`, `updateDateOfBirth` |
| Chat and media | `sendAttachmentBatch`, `openViewOnceMedia`, `finalizeViewOnceCleanup`, `forwardMessage`, `clearChatMessages`, `deleteChatRoom` |
| Safety | `reportUser`, `blockUser`, `unblockUser` |

The functions use Node.js 22. Shared validation and OTP helpers are in
[`authCore.js`](functions/authCore.js). The Android app and Functions must
point to the same database. The functions default to the database ID above,
but a deployed `FIRESTORE_DATABASE_ID` parameter can override it.

## Firebase configuration and rules

[`firebase.json`](firebase.json) selects the named Firestore database, Functions
source, Storage rules, and the local Firestore emulator on `127.0.0.1:8085`.
[`firestore.rules`](firestore.rules) and [`storage.rules`](storage.rules) are
the repository's intended rules; deployed rules must be verified separately.
The Firestore rules default-deny unmatched paths and deny direct client access
to OTP, token, rate-limit, and report records. The Storage rules define access
to `chat_media/{chatId}/{senderId}/{fileName}` and limit uploads to 50 MiB.

The release app installs the reCAPTCHA Enterprise App Check provider using the
public `recaptcha_site_key` in
[`firebase_applet_config.xml`](app/src/main/res/values/firebase_applet_config.xml).
As of 30 November 2026 the `recaptchaenterprise.googleapis.com` API is enabled
for the project and the site key is a project-owned Android key
(`6LcYlTouAAAAAO43JjRCp-Awr96-IA3rY43uZyWv`, display name
`soulmate-android-appcheck`, restricted to this app's package), registered in
Firebase App Check's `recaptchaEnterpriseConfig`. The previous site key
(`6LfkiDku…`) was not owned by this project and could never pass attestation.
The provider is currently a Firebase preview feature. Callable functions
enforce App Check; verify attestation and OTP delivery on a real device after
changing the key or Firebase configuration. Debug variants are disabled.
Developer builds can inject a registered App Check debug token via
`app/src/debug/res/values/app_check_debug.xml` (inert in release builds). See
[`AppCheckInitializer.kt`](app/src/main/java/com/example/data/AppCheckInitializer.kt).

## Build, test, and deploy

- Only the release app variant is enabled. It uses the ignored local keystore
  `signing/soulmate-release.jks`, alias `upload`, and the password in
  `signing/keystore-password.txt` for both the store and key. Keep both files
  backed up securely; they are not included in Git. For other environments,
  `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` override these local
  settings. When the keystore file is absent the release build still succeeds
  but produces **unsigned** outputs (`app-release-unsigned.apk` /
  `app-release.aab`) that must be signed with the real upload key before any
  Play upload; see [`appbuilddocs.md`](appbuilddocs.md) for the exact
  zipalign/apksigner/jarsigner commands.
- Open the root project in Android Studio with the Android SDK and Java
  toolchain required by the configured Android Gradle plugin. The project
  declares Gradle 9.3.1 in
  [`gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties), but
  the repository does not currently contain `gradlew` or the wrapper JAR.
  Signing paths and environment variables are in
  [`app/build.gradle.kts`](app/build.gradle.kts).
- Build the signed release APK and Android App Bundle with
  `gradle :app:assembleRelease :app:bundleRelease`. In this workspace the
  Android SDK is installed at `/home/codespace/Android/Sdk` and configured in
  the ignored `local.properties`; other environments must configure their own
  SDK path. The outputs are `app/build/outputs/apk/release/app-release.apk`
  and `app/build/outputs/bundle/release/app-release.aab`.
- Install the declared Functions dependencies with `npm ci --prefix functions`
  and run `npm test --prefix functions`. The Functions tests cover auth helpers,
  OTP handling, and attachment validation.
- Android unit and instrumented tests are under
  [`app/src/test/`](app/src/test/) and [`app/src/androidTest/`](app/src/androidTest/).
  [`firestore.test.js`](firestore.test.js) contains Firestore emulator rules
  tests; its rules-testing dependencies are not declared in a root package
  manifest.
- Inspect the target before deployment. Typical commands are:

  ```sh
  firebase functions:list --project soulmate-9de56
  firebase firestore:databases:list --project soulmate-9de56
  firebase deploy --only firestore:rules,storage --project soulmate-9de56
  firebase deploy --only functions --project soulmate-9de56
  ```

  A Functions deployment can require billing, enabled Google Cloud APIs,
  access to secrets, and adequate Cloud Run quota. Deployment changes the
  selected live project; review rules and configuration first. If parallel
  function updates exceed quota, deploy individual function selectors.

## Changes and deployment history

- The Android application ID was changed to
  `com.metricfluxsolutions.soulmate` to match the Firebase Android client.
- Logo and launcher image resources were updated from the source PNG.
- The repository was refactored toward follow/following, subject to the
  limitations above.
- Resend SMTP, port 587 and STARTTLS were configured for custom OTP functions;
  Firebase Authentication SMTP is configured separately.
- On 30 November 2026, 19 Functions were listed in `us-central1`, Storage
  rules were deployed, and a seven-day Functions artifact cleanup policy was
  configured. A temporary `soulmate-prod` database was created and later
  deleted at the owner's request. The original named Firestore database was
  retained, and all 19 Functions were redeployed with that database ID.
- On 30 November 2026, the signed release APK and AAB were built and their
  signatures verified against the `upload` keystore. This confirms packaging
  and signing, not end-to-end application behavior.
- On 30 November 2026 (evening), the signup OTP failure was diagnosed and
  fixed end to end: trailing newlines in the `SMTP_USER`,
  `IDENTITY_TOOLKIT_API_KEY`, and `OTP_HMAC_SECRET` secrets were removed, the
  reCAPTCHA Enterprise API was enabled, a project-owned Android reCAPTCHA key
  was created and wired into App Check and the app, and seven auth functions
  were redeployed with the corrected secret versions (the deployed
  `initiateForgotPassword` with its anti-enumeration decoy was left
  untouched because the repository copy is older than the deployed one). A
  real App Check JWT passed `initiateSignup` and an OTP email dispatched
  successfully. Build 3 (version code 3, version name 1.1) was produced with
  these fixes and device-tested: email OTP verification passed, but the
  username step failed with a raw "INTERNAL" because the runtime service
  account could not sign custom tokens. Build 4 (version code 4, version
  name 1.2) fixed that (IAM token-creator grant, non-fatal custom-token
  fallback, friendly error mapping) and the signup flow was verified
  end to end server-side; both builds are recorded in
  [`appbuilddocs.md`](appbuilddocs.md).
- These observations do not establish that the currently deployed rules or
  every user flow have been verified end to end.
