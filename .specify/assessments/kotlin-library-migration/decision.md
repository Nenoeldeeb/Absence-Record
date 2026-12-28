# Decision: Replace `java.*` production usages with KMP-compatible Kotlin equivalents

- **Slug**: kotlin-library-migration
- **Decided**: 2026-12-26
- **Verdict**: go
- **Artifacts reviewed**: intake.md | research.md | problem.md | concept.md

## Scorecard

| Criterion | Rating | Justification |
|-----------|--------|---------------|
| Problem validity | adequate | Zero end-user defect exists today, but `domain/` is one `java.util.Locale` import away from KMP `commonMain` purity and four production files retain JVM-only `java.*` APIs contrary to the owner's KMP-readiness goal (`problem.md`, `research.md`). |
| Evidence strength | strong | Every `java.*` import, inline JVM call, Android SDK boundary signature (`FileProvider`, `ContentResolver`, `DateFormat`), prior spec decision (`007`), and official JetBrains KMP replacement (`kotlin-stdlib`, `kotlinx-io`, `kotlinx-datetime`) is verified (`research.md`). |
| Value vs. inaction | adequate | Doing nothing costs zero on Android today, but migrating unblocks KMP `commonMain` portability for `domain/`, standardizes I/O and time formatting on official `kotlinx-*` + `strings.xml` patterns, and reflects the owner's explicit selection of Option B (`problem.md`, `concept.md`). |
| Feasibility / appetite | strong | Work is tightly bounded to four production files (plus optional inline JVM call sites in one utility and two unit tests) and one official JetBrains library (`kotlinx-io-core`), fitting well within Option B's `medium` appetite (`concept.md`). |
| Strategic fit | strong | Matches the project's existing JetBrains multiplatform stack (`kotlinx-coroutines`, `kotlinx-datetime`, `kotlinx-serialization`), extends Principle III's `java.time` ban, reuses `DateFormatter`'s `strings.xml` localization approach, and accounts for Constitution Governance updates (`concept.md`). |
| Risk posture | adequate | Key risks — `FileProvider.getUriForFile` requiring a `java.io.File` parameter, Arabic/12–24h time formatting parity in `TimeFormatter`, and the 32 MB pre-decode import size guard — are identified and mitigated via narrow OS-edge bridging and API 26 + API 35 device test gates (`research.md`, `concept.md`). |

## Verdict & Rationale

**Verdict: `go`**. While the cost of inaction for current Android users is low (`Value vs. inaction: adequate`, `Problem validity: adequate`), the codebase evidence is `strong`, the blast radius is small and well-understood (`Feasibility / appetite: strong`), and the project owner explicitly confirmed scope and selected **Option B — Maximal `app/src/main` Replacement via KMP I/O & Resource-Localized Time** after reviewing the dependency and Android-boundary trade-offs (`Strategic fit: strong`, `Risk posture: adequate`). Known platform-edge constraints (`FileProvider.getUriForFile` and Arabic/12–24h time formatting) have clear, bounded mitigations ready for specification in `/speckit-specify`.

## If go — Handoff to `/speckit-specify`

- **Problem**: Four production files in `app/src/main` (plus two inline unimported JVM stdlib calls) rely directly on JVM-only `java.*` standard library types (`java.util.Locale`, `java.util.Calendar`, `java.io.File`, `java.io.ByteArrayOutputStream`), blocking KMP portability in `domain/` and leaving JVM I/O and calendar idioms in `data/` and `presentation/`.
- **Chosen approach**: **Option B — Maximal `app/src/main` Replacement via KMP I/O & Resource-Localized Time** (`concept.md`):
  1. Replace `java.util.Locale` (`lowercase(Locale.ROOT)`) in `LessonSlotPlanner.kt` (`domain/services/`) with Kotlin common stdlib `String.lowercase()`.
  2. Add JetBrains `kotlinx-io` (`org.jetbrains.kotlinx:kotlinx-io-core`) — with the required Constitution Governance amendment and `AGENTS.md`/`README.md` updates — to replace `java.io.ByteArrayOutputStream` and `java.io.File` stream/path operations in `StorageRepositoryImpl.kt` (preserving the 32 MB streaming pre-decode `ImportCaps.MAX_IMPORT_FILE_BYTES` guard) and `ReportRepositoryImpl.kt` (confining any irreducible Java file reference strictly to the `FileProvider.getUriForFile` AndroidX boundary call).
  3. Replace `java.util.Calendar` in `TimeFormatter.kt` (`presentation/utils/`) with `kotlinx-datetime` (`LocalTime`) paired with Android's `DateFormat.is24HourFormat(context)` preference check and localized English/Arabic `strings.xml` / `values-ar/strings.xml` time templates (aligning with `DateFormatter.kt`).
- **In scope / out of scope**:
  - *In scope*: `LessonSlotPlanner.kt`, `StorageRepositoryImpl.kt`, `ReportRepositoryImpl.kt`, `TimeFormatter.kt` (plus clarifying/including inline JVM calls in `SoundPlayer.kt` and JVM `String.format` in unit tests), `strings.xml` + `values-ar/strings.xml` time format resources, `gradle/libs.versions.toml` + `app/build.gradle.kts` (`kotlinx-io`), corresponding unit/instrumented tests, and governance docs (`constitution.md`, `AGENTS.md`, `README.md`).
  - *Out of scope*: Test frameworks/runners (JUnit 6, JUnit 4, AndroidX Test, Espresso, MockK), Gradle dependencies with Java internals (Room, AndroidX), removing `coreLibraryDesugaring` (`desugar_jdk_libs`), replacing AndroidX `FileProvider` with a custom `ContentProvider`, and converting `:app` into a multi-module KMP Gradle build.
- **Success metrics**:
  - `0` `java.*` imports or JVM-only standard library calls in `domain/`.
  - `0` avoidable direct `java.*` imports in `app/src/main` outside the single mandatory `FileProvider.getUriForFile` Android SDK parameter signature.
  - `0` test regressions across `./gradlew check` (ktlint + lint + JVM unit tests) and `connectedDebugAndroidTest` on both API 26 and API 35 (verifying 32 MB size guard, report URI sharing, and English/Arabic 12/24-hour time formatting).
  - `0` source or test files > 300 lines, and `constitution.md`, `AGENTS.md`, and `README.md` updated to reflect `kotlinx-io`.
- **Carried-forward open questions**:
  - Confirm that inline/unimported JVM calls (`java.io.ByteArrayOutputStream()` in `StorageRepositoryImpl.kt:27`, `System.currentTimeMillis()` in `SoundPlayer.kt:34`, and JVM `String.format` in `LessonSlotPlannerOrderingTest.kt:217` / `DayPlanningPerformanceTest.kt:94`) are included in the migration.
  - Confirm that confining the single irreducible `java.io.File` bridge strictly to `FileProvider.getUriForFile(context, authority, ...)` in `ReportRepositoryImpl.kt` satisfies the file-sharing boundary requirement while path/directory creation and PNG stream writing use `kotlinx-io`.
  - Confirm exact formatting expectations for resource-backed `TimeFormatter` (12/24-hour mode, leading-zero vs non-padded hours, and digit rendering in Arabic locale) so `TimeFormatterTest` assertions match the intended user-visible contract.
