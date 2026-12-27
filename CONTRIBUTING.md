# Contributing to AndroVanta

Thank you for considering a contribution.

## Before changing code

- Read README.md and README.ru.md.
- Read docs/ARCHITECTURE.md, docs/REGISTRY.md and docs/ENGINE_DESIGN.md.
- The Android app is under app/; engine/operation.schema.json is the target typed contract shared by future app and CLI executors. Do not claim it is already the runtime source until both clients consume it.
- Keep the Android foundation read-only until mutation operations have a before-state journal, read-back verification and tested rollback.
- Keep the Bash and Windows ADB entry points behaviourally aligned when changing shared functionality. If a feature is Bash-only, document that explicitly.
- Do not describe a package or setting as safe based only on its name or an online debloat list.

## Package catalogue changes

registry/packages.tsv is the runtime source used by both entry points. Each non-comment line has three pipe-separated fields:

```text
package.name|action|short description
```

Allowed actions:

- safe_to_remove — attempt pm uninstall -k --user 0, with the fallbacks implemented by the project.
- disable_only — keep the package installed but disable it for Android user 0.
- critical — never target the package. The hard-coded guard in lib/actions.sh is an additional protection, not a replacement for this catalogue value.

Before adding or changing a package, document the device / ROM tested, what feature it belongs to, the exact observed result, and how to restore it. Update registry/xiaomi14t_hyperos3.json when the profile metadata or package descriptions change. Keep aliases explicit and do not silently broaden their meaning.

## Code and safety

- Preserve read-only behaviour of diagnose.
- Ensure every device mutation has its previous state recorded before the mutation.
- Do not overwrite an existing original value in a snapshot if the same setting or AppOps operation is modified more than once.
- Keep rollback based on recorded original values; do not infer an original value from the fact that a change was made.
- Never put device-specific logs, generated diagnostics, snapshots, credentials or private keys in Git.
- Prefer small, reviewable changes and explain any limitation that cannot be tested offline.

## Local checks

Run:

```sh
bash -n optimize.sh lib/*.sh tests/run.sh
bash tests/run.sh
```

When available, also run:

```sh
shellcheck --severity=error optimize.sh lib/*.sh tests/run.sh
```

GitHub Actions runs the offline Bash regression suite, Windows CLI smoke tests and Android lint / JVM tests / APK build. These checks do not replace testing on physical devices or root managers.

## Pull requests

Include the purpose of the change, affected operating systems / transports, the tests performed, and any device / ROM details needed to understand compatibility. If a change can disable a system feature, call that out prominently.
