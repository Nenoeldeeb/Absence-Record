# Implementation Plan: Multiplatform-Compatible Standard Library Migration

**Branch**: `009-kotlin-library-migration` | **Date**: 2026-12-27 | **Spec**: [spec.md](./spec.md)
**Input**: Feature specification from `specs/009-kotlin-library-migration/spec.md`

## Summary

Eliminate avoidable JVM-only `java.*` standard library imports and inline calls across production source (`app/src/main`) and affected unit/instrumented tests (`app/src/test`, `app/src/androidTest`) in favor of Kotlin Multiplatform-compatible equivalents:
1. **`domain/`**: Replace `java.util.Locale` (`lowercase(Locale.ROOT)`) in `LessonSlotPlanner.kt` with Kotlin common `String.lowercase()`, making `domain/` 100% KMP-common pure.
2. **`data/`**: Add JetBrains `org.jetbrains.kotlinx:kotlinx-io-core:0.9.3` to replace `java.io.ByteArrayOutputStream` and `java.io.File` stream/path operations in `StorageRepositoryImpl.kt` (preserving the 32 MB pre-decode streaming size cap and failing explicitly on `null` output streams) and `ReportRepositoryImpl.kt` (adding a pure `ReportFileNameSanitizer` for path-traversal and 200-byte UTF-8 filename safety, cleaning up partial files on `Bitmap.compress == false`, and isolating the single platform `File` conversion strictly to `FileProvider.getUriForFile`).
3. **`presentation/`**: Replace `java.util.Calendar` in `TimeFormatter.kt` with `kotlinx.datetime.LocalTime` (normalizing any integer minute input via floor-modulo `1440`) paired with `DateFormat.is24HourFormat(context)` and localized English/Arabic `strings.xml` templates, and replace `System.currentTimeMillis()` in `SoundPlayer.kt` with `kotlin.time.TimeSource.Monotonic` (starting `null` so lazy initialization never throttles the first tap).
4. **Tests & Governance**: Migrate JVM `String.format` calls in 2 unit tests, remove `java.io.File` / `java.util.Calendar` from the 4 affected `androidTest` suites via a shared `kotlinx-io` test helper, and update `.specify/memory/constitution.md`, `AGENTS.md`, and `README.md`.

## Technical Context

**Language/Version**: Kotlin 2.4.21, JVM target 25
**Primary Dependencies**: AGP 9.5.2, KSP 2.3.6, Compose BOM 2026.11.01 (Material 3), Room 2.8.5, kotlinx-coroutines 1.11.0, kotlinx-datetime 0.8.0, kotlinx-serialization-json 1.13.0, **NEW**: `org.jetbrains.kotlinx:kotlinx-io-core:0.9.3` (`minSdk 21+`)
**Storage**: Room / SQLite version 4 (**unchanged** — no schema edit or migration); local backup/report files via `kotlinx-io` (`SystemFileSystem`, `Buffer`, `Source`/`Sink`) + Android `ContentResolver` / `FileProvider`
**Testing**: JUnit 6 (`junit-jupiter` 6.1.3) + MockK 1.14.12 + `kotlin.time.TestTimeSource` for JVM unit tests; AndroidJUnit4 (`androidx.test.ext:junit` 1.3.0) for on-device instrumented tests (unchanged per Non-Goals)
**Target Platform**: Android, `minSdk = 26`, `compileSdk = 37` (minor 2), `targetSdk = 37`
**Project Type**: Single-module (`:app`) offline Android application (Clean Architecture + MVI)
**Performance Goals**: Enforce the 32 MB (`33,554,432` B) pre-decode import cap in `8,192`-byte streaming chunks without duplicate full-file byte-array allocations (`FR-003`); maintain `< 1 s` weekly schedule slot derivation (`DayPlanningPerformanceTest`); preserve `150 ms` monotonic audio debounce latency (`FR-011`)
**Constraints**: `java.time` prohibited; no hardcoded UI strings (`values/strings.xml` + `values-ar/strings.xml` mandatory); manual DI (`AppContainer`); every source and test file **≤ 300 lines**; `coreLibraryDesugaring` (`desugar_jdk_libs` 2.1.5) retained for API 26; no CI — all gates (`ktlintFormat`, `check`, API 26 + API 35 `connectedDebugAndroidTest`) run locally

**No `NEEDS CLARIFICATION` remain.** All resolved in [research.md](./research.md) (`D1`–`D8`).

## Constitution Check

*GATE: Must pass before proceeding. Re-checked after design phase.*

| Principle | Status | Notes |
|-----------|--------|-------|
| **I. Clean Architecture & Layer Partitioning** | PASS | `domain/` drops its sole `java.util.Locale` import and imports zero `data/`, `presentation/`, `android.*`, or `java.*` packages. `StorageRepositoryImpl` and `ReportRepositoryImpl` stay in `data/repositories/`, catching all `kotlinx.io.IOException` / OS exceptions and returning `Result.failure(StudentError.*)` while rethrowing `CancellationException`. |
| **II. MVI Pattern & Stable State Management** | PASS | No ViewModel, `@Stable` `ScreenState`, `ScreenEvent`, or coroutine launching model is altered. |
| **III. Androidx & Jetpack-First Architecture** | PASS | Adopts official JetBrains `kotlinx-io-core` alongside `kotlinx-datetime` and `kotlinx-serialization`; adds 4 localized time format strings (`time_format_24h`, `time_format_12h`, `time_period_am`, `time_period_pm`) to both `values/strings.xml` and `values-ar/strings.xml`; zero `java.time` introduced. |
| **IV. Verification & Test Discipline** | PASS | Both `onSuccess` and `onFailure` paths (null `openOutputStream`, `ImportFileTooLarge`, `Bitmap.compress == false` with partial-file deletion, path-traversal/200-byte filename sanitization, negative/`1440`/`1680` time wraparound, monotonic audio throttling) are explicitly unit- and device-tested using JUnit 6 + MockK (JVM) and mockk-free `AndroidJUnit4` harnesses (device). |
| **V. Simplicity, Performance, & Code Consistency** | **NEEDS ATTENTION** | Three existing test files sit near the 300-line ceiling: `LessonSlotPlannerOrderingTest.kt` (`256` lines), `StorageRepositoryImplTest.kt` (`250` lines), and `ReportRepositoryImplTest.kt` (`249` lines). **Mandatory mitigation**: extract pure `ReportFileNameSanitizer.kt` + `ReportFileNameSanitizerTest.kt`, put new locale-invariance tests in `LessonSlotPlannerLocaleTest.kt`, and extract shared `TestFileSystemHelper.kt` in `androidTest/` so all modified files shrink or stay well under 270 lines. All file I/O remains off the Main thread via `withContext(dispatcherProvider.io)`. |
| **VI. Accessibility** | PASS | Floor-mod `1440` normalization in `TimeFormatter` specifically protects `BusyAppointmentDialog`'s TalkBack `stateDescription` from crashing on post-midnight slider positions (`1680` min); touch targets, labels, and contrast are untouched and verified via [quickstart.md](./quickstart.md) §5. |
| **Governance (New Library & Docs Sync)** | **NEEDS ATTENTION** | Adding `kotlinx-io-core` introduces a new library. Per Governance §2 and §4, `.specify/memory/constitution.md` MUST be amended to record `kotlinx-io`, and both `AGENTS.md` and `README.md` MUST be updated before feature completion (see Complexity Tracking). |

**Gate result**: PASS (zero unjustifiable violations; two `NEEDS ATTENTION` items have concrete, scheduled mitigations).

**Post-design re-check**: Phase 1 artifacts ([data-model.md](./data-model.md), [contracts/localization-and-io-contracts.md](./contracts/localization-and-io-contracts.md), [quickstart.md](./quickstart.md)) introduce zero Room schema or backup-format changes, keep `domain/` 100% pure Kotlin common, isolate `ReportFileNameSanitizer` for JVM unit testing, and keep every touched/new file well below 300 lines. All gates hold.

## Project Structure

### Documentation (this feature)

```text
specs/009-kotlin-library-migration/
├── spec.md                                      # Feature specification (FR-001..FR-014, SC-001..SC-006, Q1..Q10)
├── plan.md                                      # This file
├── research.md                                  # Phase 0 decisions D1..D8
├── data-model.md                                # Phase 1 value models, invariants & state transitions
├── contracts/
│   └── localization-and-io-contracts.md         # Time localization, repository I/O & source-audit contracts
├── quickstart.md                                # Runnable static, JVM, API 26/35 & TalkBack validation guide
├── tasks.md                                     # Created next by /speckit-tasks
└── checklists/
    └── requirements.md                          # 16/16 spec quality validation
```

### Source Code (repository root)

```text
gradle/
└── libs.versions.toml                           # MODIFIED — add kotlinxIo = "0.9.3" and jetbrains-kotlinx-io-core

app/
├── build.gradle.kts                             # MODIFIED — implementation(libs.jetbrains.kotlinx.io.core)
└── src/
    ├── main/
    │   ├── res/
    │   │   ├── values/strings.xml               # MODIFIED — add time_format_24h, time_format_12h, time_period_am/pm
    │   │   └── values-ar/strings.xml            # MODIFIED — add Arabic equivalents (ص / م)
    │   └── java/dev/nenoeldeeb/education/absencerecord/
    │       ├── domain/services/
    │       │   └── LessonSlotPlanner.kt         # MODIFIED (195→194 lines) — drop java.util.Locale, use lowercase()
    │       ├── data/
    │       │   ├── utils/
    │       │   │   └── ReportFileNameSanitizer.kt # NEW (~45 lines) — path-token & 200-byte UTF-8 filename sanitizer
    │       │   └── repositories/
    │       │       ├── StorageRepositoryImpl.kt # MODIFIED (78→~90 lines) — kotlinx-io Buffer/SystemFileSystem + null-stream error
    │       │       └── ReportRepositoryImpl.kt  # MODIFIED (49→~65 lines) — kotlinx-io Path/Sink, partial cleanup, single FileProvider bridge
    │       └── presentation/utils/
    │           ├── TimeFormatter.kt             # MODIFIED (27→~55 lines) — mod(1440) + LocalTime + is24HourFormat + string resources
    │           └── SoundPlayer.kt               # MODIFIED (78→~85 lines) — TimeSource.Monotonic + nullable TimeMark
    ├── test/java/dev/nenoeldeeb/education/absencerecord/
    │   ├── domain/services/
    │   │   ├── LessonSlotPlannerOrderingTest.kt # MODIFIED (256→256 lines) — padStart(2, '0') replaces String.format
    │   │   └── LessonSlotPlannerLocaleTest.kt   # NEW (~65 lines) — Turkish/Arabic/English case-folding determinism tests
    │   ├── data/
    │   │   ├── utils/
    │   │   │   └── ReportFileNameSanitizerTest.kt # NEW (~95 lines) — /, \, \0, .., Arabic & surrogate-pair 200-byte cap tests
    │   │   └── repositories/
    │   │       ├── DayPlanningPerformanceTest.kt # MODIFIED (132→~138 lines) — multiplatform tenths formatter replaces %.1f.format
    │   │       └── RepositoryIoFailureUnitTest.kt # NEW (~110 lines) — MockK tests for null openOutputStream & compress==false cleanup
    │   └── presentation/utils/
    │       ├── TimeFormatterUnitTest.kt         # NEW (~90 lines) — pure 12h/24h/negative/1440/1680 wraparound tests
    │       └── SoundPlayerThrottleTest.kt       # NEW (~95 lines) — TestTimeSource first-tap null mark, <150ms, >=150ms, silent mode
    └── androidTest/java/dev/nenoeldeeb/education/absencerecord/
        ├── data/repositories/
        │   ├── TestFileSystemHelper.kt          # NEW (~55 lines) — java.io.File-free kotlinx-io temp dir/file/URI helper
        │   ├── StorageRepositoryImplTest.kt     # MODIFIED (250→~235 lines) — migrate off java.io.File via TestFileSystemHelper
        │   ├── StorageRepositorySizeGuardTest.kt # MODIFIED (122→~115 lines) — migrate off java.io.File via TestFileSystemHelper
        │   └── ReportRepositoryImplTest.kt      # MODIFIED (249→~255 lines) — migrate off java.io.File + path-unsafe name test
        └── presentation/utils/
            └── TimeFormatterTest.kt             # MODIFIED (48→~110 lines) — drop Calendar, verify 12h/24h en/ar & overflow on device

.specify/memory/constitution.md                  # MODIFIED — record kotlinx-io in Core Technologies (v1.2.0 → v1.2.1/1.3.0)
AGENTS.md                                        # MODIFIED — document kotlinx-io & java.* boundary rules
README.md                                        # MODIFIED — add Kotlinx IO to Libraries section
```

**Structure Decision**: Single-module `:app` layout preserved per Non-Goals. Pure logic added by this migration (`ReportFileNameSanitizer`, normalized `LocalTime` formatting helper, injectable `TimeSource` throttle check) is structured so every edge case from brainstorming is covered by fast JVM JUnit 6 unit tests while keeping every production and test file safely below 260 lines (well under the 300-line ceiling).

## Execution Strategy

### TDD Requirements

- [x] `LessonSlotPlanner` locale-invariant tie-breaking (`LessonSlotPlannerLocaleTest`): Write failing/verifying multi-locale (`tr`, `ar`, `en`) case-folding tests first, then replace `lowercase(Locale.ROOT)` with `lowercase()`.
- [x] `ReportFileNameSanitizer` (`ReportFileNameSanitizerTest`): Strict RED-GREEN-REFACTOR for `/`, `\`, `\u0000`, `..`, blank names, Arabic 2-byte characters, and 4-byte emoji surrogate pairs straddling the 200-byte UTF-8 boundary.
- [x] `StorageRepositoryImpl` & `ReportRepositoryImpl` failure/size-guard paths (`RepositoryIoFailureUnitTest` + instrumented suites): Write tests for `null` `openOutputStream` → `StudentError.FileWrite` and `Bitmap.compress == false` → partial file deleted + `StudentError.ReportGeneration` before modifying repository implementations.
- [x] `TimeFormatter` (`TimeFormatterUnitTest` + `TimeFormatterTest`): Write tests covering `-30`, `0`, `540`, `720`, `1380`, `1410`, `1440`, and `1680` across 12h/24h and English/Arabic before replacing `java.util.Calendar`.
- [x] `SoundPlayer` monotonic debounce (`SoundPlayerThrottleTest`): Drive first-tap `null` mark, `< 150 ms` suppression, `>= 150 ms` allowance, and silent-mode non-advancement with `kotlin.time.TestTimeSource` before migrating off `System.currentTimeMillis()`.

### Parallel Execution Opportunities

- [x] **Stream A (US1 — Domain & JVM test formatting)**: `LessonSlotPlanner.kt`, `LessonSlotPlannerOrderingTest.kt`, `LessonSlotPlannerLocaleTest.kt`, and `DayPlanningPerformanceTest.kt` touch zero files in `data/` or `presentation/` and need no `kotlinx-io` dependency.
- [x] **Stream B (US2 — Multiplatform Data I/O)**: Once `kotlinx-io-core` is added in foundational setup, `ReportFileNameSanitizer.kt`, `StorageRepositoryImpl.kt`, `ReportRepositoryImpl.kt`, `RepositoryIoFailureUnitTest.kt`, `TestFileSystemHelper.kt`, and the 3 `data/repositories/*Test.kt` instrumented suites have zero overlap with `domain/` or `presentation/`.
- [x] **Stream C (US3 — Presentation Time/Audio & Governance Docs)**: `strings.xml`, `values-ar/strings.xml`, `TimeFormatter.kt`, `SoundPlayer.kt`, `TimeFormatterUnitTest.kt`, `SoundPlayerThrottleTest.kt`, and `TimeFormatterTest.kt` are completely independent of Streams A and B.

### Human Checkpoints

1. **After foundational setup**: Confirm `kotlinx-io-core:0.9.3` resolves cleanly, string resources compile in `en` and `ar`, and `.specify/memory/constitution.md` amendment is in place.
2. **After US1, US2, and US3**: Verify `./gradlew ktlintFormat && ./gradlew check` passes and all static grep + 300-line checks in [quickstart.md](./quickstart.md) §2 report clean.
3. **Device gate**: Verify full `connectedDebugAndroidTest` passes on both **API 26** and **API 35** emulators/devices (confirming non-zero test counts via `adb devices`).
4. **Before merge**: Final review of `constitution.md`, `AGENTS.md`, and `README.md` sync plus TalkBack spot-check on `BusyAppointmentDialog`.

### Review Gates

- [x] **Security & Path-Boundary Review (`ReportFileNameSanitizer` & `StorageRepositoryImpl`)**: Review 200-byte UTF-8 whole-code-point truncation, `..`/`/` sanitization, and pre-decode 32 MB `Buffer` chunk guard before running device integration tests.
- [x] **Localization & Accessibility Review (`TimeFormatter` + `strings.xml` / `values-ar/strings.xml`)**: Review 12h/24h templates, Eastern Arabic-Indic numeral rendering, and post-midnight `mod(1440)` wraparound for TalkBack slider `stateDescription`.
- [x] **Constitution & Portability Audit**: Review static `grep` results ([contracts/localization-and-io-contracts.md](./contracts/localization-and-io-contracts.md) §3) and file line counts (`<= 300`) before completion.

## Complexity Tracking

| Violation / Governance Item | Why Needed | Simpler Alternative Rejected Because |
|-----------------------------|------------|-------------------------------------|
| New runtime dependency: `org.jetbrains.kotlinx:kotlinx-io-core:0.9.3` (requires Constitution Governance update) | Required by approved Assessment **Option B** (`decision.md`) to replace `java.io.ByteArrayOutputStream` and `java.io.File` stream/filesystem operations in `data/` and `androidTest/` with official JetBrains KMP I/O primitives. | Keeping `java.io.*` in `data/` (Option A) was explicitly rejected by the project owner during `/speckit-assess-shape`; hand-rolling raw byte-array growth buffers or multiplatform file wrappers duplicates `kotlinx-io` with higher bug/memory risk. |
