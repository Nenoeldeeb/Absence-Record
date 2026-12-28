# Problem Definition: Eliminate avoidable JVM-only standard library coupling for KMP readiness

- **Slug**: kotlin-library-migration
- **Created**: 2026-12-26
- **Inputs used**: intake.md | research.md

## Problem Statement

Production code in Absence Record still relies directly on JVM-only `java.*` standard library types in four source files (plus two unimported JVM standard library calls), preventing otherwise portable logic from compiling in Kotlin Multiplatform common code and leaving inconsistent Java idioms in a Kotlin-first codebase. At the same time, three of those four files sit directly against Android OS interfaces that mandate JVM types or provide Arabic and 12/24-hour system localization, creating tension between strict `java.*` removal, dependency simplicity, and user-facing localization fidelity.

## Affected Users & Stakeholders

- **Users**:
  - *Maintainers / Kotlin developers on Absence Record* — blocked from reusing platform-independent business logic directly in Kotlin Multiplatform common source sets and required to navigate mixed JVM/Kotlin conventions (`intake.md`, `research.md`).
  - *End users (educators tracking attendance and schedules in English and Arabic)* — experience no defect today, but are exposed to regression risk if replacing JVM types alters 12/24-hour clock preferences, Arabic time labels/digits (`٩:٠٠ ص`), report sharing, or the 32 MB pre-decode backup import memory guard (`research.md`).
- **Stakeholders**:
  - *Project owner (`nenoeldeeb`)* — defines KMP-compatibility goals, governs external dependency additions under the project constitution, and enforces quality and file-size gates (`intake.md`, `.specify/memory/constitution.md`).

## Goals

- Make platform-independent business logic completely free of JVM-only standard library dependencies so it is ready for Kotlin Multiplatform compilation.
- Remove avoidable direct `java.*` usage in production source where multiplatform-compatible behavior can be achieved without fighting mandatory Android OS type signatures.
- Preserve existing user-facing behavior without regression across English and Arabic locales, OS 12/24-hour preferences, report image generation/sharing, and streaming size-bounded backup import/export.
- Maintain codebase simplicity and minimal dependency weight in line with Constitution Principle V.

## Non-Goals

- Replacing test frameworks or test-runner dependencies (JUnit 6, JUnit 4, AndroidX Test, Espresso, MockK — explicitly excluded in `intake.md`).
- Replacing Gradle dependencies that contain Java internals (such as Room or AndroidX libraries — excluded in `intake.md`).
- Removing `coreLibraryDesugaring` (`desugar_jdk_libs`) for API 26 (`research.md` established it remains transitively required on Android).
- Restructuring the repository into a multi-module Kotlin Multiplatform Gradle build or shipping new platform targets (iOS, Desktop, Web) in this effort.
- Replacing Android OS capabilities themselves (`android.*` / `androidx.*` system providers, graphics, or platform context services).

## Success Metrics

- **Domain KMP purity**: `0` `java.*` imports or JVM-only standard library calls in `domain/` production files (baseline: `1` `java.*` import out of `54` external import lines in `domain/`).
- **Production `java.*` footprint**: `0` avoidable direct `java.*` imports in `app/src/main` outside documented Android OS boundary signatures that mandate a `java.*` type (baseline: `4` direct `import java.*` statements across `4` files, plus `2` unimported JVM standard library calls in `app/src/main`).
- **Behavioral & localization parity**: `0` test regressions across JVM unit tests and on-device instrumented tests on both API 26 and API 35, covering localized time display, report sharing, and 32 MB import size guarding (baseline: all unit tests, 4 directly affected instrumented suites, and 7 schedule UI test suites passing).
- **Codebase simplicity & size compliance**: `0` source or test files exceeding 300 lines, and any new runtime dependency justified and approved under Constitution Governance (baseline: `0` files > 300 lines across `15,697` lines in `app/src/main`; `0` extra I/O libraries beyond current catalog).

## Cost of Inaction

Nothing breaks for end users or for current Android builds, and runtime performance and APK size remain unchanged. The sole cost of doing nothing is architectural: `domain/` remains one `java.*` import short of Kotlin Multiplatform common compatibility, and four production files retain JVM-specific standard library calls alongside an otherwise multiplatform-ready Kotlin codebase (`research.md`).

## Open Questions

- **Resolved (2026-12-26, project owner selected Option B in `concept.md`)**: Direct `java.*` usages in `data/` and `presentation/` (`StorageRepositoryImpl`, `ReportRepositoryImpl`, `TimeFormatter`) are **in scope** for replacement with KMP-compatible libraries/patterns, not just `domain/`.
- [NEEDS CLARIFICATION: Unimported JVM calls — are unimported/qualified JVM standard library usages in `app/src/main` (the inline byte-stream buffer in `StorageRepositoryImpl` and the wall-clock timestamp call in `SoundPlayer`) and JVM string-formatting calls in `app/src/test` in scope alongside top-of-file `import java.*` statements?]
- [NEEDS CLARIFICATION: Mandatory Android SDK `java.*` signatures — at `FileProvider.getUriForFile(context, authority, file)` where AndroidX offers no multiplatform path overload, is confining `java.io.File` strictly to that single OS boundary call acceptable while moving path and stream operations to KMP I/O?]
- [NEEDS CLARIFICATION: Time-display localization fidelity — when replacing `java.util.Calendar` with `kotlinx-datetime` + localized English/Arabic string resources and OS 12/24-hour preference detection, are minor locale punctuation/digit differences from `java.text.DateFormat` acceptable so long as 12/24-hour mode and English/Arabic AM/PM localization are preserved?]
