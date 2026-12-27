# Android releases

The Android workflow builds the app and runs lint plus JVM tests on pushes and pull requests. The release artifact is signed only in a tag-triggered job.

## Required GitHub Actions secrets

Create a dedicated Android release keystore locally. Do not commit the keystore or passwords.

Example:

```sh
keytool -genkeypair -v -keystore androvanta-release.jks -alias androvanta \
  -keyalg RSA -keysize 4096 -validity 10000
```

Add these repository Actions secrets:

- `ANDROVANTA_KEYSTORE_BASE64` — Base64 of the complete JKS file.
- `ANDROVANTA_KEYSTORE_PASSWORD` — keystore password.
- `ANDROVANTA_KEY_ALIAS` — key alias.
- `ANDROVANTA_KEY_PASSWORD` — key password.

On Windows PowerShell, encode the keystore with:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes(".\androvanta-release.jks"))
```

The same keystore must be kept for every future release. Losing it prevents publishing an APK that can update an existing installation under the same application ID.

## Package visibility

The package inventory uses Android's `QUERY_ALL_PACKAGES` permission because a debloating / device-management tool needs to review the full installed-app list, not only a fixed set of declared packages. The current app processes this inventory locally; it does not declare the INTERNET permission or upload package data.

The GitHub APK is intended for direct distribution. A future Google Play release would require a Play Console permissions declaration and review for this restricted permission. Approval is not guaranteed; do not publish to Play until the use is accepted. See [Google Play's QUERY_ALL_PACKAGES policy](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en).

## Publish

1. Update `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run the Android CI and confirm the build, lint and unit tests pass.
3. Create and push a version tag, for example `v0.1.0`.
4. The workflow signs the release APK, verifies its signature and publishes the APK plus SHA-256 checksum.

Pull-request and branch builds upload an unsigned APK artifact for inspection; they do not publish a public release.

## Local build

Install JDK 17, Android SDK Platform 36 and Gradle 8.13, then run:

```sh
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleRelease
```

Until the release keystore secrets are configured, the tag-triggered release job intentionally fails instead of publishing an APK signed with a disposable debug key.
