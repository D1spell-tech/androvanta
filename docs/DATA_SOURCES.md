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

UAD-ng is distributed under GPL-3.0. Its license text is preserved at
[`licenses/UAD-NG-GPL-3.0.txt`](../licenses/UAD-NG-GPL-3.0.txt).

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

The upstream license text is preserved at
[`licenses/PRUNE-GPL-3.0.txt`](../licenses/PRUNE-GPL-3.0.txt). The adapted
source files carry local attribution notices. AndroVanta's GPL-3.0-only
distribution remains under the root [LICENSE](../LICENSE).

## Network use in the Android app

The app uses Android's `INTERNET` permission only to request public
AndroVanta release metadata from the GitHub Releases API for the History
screen. Package inventory, package descriptions, icons, and permission
details are processed locally. The app does not upload package lists or
device inventory to AndroVanta or GitHub.
