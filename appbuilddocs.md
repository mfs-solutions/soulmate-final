# Soulmate release build record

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

Build 2 includes the registered reCAPTCHA App Check site key and clearer
authentication errors. It uses the build environment and signing certificate
above. Verify in Play Console that version code `2` has not already been used
before uploading. Its output-file checksums are:

| Artifact | SHA-256 checksum |
| --- | --- |
| APK | `f083c8b142ab77d861489d33caa1252e5eca3a9f461325fa3f6a6fab3b7fb293` |
| AAB | `91f0034b2405e4ae1a077e7d881829d11982e4a84911d8cec9b086f6359ff858` |
