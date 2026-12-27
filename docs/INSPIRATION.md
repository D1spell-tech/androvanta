# Inspiration and prior art

AndroVanta is an independent project. The repositories below informed the feature research and product direction. Their code, data and design assets are not copied into AndroVanta by this document.

## Projects studied

### Universal Android Tune-Up

Repository: [t8ja/universal-android-tuneup](https://github.com/t8ja/universal-android-tuneup)

Ideas studied:

- hardware and kernel capability probing before selecting tweaks;
- before/after benchmark snapshots;
- avoiding conflicts with Power HAL-owned sysfs nodes;
- per-boot journaling and explicit restore;
- deterministic execution instead of unconstrained shell commands.

The upstream repository declares GPL-3.0. Any future direct code reuse must retain the required notices and be reviewed for license compatibility with AndroVanta's GPL-3.0-only licensing.

### Prune

Repository: [cyb3rl00m/prune-debloater](https://github.com/cyb3rl00m/prune-debloater)

Ideas studied:

- a reviewable plan before execution;
- per-change risk and warning details;
- OEM and firmware-specific compatibility guidance;
- a transaction history with read-back verification and undo;
- a searchable package inventory with filters.

The upstream repository declares GPL-3.0. Any future direct code reuse must retain the required notices and be reviewed for license compatibility with AndroVanta's GPL-3.0-only licensing.

### D-bloater

Repository: [zennnez/D-bloater](https://github.com/zennnez/D-bloater)

Ideas studied:

- a compact package list and detail-oriented interface;
- risk labels and dependency visibility;
- separate disable, user-uninstall and systemless-removal concepts;
- backup and restore affordances.

The repository tree reviewed for this research did not contain a LICENSE file. Therefore AndroVanta does not copy its source code, JavaScript, CSS, screenshots or other assets. Only high-level functional ideas are used as product research; request permission and review licensing before any direct reuse.

## Attribution policy

Future reused code or datasets must be credited in the relevant source file and in this document, with the original license and copyright notices preserved. Similar functionality or visual inspiration alone is not represented as a code contribution from the upstream projects.
