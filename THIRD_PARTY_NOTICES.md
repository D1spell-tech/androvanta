# Third-party notices and data provenance

The root LICENSE is the single, complete copy of the GNU GPL version 3 text
used for AndroVanta's GPL-3.0-only distribution. The Free Software Foundation
copyright line at the beginning of that standard license document applies
to the license text itself; it does not identify the copyright holder of
AndroVanta's original code.

## UAD-ng package descriptions

- Upstream project: https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation
- Source asset: resources/assets/uad_lists.json
- Pinned upstream revision:
  3ad76093ac019a39a71a0bb36c34fcd348031762
  https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commit/3ad76093ac019a39a71a0bb36c34fcd348031762
- AndroVanta asset: app/src/main/assets/packages_uad.json
- Upstream license: GPL-3.0, as declared by the upstream repository.

The bundled data is a compact representation of UAD-ng package descriptions,
catalogue groups, removal classes and dependency references. UAD-ng and its
contributors retain attribution for the original source material. AndroVanta
does not claim ownership of those upstream descriptions or classifications.

### Russian translation overlay

The Russian description overlay was authored by D1spell-tech in the
D1spell-tech/prune-debloater repository, commit
14acd859d8828c511d209609e44bc86d54feaeed:
https://github.com/D1spell-tech/prune-debloater/commit/14acd859d8828c511d209609e44bc86d54feaeed

AndroVanta adds the 17 entries that were missing from that overlay, bringing
the Russian asset to 5,349 package identifiers. Copyright in the translation
text is distinct from copyright in the underlying UAD-ng descriptions.

## Prune shell transport adaptation

- Upstream project: https://github.com/cyb3rl00m/prune-debloater
- Reviewed upstream revision:
  a0291448c055d861df00b4088d64089bc4c65245
  https://github.com/cyb3rl00m/prune-debloater/commit/a0291448c055d861df00b4088d64089bc4c65245
- Upstream license: GPL-3.0.

The following AndroVanta files contain adaptations of the upstream privileged
shell transport and access coordination:

- app/src/main/java/com/d1spell/androvanta/core/access/ShizukuShell.kt
- app/src/main/java/com/d1spell/androvanta/core/access/RootShell.kt
- app/src/main/java/com/d1spell/androvanta/core/access/AccessManager.kt
- app/src/main/java/com/d1spell/androvanta/core/access/ShellService.kt
- app/src/main/aidl/com/d1spell/androvanta/IShellService.aidl

These files have been renamed, adapted and integrated with AndroVanta's
models and operation flow. Prune's application UI and package catalogue are
not included. Upstream attribution remains; AndroVanta's changes are
copyrighted as described in COPYRIGHT.md.

## Other dependencies

Libraries resolved by Gradle retain their own copyright and license terms.
This notice does not relicense third-party dependencies. Their source
repositories and license metadata remain authoritative.
