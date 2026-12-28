# AndroVanta

[Russian documentation](README.ru.md)

<p align="center">
  <a href="https://github.com/D1spell-tech/androvanta/releases/latest"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/latest-release.svg" alt="Latest release" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/actions/workflows/android.yml"><img src="https://github.com/D1spell-tech/androvanta/actions/workflows/android.yml/badge.svg?branch=main" alt="Android CI" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/actions/workflows/ci.yml"><img src="https://github.com/D1spell-tech/androvanta/actions/workflows/ci.yml/badge.svg?branch=main" alt="CLI CI" /></a>
  <a href="https://github.com/D1spell-tech/androvanta/releases"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/downloads.svg" alt="Downloads" /></a>
  <a href="LICENSE"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/license.svg" alt="License" /></a>
  <a href="https://developer.android.com/about/versions/oreo"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/minimum-android.svg" alt="Minimum Android" /></a>
  <a href="https://developer.android.com/about/versions/16"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/target-android.svg" alt="Target Android" /></a>
  <br />
  <a href="https://developer.android.com/guide/topics/manifest/uses-sdk-element"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/target-sdk.svg" alt="Target SDK" /></a>
  <a href="https://developer.android.com/studio/releases/platforms"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/compile-sdk.svg" alt="Compile SDK" /></a>
  <a href="https://github.com/D1spell-tech/androvanta#android-compatibility"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/abi.svg" alt="ABI" /></a>
  <a href="https://kotlinlang.org/"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/kotlin.svg" alt="Kotlin" /></a>
  <a href="https://developer.android.com/compose"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/jetpack-compose.svg" alt="Jetpack Compose" /></a>
  <a href="https://www.gnu.org/software/bash/"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/bash.svg" alt="Bash" /></a>
  <a href="https://learn.microsoft.com/windows-server/administration/windows-commands/windows-commands"><img src="https://raw.githubusercontent.com/D1spell-tech/androvanta/main/.github/badges/windows.svg" alt="Windows" /></a>
</p>

AndroVanta is an Android diagnostics, debloating and system-tuning project. It is being reworked around a shared, capability-aware operation engine with two clients: a native Android app and a CLI for Termux, Linux, macOS and Windows. The current CLI retains its Bash and Windows CMD entry points and uses ADB, Shizuku (rish) or root.

> **Current profile target:** Xiaomi 14T (degas), HyperOS 3, Android 16. The package catalogue has not been validated as a universal Xiaomi / Redmi / POCO debloat list.

## Current features

- Read-only diagnostics for battery state and estimated drain, RAM and memory pressure, CPU load and top processes, wakelocks, job quotas, thermal status / exposed sensors, storage fullness and available eMMC / UFS health descriptors.
- Package recommendations based on a curated TSV catalogue.
- Package actions (safe_to_remove, disable_only, critical) with an additional hard-coded critical-package guard.
- Local snapshots of package state, original AppOps modes and selected settings before changes.
- Restore from a chosen snapshot.
- Read-back verification after package, AppOps and settings changes; unconfirmed operations are reported as failures.
- Restore verifies the resulting package, AppOps and settings state and returns a non-zero exit code if restoration is incomplete.
- Dry-run mode and selected reversible settings, including optional Private DNS and mobile-data-always-on control.

The Android app now supports standard package inspection plus privileged actions through Root or Shizuku (ADB-shell level, UID 2000; UID 0 when Shizuku itself is started as root). The Shizuku transport uses a UserService backend and a remote-process fallback. Package actions include disable / enable and uninstall-for-current-user, with a shared protected-package guard; dangerous runtime permissions can be reviewed and changed separately. Package details show installed app icons, declared permissions, dependencies and offline UAD-ng descriptions. Filters cover app type, enabled state, UAD-ng catalogue group and upstream removal class.

The Tuning screen now opens with Prune-style thematic cards for Profiles, Animations, Display, Background, Advanced, Maintenance and Smart optimization. Each card opens its own category. Existing profiles, individual settings and one-time cache / storage / ART maintenance actions remain reviewable before use. Persistent settings save their original values, apply from a fixed allowlist and verify by reading back; the restore point remains available in the Profiles category. Maintenance jobs are explicitly marked non-reversible. No CPU/GPU clocks, voltage tables, thermal limits or arbitrary sysfs paths are changed.

The new Debloat screen offers Minimal, Balanced, Aggressive and Custom presets with a package review step. Its first device profile is restricted to Xiaomi 14T (2406APNFAG / degas), HyperOS 3 and Android 16. It uses the project-specific package allowlist, not the full UAD-ng database as an action list. Packages marked disable_only always require manual selection; critical and unsafe entries are excluded. The app only disables packages for the current Android user and stores a local list of packages it disabled so they can be re-enabled later. Other device profiles are not enabled until their package lists are checked.

Smart optimization is optional. After the user supplies a Gemini API key and confirms the data transfer, AndroVanta sends Google Gemini only the device manufacturer/model/codename, Android version/API level, total RAM, supported refresh rates and nine current allowlisted setting values. It does not send installed package names, app labels, usage history or personal files. The key is encrypted with Android Keystore. Gemini can only choose from six predefined setting actions; the user must add each suggestion to the existing reviewable change plan. No AI action is applied automatically.

The Android app checks the latest stable GitHub Release when it starts. When an update is available, the user can download the universal APK; AndroVanta verifies its SHA-256 checksum, package ID and versionCode before opening Android's package installer. Android requires the user to confirm installation (and may require enabling installs from this source). Package inventory, icons, permissions and UAD-ng descriptions are processed locally. Installed package lists are not uploaded. Device details and the current allowlisted Android settings are sent to Google only when the user explicitly starts Gemini analysis and accepts its consent dialog. The existing CLI remains available; its package apply profile is still limited to Xiaomi 14T / HyperOS 3 / Android 16.

The project does **not** flash firmware, unlock the bootloader, write partitions or use Fastboot.

## Android app foundation (0.1.0)

The Android app has five main sections:

- **Overview:** device identity and separate Root / Shizuku access status, including the active UID level.
- **Packages:** app icons, search, filters for User / System / Protected, enabled state, UAD-ng catalogue and removal class; tap a package for its description, dependencies, permissions and supported actions.
- **Tuning:** reversible settings and profiles through the available privileged shell, plus separately confirmed maintenance jobs that cannot be fully undone.
- **Debloat:** Minimal, Balanced, Aggressive and Custom presets for the validated Xiaomi 14T profile; selection review, disable-only operations and local restore.
- **Tuning:** category cards open dedicated groups for profiles, animations, display, background, advanced options, maintenance and optional Gemini analysis.
- **Settings:** English / Russian / system language, System / Light / Dark / AMOLED theme, preset palettes and a custom palette with editable `#RRGGBB` fields.

Language and appearance choices are stored locally on the device. Material You uses Android dynamic wallpaper colors on Android 12 (API 31) and later; older versions fall back to the AndroVanta palette. The app icon is an adaptive vector mark built around an angular AndroVanta “A” and an upward accent.

Package inspection and UAD-ng lookup run locally. The Debloat screen is separately gated to the exact Xiaomi 14T (2406APNFAG / degas), HyperOS 3 and Android 16 profile; only package IDs from the project's curated allowlist can be selected. All Debloat actions use Package Manager disable / enable operations, never uninstall, and the restore list contains only packages disabled by AndroVanta. Package mutations are blocked for packages in the shared protected list. Shizuku shell access is not misrepresented as root: the app shows the UID and uses only commands supported by the active access tier. Persistent tuning values are limited to an explicit settings allowlist, snapshotted before the first modification and read back after writing. Cache trim, storage maintenance and dex optimisation are separate opt-in jobs because their effects cannot be fully rolled back. The app does not expose a user-entered generic shell, arbitrary kernel writes, clock/voltage changes or thermal-limit changes.

Build and release instructions are in [docs/RELEASING.md](docs/RELEASING.md). Every successful push to `main` (and a manual run against `main`) publishes a new stable GitHub Release after lint, JVM tests and the universal APK build pass. The workflow signs the APK with the project's persistent release keystore, verifies the signature and attaches a SHA-256 checksum. The first release requires the four signing secrets described below.

## Android compatibility

- Minimum Android version: **Android 8.0 Oreo (API 26)** (`minSdk = 26`).
- Target Android version: **Android 16 (API 36)** (`targetSdk = 36`).
- Compile SDK: **36** (`compileSdk = 36`).
- Application ID: `com.d1spell.androvanta`.
- Distribution format: **one universal APK** named `AndroVanta.apk`; CI does not create per-ABI APK splits.
- The APK contains native libraries for all four Android ABIs: `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`. CI checks that the full set is present before publishing. One APK therefore covers these CPU architectures without separate downloads. This is a packaging property, not a claim that every device model has been physically tested.

## Automatic releases

[Download the latest AndroVanta APK](https://github.com/D1spell-tech/androvanta/releases/latest/download/AndroVanta.apk) · [Release history](https://github.com/D1spell-tech/androvanta/releases)

- A successful `main` build produces one stable release; there are no separate nightly or beta channels.
- The release tag is `v0.1.0+BUILD`, where `BUILD` is the monotonically increasing GitHub Actions run number. The same number becomes Android `versionCode`; the APK `versionName` is `0.1.0+BUILD`.
- Every release contains the same single universal APK asset, `AndroVanta.apk`, and `AndroVanta.apk.sha256`. Previous releases remain available.
- Stable GitHub Releases use the same order as the former in-app list: publication timestamp descending, then semantic version and numeric build as tie-breakers. The workflow normalizes the legacy order after publishing a successful release; tags and APK bytes are retained, and each original publication timestamp is recorded in its release notes because GitHub cannot restore the old timestamp after recreating a release. The cumulative README Downloads badge adds a stored baseline so its total is preserved when GitHub resets individual release-asset download counters during this one-time normalization.
- Pull requests and non-`main` branches run checks and upload an unsigned APK artifact for inspection; they do not publish public releases.
- To enable signing, configure the four repository Actions secrets: `ANDROVANTA_KEYSTORE_BASE64`, `ANDROVANTA_KEYSTORE_PASSWORD`, `ANDROVANTA_KEY_ALIAS` and `ANDROVANTA_KEY_PASSWORD`. See [docs/RELEASING.md](docs/RELEASING.md) for the exact setup steps. Without those secrets the release job deliberately stops instead of publishing an unsigned or debug-signed APK.
- After the secrets are saved, a push to `main` publishes automatically. You can also run **Actions → Android CI and Release → Run workflow** and select `main` to publish without making an empty commit.

## Compatibility

| Environment | Entry point | Access |
|---|---|---|
| Android app | AndroVanta APK | Root / Shizuku package actions, Xiaomi 14T Debloat presets, UAD-ng reference data, reversible settings and optional Gemini suggestions |
| Android / Termux | optimize.sh / androvanta | Shizuku (rish) or root |
| Linux / macOS | optimize.sh | ADB |
| Windows | windows/androvanta.cmd / windows/optimize.cmd | ADB |

A real apply is gated to Xiaomi 14T (degas), Android 16 and HyperOS 3 with official-build markers: Xiaomi brand/fingerprint, user build, release-keys and green Verified Boot. The version is labelled HyperOS only when these markers pass. These local properties are a cautious compatibility signal, not remote cryptographic attestation from Xiaomi. Other Xiaomi / Redmi / POCO models are not implicitly supported by this package list. --allow-unsupported-device bypasses the gate; use it only after reviewing every package action for that model and ROM. Diagnose remains read-only on unrecognised devices.

## Quick start

The branded `androvanta` launcher delegates to the retained `optimize.sh` implementation. The original `optimize.sh` and `windows/optimize.cmd` commands remain supported for compatibility.

Clone the repository and enter its directory before following the platform-specific instructions:

```sh
git clone https://github.com/D1spell-tech/androvanta.git
cd androvanta
```

### Termux + Shizuku

1. Install required command-line tools:

   ```sh
   pkg update && pkg install -y git bash coreutils grep sed gawk
   ```

2. Enable Wireless debugging, start Shizuku and grant Termux access.
3. Run a read-only diagnosis and preview:

   ```sh
   chmod +x optimize.sh androvanta
   ./androvanta diagnose
   ./androvanta apply --dry-run
   ```

4. Review the report and proposed package actions. Run a real apply only when you understand the changes:

   ```sh
   ./androvanta apply
   ```

The script looks for rish in PATH, ~/rish, ~/bin/rish and $PREFIX/bin/rish. If needed, obtain it from the official [Shizuku rish directory](https://github.com/RikkaApps/Shizuku/tree/master/rish), not from third-party mirrors.

### Root

```sh
chmod +x optimize.sh androvanta
./androvanta diagnose
./androvanta apply --dry-run
./androvanta apply
```

### Linux / macOS with ADB

Install Android Platform Tools, enable USB debugging and accept the device RSA prompt:

```sh
./androvanta diagnose
./androvanta apply --dry-run
./androvanta apply --serial=DEVICE_SERIAL
```

ADB_SERIAL can be used instead of --serial. The connection check uses the selected serial too.

### Windows with ADB

Add adb.exe to PATH, or place it in platform-tools under the repository root:

```bat
windows\androvanta.cmd diagnose
windows\androvanta.cmd apply --dry-run
windows\androvanta.cmd apply
windows\androvanta.cmd restore snapshots\SNAPSHOT_ID
```

Set ADB_SERIAL to select a device. Windows currently supports the ADB workflow, --dry-run, --dns HOST, --trim-caches, --disable-mobile-data-always-on and --allow-unsupported-device. Bash-only options --compile and --force-overlay-disable are not available in CMD. The app freezer is probed read-only and is not enabled automatically.

## Commands and options

| Command / option | Behaviour |
|---|---|
| diagnose | Read-only inspection and package recommendations; default command. |
| apply | Snapshot, package actions, selected AppOps restrictions and settings changes. |
| restore SNAPSHOT_DIR | Restore recorded package states, AppOps modes and settings. |
| --dry-run | Preview without changing the device. Local diagnostic and snapshot files may still be written. |
| --mode | Force the Bash transport (adb, shizuku or root). |
| --serial=SERIAL | Select the ADB device. |
| --dns | Set Android Private DNS (Bash: --dns=HOST; Windows: --dns HOST). Omitted by default; current DNS is left unchanged. |
| --disable-mobile-data-always-on | Set `global mobile_data_always_on=0`. This does not disable cellular data, but may slow the handover from Wi-Fi to mobile data. Opt-in; unchanged by default. |
| --allow-unsupported-device | Bypass the current Xiaomi 14T compatibility gate. This does not make the Xiaomi package list universal; it still runs the same profile and requires manual review. |
| --compile | Run cmd package compile -m speed-profile -a (Bash only; may take time and increase device temperature). |
| --force-overlay-disable | Set disable_hw_overlay=1 (Bash only; opt-in). |
| --trim-caches | Explicitly request pm trim-caches; disabled by default because caches are recreated and may make first launches slower. |
| NO_COLOR=1 | Disable coloured output. |

## Diagnostic reports

Both entry points write raw, read-only measurements under `diagnostics/`. Windows prints a compact colour-coded console summary; the full assessment and history stay in `assessment.txt`, `history_summary.txt` and `history.csv`. Raw process / CPU data is kept in separate diagnostic files instead of being dumped into the console. Start with `assessment.txt`, then inspect the source files as needed:

- `battery.txt`, `battery_sysfs.txt`, `battery_drain.txt` — charge level, temperature, Android health/status, readable cycle / full-charge capacity fields, and Android's estimated power-use breakdown.
- `meminfo.txt`, `pressure_memory.txt` — RAM totals and Linux memory-pressure stall information (PSI), when exposed by the build.
- `cpu_summary.txt`, `cpuinfo.txt`, `top.txt`, `processes.txt` — load average, logical core count, CPU-consuming processes and a process snapshot.
- `thermalservice.txt`, `thermal_zones.txt` — Android thermal status and sensor readings exposed by the kernel / thermal service.
- `storage.txt`, `storage_health.txt` — data partition usage and any readable eMMC / UFS lifetime descriptors.
- Existing power and background-activity reports include `wakelocks.txt`, `jobscheduler_quota.txt` and `activity_processes.txt`.
- `history.csv` and `history_summary.txt` accumulate repeated snapshots and show observation count plus mean / minimum / maximum.

The overall condition score in `assessment.txt` is a transparent heuristic over the metrics that were actually readable. Its data-coverage value is essential: unavailable sensors or sysfs fields are excluded rather than treated as zero. It is not a percentage of how "optimized" the phone is, a hardware-health certification, or a before/after benchmark. Process count and RAM occupancy alone are not considered problems. See [docs/ASSESSMENT.md](docs/ASSESSMENT.md) for weights, thresholds and limitations.

ADB / Shizuku may not be allowed to read battery capacity, cycle count, thermal zones or storage-health descriptors on every firmware. Such fields are explicitly shown as unavailable; root may expose more, but availability is device- and kernel-dependent. The diagnostic command does not change settings or kill processes.

## Important limitations

- registry/packages.tsv is the runtime catalogue used by Bash and CMD. A package name match does not make an action safe on every ROM.
- registry/xiaomi14t_hyperos3.json stores descriptive profile metadata; the scripts read the TSV, not JSON. See [docs/REGISTRY.md](docs/REGISTRY.md).
- A snapshot is not a full device backup and cannot restore user data.
- pm trim-caches is opt-in (--trim-caches); it clears recreatable app caches, which the snapshot cannot restore.
- The current CMD/Bash packages.tsv profile is still Xiaomi 14T-specific. --allow-unsupported-device bypasses the gate but does not select a safe profile for another OEM.
- No CPU/GPU frequency, governor, scheduler or thermal-limit changes are applied. The app-freezer state is only probed; it is not changed automatically.
- Optional package compilation changes generated optimisation artefacts and is not undone by restore.
- The diagnostic score is an inspection aid, not proof of optimization or a before/after benchmark. Successful execution does not prove that battery life or performance improved.
- After applying changes, reboot and verify calls, SMS, mobile data, Wi-Fi, Bluetooth, NFC, notifications, camera, banking apps and Xiaomi-specific features you rely on.

When unsure, run diagnose, inspect diagnostics/recommendations.txt, then use apply --dry-run. Do not apply a change merely because a package appears in the catalogue.

## Repository layout

```text
.github/workflows/ci.yml   CLI CI checks
.github/workflows/android.yml Android app CI and automatic releases
docs/                     Architecture, registry and assessment documentation
diagnostics/              Generated local reports (ignored)
lib/                      Bash modules, including read-only assessment
registry/                 Runtime TSV catalogue and profile metadata
snapshots/                Local rollback data (ignored)
tests/                    Offline regression tests
windows/                  Windows ADB entry point and diagnostics.ps1
optimize.sh               Existing Bash CLI
androvanta                Branded Bash CLI alias
app/                      Android application
README.md / README.ru.md  Project documentation
```

## Development

Requirements for offline checks: Bash and jq.

```sh
bash -n optimize.sh lib/*.sh tests/run.sh
bash tests/run.sh
```

When available, also run:

```sh
shellcheck --severity=error optimize.sh lib/*.sh tests/run.sh
```

See [CONTRIBUTING.md](CONTRIBUTING.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/REGISTRY.md](docs/REGISTRY.md), [docs/ASSESSMENT.md](docs/ASSESSMENT.md) and [SUPPORT.md](SUPPORT.md).

## Roadmap

See [docs/ENGINE_DESIGN.md](docs/ENGINE_DESIGN.md) for the target shared-engine architecture and [engine/README.md](engine/README.md) for the current implementation boundary. These documents distinguish implemented features from planned work.

Planned, not yet implemented:

- A shared operation registry consumed by Android and CLI clients.
- Capability-aware root tuning with explicit Power HAL, thermal and kernel safety checks.
- A review screen showing exact changes, risk, prerequisites, persistence and rollback before applying a plan.
- Transaction history with per-operation verification, undo and post-reboot drift checks.
- Repeatable before/after measurements under controlled test conditions.

## Support development

See [FUNDING.md](FUNDING.md) for cryptocurrency contribution addresses and transfer information.

## Credits

AndroVanta is independently implemented. Its direction is informed by the projects documented in [docs/INSPIRATION.md](docs/INSPIRATION.md), including [Universal Android Tune-Up](https://github.com/t8ja/universal-android-tuneup), [Prune](https://github.com/cyb3rl00m/prune-debloater) and [D-bloater](https://github.com/zennnez/D-bloater). We study their capability probing, reviewable plans, reversible execution and package-management UX; no D-bloater code or assets are copied. The current inspiration and license notes are recorded separately.

The Android app bundles 5,349 compact package-description entries derived from the official UAD-ng [`resources/assets/uad_lists.json`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/blob/3ad76093ac019a39a71a0bb36c34fcd348031762/resources/assets/uad_lists.json) at pinned commit [`3ad7609`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commit/3ad76093ac019a39a71a0bb36c34fcd348031762) (2026-12-23). The offline data retains descriptions, catalogue groups, upstream removal classes, dependencies and reverse dependencies. It is not a runtime network dependency and the UAD-ng application is not bundled.

**Important distinction:** UAD-ng's upstream removal labels (`Recommended`, `Advanced`, `Expert`, `Unsafe`) are not the same as AndroVanta's local actions (`safe_to_remove`, `disable_only`, `critical`). The local actions and critical-package guard are AndroVanta policy; a label from UAD-ng is not an instruction to remove a package on this device. The UAD-ng source data retains its upstream authorship and GPL-3.0 licensing. The AndroVanta-specific copyright and the full source / translation provenance are separated in [COPYRIGHT.md](COPYRIGHT.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## License

Copyright (C) 2026 D1spell-tech applies to AndroVanta's original code, which is licensed under GNU GPL version 3 only (`GPL-3.0-only`). The root [LICENSE](LICENSE) is the standard, unmodified GPLv3 text; the Free Software Foundation notice at its top identifies copyright in the license document itself, not ownership of AndroVanta. Reused UAD-ng data and the adapted Prune shell transport retain their upstream attribution. See [COPYRIGHT.md](COPYRIGHT.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the distinction and exact provenance.

## Disclaimer

Device behaviour differs by model, region, carrier and firmware build. Changes can disable features you rely on. Back up important data first and use only actions whose consequences you understand. Provided without warranty.
