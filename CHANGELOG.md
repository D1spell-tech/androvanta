# Changelog

Notable project changes are recorded here.

## Unreleased

- Reduced the adaptive launcher artwork to fit inside the Android icon safe area.
- Replaced text abbreviations in bottom navigation with Material icons.
- Added marketing device-name detection with separate model, codename, Android version and SDK fields.
- Implemented root-gated Balanced / Battery / Performance profiles, individual animation and Battery Saver controls, per-setting restore points and read-back verification.
- Added adaptive vector launcher branding with the AndroVanta A-mark and an upward accent.
- Added English and Russian in-app localization, including a system-language option with a persisted app-specific override.
- Added persistent System / Light / Dark / AMOLED themes and AndroVanta / Colorful / Material You palettes; Material You dynamic colors are enabled on Android 12+.

- Started the AndroVanta rebrand while preserving the existing Bash and Windows CLI entry points.
- Added an Android app foundation with read-only package inventory, conservative protected-package labels and a fixed root-access probe; no package or kernel mutations are enabled in the app yet.
- Added an Android CI workflow for lint, JVM tests and APK build, plus automatic signed stable releases from successful main-branch builds.
- Added the typed operation contract draft and centralized-engine design for capability probing, planning, verification, transaction journaling and rollback.
- Added inspiration / attribution documentation for Universal Android Tune-Up, Prune and D-bloater; no D-bloater code or assets were copied.
- Added opt-in `--disable-mobile-data-always-on` for Bash and Windows ADB; the original setting is captured and verified for restore.
- Added bilingual project documentation and separate architecture, registry, contribution, support and security guidance.
- Added offline regression tests and GitHub Actions checks for Bash and the Windows command-line entry point.
- Fixed snapshot handling so the first recorded AppOps / settings value is retained and restore does not overwrite it with default.
- Made snapshot directory names collision-resistant.
- Made ADB serial selection apply to the connection-state check.
- Added a compatibility gate for apply operations limited to the Xiaomi 14T (degas) / HyperOS 3 / Android 16 profile.
- Made Private DNS opt-in instead of changing it automatically.
- Fixed Windows ADB discovery when adb.exe is present in the repository's platform-tools directory.
- Expanded read-only diagnostics for battery, CPU/processes, RAM pressure, thermal sensors and storage health.
- Added a coverage-aware current-state heuristic report; it never treats unreadable metrics as failures and does not claim a before/after performance gain.
- Restricted the HyperOS label and default apply profile to Xiaomi builds with production / release-key / Verified Boot markers.
- Reworked the Windows compatibility gate to avoid CMD block parsing errors and to recognise the Xiaomi 14T market name when the product model is a numeric code.
- Added named thermal-sensor readings where the kernel or Android thermal service exposes them, plus top CPU-consumer snapshots and readable storage-health descriptors.
- Shortened the Windows console output to a colour-coded summary; detailed process data and history remain in diagnostic files.
- Added a thermalservice fallback for live sensor readings when kernel thermal sysfs is not readable, and corrected the zero-match package-catalogue count.
- Documented and pinned the UAD-ng package-list reference and preserved the upstream GPL-3.0 license text separately.
- Separated Android SKIN/BATTERY temperatures from CPU/GPU/SoC readings using Thermal HAL sensor types; CPU temperature is no longer labelled as device surface temperature.
- Removed Linux load average and OEM package-catalogue matches from the Windows health score; both remain contextual diagnostics instead of inferred health penalties.
- Changed app-freezer handling to read-only capability checks and made cache trimming opt-in via --trim-caches.
- Added docs/ASSESSMENT.md describing the heuristic score, coverage and local history limitations.
- Fixed Windows Thermal HAL parsing to separate current temperatures, cached temperatures, cooling-device throttle states and static hot thresholds; cached values no longer enter current readings or history.
- Made BatteryService the primary Windows battery-temperature score source and added a Thermal HAL cross-check with a mismatch warning and an explicitly labelled fallback.
