# AndroVanta architecture

## Product shape

AndroVanta is intended to provide two clients over one typed operation model:

- **Android app** — native interface for device inventory, compatibility, planning, execution and restore.
- **CLI** — Bash on Termux / Linux / macOS and a Windows ADB entry point.

The long-term goal is one operation registry and one semantic safety contract. The current implementation is still transitional: Bash and Windows remain separate executors. The Android app has a Root / Shizuku (ADB-shell) transport, validated Package Manager actions, UAD-ng package details, a reversible allowlisted tuning engine and one-time maintenance commands; the operation schema is still a draft contract and is not consumed by the device executors.

## Current implementation

| Area | Implemented now | Not implemented yet |
|---|---|---|
| Android app | Device snapshot, PackageManager inventory with app icons and UAD-ng details, user/system/protected + enabled-state + UAD filters, package enable/disable and uninstall-for-user actions, dangerous-permission controls, Root / Shizuku shell transport, allowlisted reversible Android settings, confirmed one-time maintenance, GitHub release history, EN/RU/system language, preset/custom HEX palettes | Generic user-entered shell, kernel/thermal/clock tuning, persistent modules, multi-operation transaction journal, automated state journal for package mutations |
| Bash CLI | Existing diagnostic engine, Xiaomi 14T compatibility gate, package/AppOps/settings snapshot and rollback, selected optional tweaks | Shared JSON operation registry; general OEM capability profiles |
| Windows CLI | Existing ADB implementation, package/AppOps/settings snapshot and rollback, Windows diagnostics | Full parity with Bash optional features and shared operation engine |
| Engine contract | Typed JSON schema, design document and safety requirements | Runtime validator, planners, executors, journal and shared client adapters |
| Android release | Gradle Android application module, lint/tests, universal APK verification and automatic main-branch release workflow | First signed public APK; requires permanent signing keystore secrets and a successful main-branch run |

## Runtime target

Device identity + capability probe
    -> OEM / kernel integration registry
    -> operation catalogue + device applicability
    -> reviewable change plan
    -> explicit user approval
    -> transaction executor (Root / Shizuku / ADB)
    -> read-back verification
    -> journal + rollback actions
    -> post-reboot drift check

Android UI and CLI clients should call the same planner and semantic operation model. The transport is an implementation detail; a UI action and a CLI command must not create different safety rules for the same operation.

## Operation lifecycle

Every state-changing operation must define:

1. Stable operation ID, explanation and affected subsystem.
2. Required access tier and detected device capabilities.
3. Read-only precondition probe.
4. Captured original value, persisted before any write.
5. Risk level, warnings, dependencies and user confirmation policy.
6. Apply handler selected from a closed executor allowlist.
7. Read-back verification with an explicit expected result.
8. Rollback handler derived from the recorded original value.
9. Persistence type (runtime, Android settings, boot module or non-persistent).
10. A post-reboot verification rule for persistent changes.

An operation is not successful because the shell command returned exit code 0. It is successful only when the observed state matches the expected state. A failed prerequisite blocks dependent operations. An unavailable or unreadable capability is never interpreted as a zero value or as permission to guess a path.

See engine/README.md and engine/operation.schema.json.

## Device and OEM capability model

The engine should record evidence, not infer write permission from a device name alone:

- manufacturer, model, codename, Android release, build fingerprint, kernel release and verified boot markers;
- SoC identity, CPU topology and every CPU frequency policy;
- available governors, governor attributes, EAS and scheduler interfaces;
- vendor CPU hotplug controllers such as MediaTek HPS or Qualcomm core_ctl;
- RAM totals, available memory, PSI and MGLRU support;
- ZRAM algorithm, size, backing device, compression information and swap usage;
- block devices, storage type, queue scheduler and queue attributes;
- thermal zones and Android Thermal HAL sensors;
- Power HAL / libperfmgr ownership where the active configuration can be inspected;
- transport privilege and read/write/verify capability for each operation.

OEM integrations supply detection metadata, compatibility notes and known quirks. A device profile may narrow applicability but must never override a hard safety boundary.

## Root tuning policy

Initial root-tuning domains for investigation:

| Domain | Candidate controls | Required guard |
|---|---|---|
| Memory | ZRAM algorithm, swappiness, page-cluster, PSI/MGLRU | Detect swap use, backing device, RAM headroom and kernel support first |
| Storage I/O | Read-ahead, queue scheduler and queue flags | Skip virtual, boot, encrypted device-mapper and vendor-managed devices |
| CPU scheduling | Existing governor parameters, EAS and uclamp capabilities | Do not force a different governor by default; avoid Power HAL conflicts |
| Background work | AppOps, exemptions and job policy | Preserve notifications, accessibility, input methods and user-selected apps |
| Display | Animation scales and refresh-rate policy | Preserve explicit user preferences and verify on target build |
| Network | Mobile-data always-on and background scanning | Opt-in only; document connectivity and battery trade-offs |

These are research areas, not universally approved settings. Per-device evidence and repeatable benchmarks are required before an operation can become a default profile action.

## Non-negotiable safety boundaries

The shared engine must:

- refuse writes to thermal trip points, cooling-device limits, voltage tables and overclock controls;
- refuse writes to paths identified as owned by the active Power HAL;
- never write directly to /system, /vendor, /product or /odm;
- avoid boot-critical scheduler, storage or memory nodes without a device-specific tested profile;
- check available memory before any operation that changes live swap or ZRAM state;
- journal the original value before the first write and never overwrite it later in the same transaction;
- verify each write by reading the same target back;
- abort dependent operations if a prerequisite fails;
- offer rollback and explain when rollback requires a reboot;
- keep a read-only mode available for unknown devices or unverified capabilities;
- use only fixed executor implementations; profile data and AI-generated suggestions are data, never shell programs.

A root grant is authority, not proof that a particular tweak is supported or safe.

## Android application modules (target)

| Module | Responsibility |
|---|---|
| Device probe | Device identity, capabilities, sensors, access tiers and OEM facts |
| Package intelligence | Package source, purpose, dependencies, risk and protected components |
| Planner | Typed change objects, previews, dependency order and confirmations |
| Executor | Root / Shizuku / ADB transport, before-state capture and read-back verification |
| Journal | Per-operation history, undo data, boot identity and restore status |
| Profiles | Balanced, Battery and Performance policies expressed as constraints |
| Measurement | Controlled before/after snapshots and drift reports |
| UI | Overview, Packages, Tuning, Review, Execution, History and Restore |

The current app exposes package inspection to all users and privileged package actions through Root or Shizuku. Shizuku is explicitly reported as UID 2000 (ADB-shell level) or UID 0 (root-started mode); root shell is detected separately. The package screen includes app icons, declared permissions, UAD-ng descriptions and multiple filters. Tuning is restricted to fixed Android settings with snapshots and read-back verification; trim-caches, storage idle maintenance and background dexopt are separate non-reversible jobs. Release history is fetched from the public GitHub Releases API and sorted by publication time, then parsed version/build. The app does not expose generic shell input or kernel / Power HAL controls.

## CLI compatibility

The existing command paths remain available:

- optimize.sh — existing Bash CLI.
- windows/optimize.cmd — existing Windows ADB CLI.
- androvanta and windows/androvanta.cmd — branded entry-point aliases.

The current CLI package catalogue and apply guard are still Xiaomi 14T / HyperOS 3 / Android 16 specific. The new name does not make that package profile universal. The Windows and Bash executors are separate implementations today and require explicit parity testing.

## Measurement protocol

A benchmark comparison is valid only when before and after runs use the same test protocol. Capture screen state, power-save state, Doze state, battery level, temperature, uptime, charging state and foreground activity. Never compare a clean overnight idle interval with an actively used session.

Reports must distinguish measured values, unavailable values and heuristic estimates. A health score is not a benchmark and must never be presented as proof of longer battery life.
