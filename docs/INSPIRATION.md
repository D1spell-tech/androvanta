# Inspiration and prior art

AndroVanta is an independently developed project, with explicitly attributed adaptations and bundled data documented below. The repositories informed feature research; where code or data is reused, the source, revision and license are recorded rather than described as inspiration alone.

## Projects studied

### Universal Android Tune-Up

Repository: [t8ja/universal-android-tuneup](https://github.com/t8ja/universal-android-tuneup)

Ideas studied:

- hardware and kernel capability probing before selecting tweaks;
- before/after benchmark snapshots;
- avoiding conflicts with Power HAL-owned sysfs nodes;
- per-boot journaling and explicit restore;
- deterministic execution instead of unconstrained shell commands.

The upstream repository declares GPL-3.0. AndroVanta's optional AI advisor studies the device-aware recommendation concept, but deliberately does not adopt arbitrary command execution or an autonomous optimizer. Gemini can only select from six locally defined setting actions after explicit data-transfer consent; the user reviews and adds each suggestion to the existing plan. Any future direct code reuse must retain the required notices and be reviewed for license compatibility with AndroVanta's GPL-3.0-only licensing.

### Prune

Repository: [cyb3rl00m/prune-debloater](https://github.com/cyb3rl00m/prune-debloater)

Ideas studied:

- a reviewable plan before execution;
- per-change risk and warning details;
- OEM and firmware-specific compatibility guidance;
- a transaction history with read-back verification and undo;
- a searchable package inventory with filters;
- thematic category cards that open dedicated settings screens;
- named debloat presets with a selection review before applying changes.

The Android shell transport now includes an adaptation of Prune's Shizuku UserService + remote-process fallback, root shell, AIDL shell service and access-state coordination. These adaptations remain attributed to the upstream project and are distributed under compatible GPL-3.0 terms. See [DATA_SOURCES.md](DATA_SOURCES.md) and [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

### D-bloater

Repository: [zennnez/D-bloater](https://github.com/zennnez/D-bloater)

Ideas studied:

- a compact package list and detail-oriented interface;
- risk labels and dependency visibility;
- separate disable, user-uninstall and systemless-removal concepts;
- backup and restore affordances.

The repository tree reviewed for this research did not contain a LICENSE file. Therefore AndroVanta does not copy its source code, JavaScript, CSS, screenshots or other assets. Only high-level functional ideas are used as product research; request permission and review licensing before any direct reuse.

## UAD-ng dataset

The Android app bundles a compact offline copy of the official UAD-ng package list from revision [`3ad7609`](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commit/3ad76093ac019a39a71a0bb36c34fcd348031762), retrieved from `resources/assets/uad_lists.json`. See [DATA_SOURCES.md](DATA_SOURCES.md) and [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md).

## Attribution policy

Reused code and datasets must be identified in source and documentation, with upstream authorship retained. The repository has one canonical copy of the GPLv3 text at its root; identical duplicate copies are not presented as separate project licenses. D-bloater remains a source of high-level UI ideas only; no source code or assets from it are copied.
