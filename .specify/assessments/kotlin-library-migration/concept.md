# Concept: KMP-Ready Standard Library Cleanup Across Portable and Android-Boundary Layers

- **Slug**: kotlin-library-migration
- **Created**: 2026-12-26
- **Recommended option**: Option B — Maximal `app/src/main` Replacement via KMP I/O & Resource-Localized Time

## Options

### Option A — Portable-Core & Boundary-Respecting Cleanup
- **Sketch**: Make all platform-independent logic (`domain/` and pure helpers/unit tests) 100% Kotlin Multiplatform-compatible using the Kotlin common standard library and `kotlinx` libraries already in the project — eliminating `java.util.Locale` in lesson slot planning, replacing avoidable unimported JVM calls (such as in-memory chunk buffering, elapsed-time audio throttling, and JVM string formatting in unit tests) with multiplatform Kotlin primitives, and explicitly treating Android-SDK-bound classes (`StorageRepositoryImpl`, `ReportRepositoryImpl`, `TimeFormatter`) as platform-edge adapters (`androidMain` equivalents) where `java.*` types are retained only where Android's own `ContentResolver`, `FileProvider`, or `DateFormat` contracts exchange them.
- **Appetite**: small
- **Trade-offs**: Achieves 100% KMP purity in `domain/` (`0` `java.*` imports), adds zero new Gradle dependencies (no constitution library amendment or APK size growth), and carries zero regression risk to Arabic/12–24h localized time rendering or `FileProvider` report sharing. Sacrifices a literal "zero `import java.*` anywhere in `app/src/main`" count because Android-bound edge classes continue to interoperate directly with the `java.*` types used by the Android SDK.
- **Rabbit holes**: Over-engineering custom abstractions around `ContentResolver` or `FileProvider` inside a single-module Android app, or creeping into an unrequested Gradle multi-module KMP restructure.

### Option B — Maximal `app/src/main` Replacement via KMP I/O & Resource-Localized Time
- **Sketch**: Replace direct `java.*` usage across all four production files in `app/src/main`, including inside Android-coupled `data/` and `presentation/` classes. Introduce JetBrains' official multiplatform I/O library (`kotlinx-io`) to handle buffered stream reading and file-path writes in backup storage and report generation (leaving at most a single boundary conversion where Android's `FileProvider` demands a Java file reference), and replace `java.util.Calendar` in `TimeFormatter` with `kotlinx-datetime` time values formatted through Android's 12/24-hour preference flag and localized English/Arabic string resources (matching `DateFormatter`'s existing resource-based pattern).
- **Appetite**: medium
- **Trade-offs**: Removes `java.util.Locale` and `java.util.Calendar` completely from production code and replaces `java.io` stream/file manipulation with official KMP I/O primitives, unifying date and time localization around `kotlinx-datetime` + `strings.xml`. Sacrifices zero-dependency simplicity (adds a new runtime library requiring a Constitution Governance amendment and `AGENTS.md`/`README.md` updates), still cannot avoid `java.io.File` at the `FileProvider.getUriForFile` signature itself, and risks subtle localization differences in `TimeFormatter` (such as Arabic-Indic digits `٩:٠٠ ص` versus ASCII digits when no longer delegating formatting to Android's `DateFormat.getTimeFormat`).
- **Rabbit holes**: Attempting to hand-roll ICU/CLDR locale formatting parity across every device locale; trying to replace AndroidX `FileProvider` with a custom `ContentProvider` solely to erase one boundary conversion; churning instrumented test fixtures in `androidTest/` that inherently touch Android's `Context.cacheDir`.

### Option C — Defer Until an Active KMP Target Is Introduced
- **Sketch**: Make no source changes now and wait until the project actively configures the Kotlin Multiplatform Gradle plugin with a second target (such as iOS or Desktop), allowing the KMP compiler's `commonMain` versus `androidMain` source-set split to dictate exactly which usages must move or change.
- **Appetite**: small
- **Trade-offs**: Zero code churn and zero risk to existing Android functionality or test suites. Fails to address the owner's goal of preparing the codebase for KMP compatibility now, leaving `domain/` blocked from KMP reuse by a trivial `java.util.Locale` dependency and allowing additional JVM-only idioms to accumulate unchecked.
- **Rabbit holes**: Silent accumulation of new `java.*` calls inside `domain/` during future feature work, raising the eventual cost of extracting shared code.

## Recommendation

**Option B — Maximal `app/src/main` Replacement via KMP I/O & Resource-Localized Time** is selected (chosen by the project owner over the smaller Option A baseline).

It directly fulfills the owner's intent to replace `java.*` imports (`java.util.Locale`, `java.util.Calendar`, `java.io.File`) across all four production files in `app/src/main` with Kotlin Multiplatform-compatible equivalents rather than stopping at `domain/`. Specifically:
- `domain/` achieves 100% KMP-common purity via Kotlin's common standard library (`String.lowercase()`), removing `java.util.Locale`.
- `presentation/` removes `java.util.Calendar` from `TimeFormatter` in favor of `kotlinx-datetime` time representation paired with Android's 12/24-hour preference check and localized English/Arabic `strings.xml` / `values-ar/strings.xml` resources — aligning wall-clock formatting with `DateFormatter`'s established zero-`java.*` pattern.
- `data/` adopts JetBrains' official multiplatform I/O library (`kotlinx-io`) for buffered byte-stream reading (preserving the 32 MB pre-decode import size guard) and file-path operations in `StorageRepositoryImpl` and `ReportRepositoryImpl`, isolating any irreducible Java file reference strictly to the single AndroidX `FileProvider.getUriForFile` OS boundary call.
- Because `kotlinx-io` is a new library dependency, delivery must include the Constitution Governance update alongside `AGENTS.md` and `README.md` updates.

## Out of Scope (for the recommended option)

- Replacing test frameworks or test libraries (JUnit 6, JUnit 4, AndroidX Test, Espresso, MockK).
- Replacing Gradle dependencies with Java internals (Room runtime, AndroidX libraries) or removing `coreLibraryDesugaring` (`desugar_jdk_libs`).
- Replacing AndroidX `FileProvider` itself with a custom `ContentProvider` just to avoid the single `FileProvider.getUriForFile` boundary parameter.
- Converting `:app` into a multi-module Kotlin Multiplatform Gradle project or adding non-Android compilation targets (iOS, Desktop, Web).

## Assumptions to Validate

- **Constitution Governance approval for `kotlinx-io`**: Adding JetBrains' official `org.jetbrains.kotlinx:kotlinx-io-core` dependency is acceptable and will be recorded in `.specify/memory/constitution.md`, `AGENTS.md`, and `README.md`.
- **Single OS-signature bridge for `FileProvider`**: Retaining the minimal `.toFile()` / `java.io.File` bridge solely at `FileProvider.getUriForFile(context, authority, ...)` (where AndroidX offers no `Path` or `String` overload) is acceptable while all path manipulation and stream buffering migrate to `kotlinx-io`.
- **Resource-backed localized time formatting contract**: Formatting `kotlinx.datetime.LocalTime` via `DateFormat.is24HourFormat(context)` + localized `strings.xml` / `values-ar/strings.xml` templates (updating `TimeFormatterTest` if minor ICU whitespace/numeral differences arise while preserving 12/24-hour preference and Arabic `ص`/`م` localization) is acceptable.
- **Unimported JVM stdlib calls included**: Inline JVM calls (`java.io.ByteArrayOutputStream` in `StorageRepositoryImpl`, `System.currentTimeMillis()` in `SoundPlayer`, and JVM `String.format` in unit tests) will be migrated alongside the top-of-file `import java.*` statements.
