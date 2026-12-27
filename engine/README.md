# Shared engine

AndroVanta is moving toward one declarative operation model shared by the Android UI and command-line clients.

The current implementation is **not yet a unified runtime**:

- `optimize.sh` and `lib/` remain the existing Bash CLI engine.
- `windows/optimize.cmd` remains a separate Windows ADB implementation.
- `app/` is the Android UI foundation. It currently performs local package inventory and a read-only root-access probe.
- `operation.schema.json` defines the planned, typed operation contract. It is not yet consumed by the executors.

## Required operation lifecycle

Every future mutation must follow this lifecycle:

1. Detect device identity, transport privileges and the exact capabilities required by the operation.
2. Read the current value and store it in a transaction journal.
3. Build a reviewable plan with risk, impact, persistence and rollback details.
4. Require explicit confirmation for the selected plan.
5. Apply one operation at a time and read the resulting value back.
6. Mark the operation successful only when verification matches the expected state.
7. Provide a reverse operation derived from the recorded original state.
8. For boot-persistent changes, verify the state again after reboot and allow safe-mode recovery.

Commands are selected from a closed operation catalogue. User input, AI output and profile files must never be interpolated into arbitrary shell commands.

## Planned modules

| Module | Responsibility |
|---|---|
| Device probe | SoC, CPU policies, RAM, ZRAM, PSI, storage, kernel, ROM, thermal sensors and Power HAL ownership |
| Capability registry | What is readable, writable and verifiable on this exact device |
| Package intelligence | Package metadata, OEM rules, dependencies, risk and protected components |
| Planner | Typed change objects, previews, dependency ordering and risk confirmations |
| Executor | Root / Shizuku / ADB transport, before-state capture and read-back verification |
| Journal | Per-operation history, undo data, boot identity and restore status |
| Profiles | Balanced, Battery and Performance policies expressed as constraints, not blind values |
| Measurement | Repeatable before/after snapshots with unchanged test conditions |

The schema and this document describe the target architecture. They do not imply that kernel tuning, persistent root tweaks or the Android restore centre are already implemented.
