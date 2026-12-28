# Bundled third-party data and implementation notices

## UAD-ng package descriptions

The Android app bundles a compact, offline representation of the official
Universal Android Debloater Next Generation (UAD-ng) package dataset:

- Repository: https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation
- Source file: `resources/assets/uad_lists.json`
- Pinned source revision: [`3ad76093ac019a39a71a0bb36c34fcd348031762`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commit/3ad76093ac019a39a71a0bb36c34fcd348031762)
- Source revision date: 2026-12-23
- Bundled entries: 5,349
- Bundled asset: `app/src/main/assets/packages_uad.json`

The compact asset retains each valid package identifier, description, UAD-ng
catalogue group, upstream removal class, and valid dependency / needed-by
references. It is parsed locally; no UAD package lookup is sent over the
network. UAD-ng data is informational and is not an instruction to disable
or uninstall any package on a particular device. AndroVanta's protected
package guard and its package action logic remain independent.

UAD-ng's source repository declares GPL-3.0. The root [`LICENSE`](../LICENSE)
contains the standard GPLv3 terms used for this distribution. The upstream
UAD-ng authors retain attribution for the original descriptions and catalogue
data; this project does not claim ownership of that source material.

The Russian translation overlay was authored by `D1spell-tech` in
[`D1spell-tech/prune-debloater`](https://github.com/D1spell-tech/prune-debloater/commit/14acd859d8828c511d209609e44bc86d54feaeed)
and later extended with 17 additional entries in AndroVanta. Copyright in
the translation text is distinct from copyright in the original UAD-ng
source descriptions.

## Prune shell transport adaptation

The Android Shizuku/root shell transport and its command-array execution
contract are adapted from the implementation in:

- Repository: https://github.com/cyb3rl00m/prune-debloater
- Reviewed upstream commit: [`a0291448c055d861df00b4088d64089bc4c65245`](https://github.com/cyb3rl00m/prune-debloater/commit/a0291448c055d861df00b4088d64089bc4c65245)
- License: GPL-3.0
- Adapted and modified for AndroVanta: 2026-12-28

The adapted parts include the Shizuku UserService transport, fallback to
Shizuku's remote-process execution when the UserService cannot be bound,
root shell execution, the access-state coordinator and the AIDL shell
service. They were renamed and integrated with AndroVanta's package and
tuning models. Prune's application UI and its package classification policy
were not copied.

The upstream project declares GPL-3.0. The full GPLv3 text is included once
at the repository root in [`LICENSE`](../LICENSE). The adapted portions are
attributed to the upstream repository; AndroVanta's changes remain part of
this project's GPL-3.0-only distribution. See
[`THIRD_PARTY_NOTICES.md`](../THIRD_PARTY_NOTICES.md) for file-level scope.

## Network use in the Android app

The Android app uses `INTERNET` to request public GitHub Releases metadata
for the History screen and the startup update check. When the user chooses to
download an available update, it also downloads the release APK and its
SHA-256 checksum asset. Before opening Android's package installer, the app
checks the checksum, package ID and embedded versionCode. Android handles
the final signing-certificate verification and requires user confirmation;
AndroVanta does not install silently.

Package inventory, package descriptions, icons, and permission details are
processed locally. The app does not upload package lists or device inventory
to AndroVanta or GitHub.
