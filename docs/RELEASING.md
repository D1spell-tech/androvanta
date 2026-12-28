# Android releases

AndroVanta uses one stable GitHub Releases channel. After the signing secrets are configured, each successful push to `main` automatically creates a new signed release. A manual workflow run against `main` does the same. Pull requests and non-main branches run CI and upload an unsigned APK artifact, but do not publish public releases.

## Android build configuration

The values are kept in the root `gradle.properties` and `app/build.gradle.kts`:

- Minimum Android: Android 8.0 Oreo (API 26), `minSdk = 26`.
- Target Android: Android 16 (API 36), `targetSdk = 36`.
- Compile SDK: 36, `compileSdk = 36`.
- Base app version: `androidAppVersionName=0.1.0`.
- Application ID: `com.d1spell.androvanta`.

CI appends the monotonically increasing GitHub Actions workflow run number to the base version:

- Tag and `versionName`: `v0.1.0+BUILD_NUMBER` / `0.1.0+BUILD_NUMBER`.
- Android `versionCode`: the same `BUILD_NUMBER`.

The workflow run number is used so every published build has a unique, increasing Android version code. You do not need to manually edit `versionCode` for every release. When preparing a new app version, update `androidAppVersionName` in `gradle.properties`.

## Universal APK

The app is built with Kotlin and Jetpack Compose and currently bundles `libandroidx.graphics.path.so` for all four Android ABIs:

- `arm64-v8a`
- `armeabi-v7a`
- `x86`
- `x86_64`

Gradle does not split the APK by ABI. CI extracts the ABI directory names from the APK and requires the exact four-ABI set above. The universal-APK check fails if any ABI is missing or an unexpected ABI is added without updating the compatibility policy.

Each GitHub Release contains one APK asset named `AndroVanta.apk`, not separate APK downloads for different CPU architectures. This does not replace testing on physical devices; device and OEM compatibility still need to be validated.

## In-app update contract

The Android app checks the GitHub `/releases/latest` endpoint when it starts.
The release tag must retain the `+BUILD_NUMBER` suffix because that number is
compared with the installed Android `versionCode`.

Each stable release must publish these exact assets:

- `AndroVanta.apk` — the signed universal APK.
- `AndroVanta.apk.sha256` — a SHA-256 checksum generated from that APK.

The in-app updater downloads both assets only after the user selects
**Download update**. It verifies the checksum, application ID and APK
`versionCode` before opening Android's package installer. Android verifies
the signing certificate against the installed app and asks the user to
confirm the update. The app does not silently install APKs. On Android 8.0
and later, the user may need to allow AndroVanta to install apps from this
source in Android settings.

Do not rename the release assets or remove the numeric build suffix without
updating `GithubAppUpdater.kt` and its unit tests.

## One-time release signing setup

A persistent signing key is required so that future APKs can update an existing installation with the same application ID. Create the key once and preserve it securely. Do not generate a new keystore for each release.

### 1. Generate the keystore on Windows

Run in PowerShell with JDK 17 installed:

```powershell
keytool -genkeypair -v -keystore "$HOME\androvanta-release.jks" -storetype JKS -alias androvanta -keyalg RSA -keysize 4096 -validity 10000
```

Choose a strong keystore password. When keytool asks for the private-key password, press Enter to use the same password. In that case, the store and key password secrets will have the same value.

You can also run the command on Linux or macOS; change the keystore path accordingly.

### 2. Add four repository Actions secrets

Open **Settings → Secrets and variables → Actions → New repository secret**:

| Secret name | Value |
|---|---|
| `ANDROVANTA_KEYSTORE_BASE64` | Base64-encoded contents of `androvanta-release.jks` |
| `ANDROVANTA_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROVANTA_KEY_ALIAS` | `androvanta` |
| `ANDROVANTA_KEY_PASSWORD` | Private-key password (same as store password if you pressed Enter) |

To encode the keystore in PowerShell and copy the Base64 value to the clipboard:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\androvanta-release.jks")) | Set-Clipboard
```

Paste the copied value into the `ANDROVANTA_KEYSTORE_BASE64` secret. Add the other three values separately. Do not paste the raw keystore or passwords into an issue, pull request, chat, source file or workflow log.

The repository `.gitignore` already excludes `.jks`, `.keystore`, `.p12` and `.pfx` files, but still keep the keystore outside the repository. Store an encrypted backup in a separate secure location. Losing the key prevents future releases from updating installs signed with it.

Repository settings: https://github.com/D1spell-tech/androvanta/settings/secrets/actions

## How automatic publishing works

1. A push to any branch or a pull request starts Android lint, JVM unit tests and a release APK build.
2. CI verifies that the APK contains native libraries for all four supported ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`), then uploads an unsigned artifact for inspection.
3. Only a successful run on `main` (or a manual run selected on `main`) starts the release job.
4. The release job requires the four secrets, signs the verified APK with the persistent key and checks the signature using `apksigner`.
5. It generates `AndroVanta.apk.sha256`, creates a unique tag such as `v0.1.0+42` and publishes one stable GitHub Release with `AndroVanta.apk` and the checksum.
6. GitHub marks the newly created release as the latest stable release. Older releases remain available.
7. The workflow runs `scripts/reorder-release-history.py`. It is a no-op when the stable release list already matches the former in-app order: publication timestamp descending, then semantic version and numeric build tie-breakers. For an out-of-order legacy list, it first downloads every release asset, checks asset sizes and verifies APK SHA-256 wherever a checksum asset exists. Only after every backup passes those checks does it recreate the release records from oldest publication time to newest. Git tags and APK bytes are preserved; the newest release in the former app ordering is marked latest. GitHub does not allow the original release publication timestamp to be restored after recreation, so the script records each original UTC publication timestamp in that release's notes. GitHub also resets per-asset download counters when release records are recreated. Before deletion, the script reads their counters; after successful recreation it adds that total to `.github/release-downloads-baseline.txt`. The self-hosted README Downloads badge combines this baseline with live release counters, preserving its cumulative total. Individual per-release asset counters cannot be restored through GitHub's API. The next successful `main` release normalizes the current legacy history; later releases normally need no reordering. The comparator and download totals are regression-tested by the CLI CI workflow.

The workflow does not use a separate nightly channel and does not publish unsigned or debug-signed APKs. If a signing secret is missing, the release job fails with a clear message; CI verification itself remains independently useful.

After adding the secrets, you can wait for the next push to `main`, or start **Actions → Android CI and Release → Run workflow** and select `main`. A manual run on a non-main branch only verifies and uploads a CI artifact.

## Download

- Latest APK: https://github.com/D1spell-tech/androvanta/releases/latest/download/AndroVanta.apk
- Release history: https://github.com/D1spell-tech/androvanta/releases

Verify the downloaded APK checksum with PowerShell:

```powershell
Get-FileHash .\AndroVanta.apk -Algorithm SHA256
```

Compare the resulting hash with the contents of `AndroVanta.apk.sha256` attached to the same release.

## Package visibility and Google Play

The package inventory uses Android's `QUERY_ALL_PACKAGES` permission because a debloating / device-management tool needs to review the full installed-app list, not only a fixed set of declared packages. Package inventory, app icons, requested permissions and the bundled UAD-ng catalogue are processed on-device. The app declares `INTERNET` for GitHub release checks and the optional Gemini advisor.

The Gemini API key is supplied by the user, encrypted with a non-exportable Android Keystore AES key and stored locally. Only after the user presses Analyze and confirms the consent dialog, AndroVanta sends Google Gemini the manufacturer, model, device codename, Android version and SDK, total RAM, supported refresh rates and nine explicitly allowlisted current setting values. The package inventory, package names, app labels, usage history and personal files are not included. The API key is sent to Google's Gemini API over HTTPS in the documented `x-goog-api-key` header; it is not sent to an AndroVanta server. Google API usage limits or charges may apply. The model's output is filtered against a local action allowlist and can only be added to the existing reviewable settings plan; it cannot run shell commands or change packages.

The GitHub APK is intended for direct distribution. A future Google Play release would require a Play Console permissions declaration and review for this restricted permission. Approval is not guaranteed; do not publish to Play until the use is accepted. See [Google Play's QUERY_ALL_PACKAGES policy](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en).

## Local build

Install JDK 17, Android SDK Platform 36 and Gradle 8.14.9. Then run:

```sh
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleRelease
```

To reproduce a CI-style version locally, pass a positive build number:

```sh
gradle --no-daemon -PbuildNumber=42 :app:assembleRelease
```

A local build without `buildNumber` uses the base app version and version code 1. CI supplies the actual unique build number automatically.
