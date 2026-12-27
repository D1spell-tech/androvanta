# Centralized engine design

## Operating model

The Android app and CLI are two clients of the same operation catalogue and execution contract. They should not maintain independent lists of tweak commands.

Each operation is a typed record with:

- a stable ID and human-readable explanation;
- target scope and risk level;
- explicit access requirements;
- a read-only precondition probe;
- an apply operation selected from a closed executor set;
- a read-back verification rule;
- rollback derived from the original value;
- persistence type and post-boot verification policy.

The initial contract is in [`engine/operation.schema.json`](../engine/operation.schema.json). It is a design baseline, not a production executor yet.

## Capability-first device adaptation

A device profile must be built from observed capabilities, not only a marketing name or chipset family. The probe should record:

- manufacturer, model, codename, Android release, build fingerprint, kernel release and verified-boot markers;
- SoC identity and CPU topology;
- every CPU policy's available frequencies, current governor and supported governor attributes;
- EAS / scheduler facilities and vendor CPU hotplug controllers;
- RAM totals, available memory, PSI and MGLRU availability;
- ZRAM algorithm, size, backing device, compression statistics and swap usage;
- block devices, storage type, scheduler and queue attributes;
- thermal zones and Android Thermal HAL readings;
- Power HAL / libperfmgr-owned nodes where configuration can be inspected;
- transport privilege and write access for each individual operation.

A missing node means unavailable, not zero and not permission to guess a replacement path.

## Root tuning policy

Initial root-tuning domains to investigate:

| Domain | Candidate controls | Guard condition |
|---|---|---|
| Memory | ZRAM algorithm, swappiness, page-cluster, PSI/MGLRU | Detect current swap use, backing device and kernel support first |
| Storage I/O | Read-ahead, queue scheduler and queue flags | Skip virtual, boot, encrypted device-mapper and vendor-managed devices |
| CPU scheduling | Existing governor parameters, EAS and uclamp capabilities | Never force a different governor by default; do not fight Power HAL |
| Background work | AppOps, exemptions and job policy | Preserve notifications, accessibility, input methods and user-selected apps |
| Display | Animation scales and refresh-rate policy | Preserve the user's explicit display preference |
| Network | Mobile data always-on and background scanning | Opt-in only; document connectivity and battery trade-offs |

These are investigation areas, not a list of changes approved for automatic application.

## Non-negotiable safety boundaries

The first production root engine must:

- refuse writes to thermal trip points, cooling-device limits, voltage tables and overclock controls;
- refuse writes to paths identified as owned by the active Power HAL;
- never write directly to `/system`, `/vendor`, `/product` or `/odm`;
- avoid changing boot-critical scheduler, storage or memory nodes without a tested device-specific profile;
- check available memory before any operation that changes live swap or ZRAM state;
- journal the original value before the first write and never overwrite it later in the same transaction;
- verify every write by reading the same target back;
- abort dependent operations if a prerequisite fails;
- offer rollback and explain when rollback requires reboot;
- keep a read-only mode available when a device or capability is not recognised.

A root grant is authority, not proof that a particular tweak is supported or safe.

## User interface flow

1. **Overview:** device identity, access tier, scan freshness and high-level health evidence.
2. **Packages:** searchable inventory, source/category, dependency notes, protected state and conservative risk labels.
3. **Tuning:** capabilities, detected bottlenecks and selectable profiles.
4. **Review:** exact targets, before/after values, risk, prerequisites, persistence, rollback and warnings.
5. **Execution:** per-operation progress and verified / skipped / failed state.
6. **History:** transactions, original values, post-reboot drift and one-operation or whole-batch restore.

The Android app foundation currently implements only overview, read-only package inventory and a fixed root-access probe. The remaining screens are clearly marked as planned.

## Measurement protocol

A benchmark comparison is meaningful only when the before and after runs use the same test protocol. Capture screen state, power-save state, idle mode, battery level, temperature, uptime, charging state and foreground activity. Never compare a clean overnight idle interval with an actively used session.

Every report must distinguish measured values, unavailable values and heuristic estimates. A percentage score is not a benchmark and must not be presented as proof of battery-life improvement.
