---
description: "Task list for 009-kotlin-library-migration"
---

# Tasks: Multiplatform-Compatible Standard Library Migration

**Input**: Design documents from `specs/009-kotlin-library-migration/`
**Prerequisites**: [plan.md](./plan.md) (required), [spec.md](./spec.md) (required), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/localization-and-io-contracts.md](./contracts/localization-and-io-contracts.md), [quickstart.md](./quickstart.md)

## Task Format

```text
[ID] [markers] [Story] Description with exact file path
```

**Markers**:
- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[TDD]**: Must follow RED-GREEN-REFACTOR (write test → fail → implement → pass → refactor)
- **[REVIEW]**: Pause for human code review before proceeding
- **[SUBAGENT]**: Candidate for parallel subagent execution
- **[US1] / [US2] / [US3]**: Maps task to User Story 1, 2, or 3 in `spec.md`

## Path Conventions

- **Main source**: `app/src/main/java/dev/nenoeldeeb/education/absencerecord/`
- **Resources**: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-ar/strings.xml`
- **JVM unit tests**: `app/src/test/java/dev/nenoeldeeb/education/absencerecord/`
- **On-device tests**: `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/`
- **Build & governance**: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `.specify/memory/constitution.md`, `AGENTS.md`, `README.md`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Confirm build configuration and capture the pre-migration portability baseline.

- [x] T001 Verify `signing.properties` exists (copying from `signing.properties.example` if absent) and run baseline `./gradlew check` from repo root per `specs/009-kotlin-library-migration/quickstart.md`
- [x] T002 [P] [SUBAGENT] Record baseline `java.*` imports, inline JVM calls (`ByteArrayOutputStream`, `System.currentTimeMillis`, `.format(`), and `.kt` line counts across `app/src/` per `specs/009-kotlin-library-migration/contracts/localization-and-io-contracts.md`

**Execution notes**: No source edits yet. Confirm baseline unit tests and lint pass before touching dependencies.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Approve and wire `kotlinx-io-core` and stage bilingual time-format string resources before user-story work begins.

**CRITICAL**: User Story 2 and User Story 3 depend on this phase completing first.

- [x] T003 Amend `.specify/memory/constitution.md` (`Principle III` and `Core Technologies & Constraints`, plus Sync Impact Report version bump) to approve JetBrains `kotlinx-io` (`org.jetbrains.kotlinx:kotlinx-io-core`) per Governance §2 (FR-014)
- [x] T004 Add `kotlinxIo = "0.9.3"` and `jetbrains-kotlinx-io-core` to `gradle/libs.versions.toml` and wire `implementation(libs.jetbrains.kotlinx.io.core)` in `app/build.gradle.kts` while retaining `coreLibraryDesugaring` (`research.md` D2, D8)
- [x] T005 [P] [SUBAGENT] Add `time_format_24h` (`%1$02d:%2$02d`), `time_format_12h` (`%1$d:%2$02d %3$s`), `time_period_am` (`AM`), and `time_period_pm` (`PM`) to `app/src/main/res/values/strings.xml` per `contracts/localization-and-io-contracts.md` §1 (FR-010)
- [x] T006 [P] [SUBAGENT] Add matching Arabic translations `time_format_24h` (`%1$02d:%2$02d`), `time_format_12h` (`%1$d:%2$02d %3$s`), `time_period_am` (`ص`), and `time_period_pm` (`م`) to `app/src/main/res/values-ar/strings.xml` per `contracts/localization-and-io-contracts.md` §1 (FR-010)
- [x] T007 [REVIEW] Run `./gradlew assembleDebugUnitTest` against `app/build.gradle.kts` to verify `kotlinx-io-core:0.9.3` resolves and bilingual resources compile cleanly

**Execution notes**: Pause at T007 to confirm dependency resolution and constitution alignment before dispatching parallel story streams.

**Checkpoint**: Foundation ready. User Stories 1, 2, and 3 can now proceed in parallel or sequentially.

---

## Phase 3: User Story 1 - Portable Core Business Rules & Deterministic Student Ordering (Priority: P1) MVP

**Goal**: Make `domain/` 100% free of JVM-only `java.*` standard library dependencies while preserving locale-invariant case-insensitive student name tie-breaking and removing JVM `String.format` calls from JVM unit tests.
**Independent Test**: Run `LessonSlotPlanner*` and `DayPlanningPerformanceTest` unit tests and verify zero `java.*`/`javax.*` references in `app/src/main/.../domain/` and zero `.format(` calls in `app/src/test/`.

### Tests for User Story 1

> Write T008 FIRST and verify it compiles and exercises multi-locale tie-breaking before editing `LessonSlotPlanner.kt`.

- [x] T008 [P] [TDD] [SUBAGENT] [US1] Create multi-locale case-folding tie-break tests (`I`/`i` under Turkish, Arabic, and English locales) in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/domain/services/LessonSlotPlannerLocaleTest.kt` (FR-001, FR-002)

### Implementation for User Story 1

- [x] T009 [TDD] [US1] Remove `import java.util.Locale` and replace `.lowercase(Locale.ROOT)` with Kotlin common `String.lowercase()` in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/domain/services/LessonSlotPlanner.kt` per `data-model.md` §1 (`StudentInput.name`, `normalizedSortName`, and `Tie-break comparator`) (FR-001, FR-002, SC-001)
- [x] T010 [P] [SUBAGENT] [US1] Replace `"P%02d".format(it)` with multiplatform `"P${it.toString().padStart(2, '0')}"` in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/domain/services/LessonSlotPlannerOrderingTest.kt` (FR-012, FR-013)
- [x] T011 [P] [SUBAGENT] [US1] Replace `"%.1f".format(...)` with a pure multiplatform tenths-rounding helper in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/data/repositories/DayPlanningPerformanceTest.kt` (FR-012, FR-013)
- [x] T012 [US1] Run `./gradlew testDebugUnitTest --tests "dev.nenoeldeeb.education.absencerecord.domain.services.LessonSlotPlanner*" --tests "dev.nenoeldeeb.education.absencerecord.data.repositories.DayPlanningPerformanceTest"` and verify `0` `java.*` matches in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/domain/`

**Checkpoint**: User Story 1 complete — `domain/` and JVM unit tests are 100% free of JVM-only formatting/locale calls. Get human approval.

---

## Phase 4: User Story 2 - Multiplatform File & Stream Handling for Backups and Shared Reports (Priority: P2)

**Goal**: Migrate backup read/write streams and report PNG file creation to `kotlinx-io` (preserving the 32 MB pre-decode size guard, failing explicitly on null output streams or failed PNG compression, sanitizing/capping report filenames at 200 UTF-8 bytes, and isolating `java.io.File` strictly to `FileProvider.getUriForFile`), plus migrate the 3 storage/report `androidTest` suites off `java.io.File`.
**Independent Test**: Run `ReportFileNameSanitizerTest` and `RepositoryIoFailureUnitTest` on the JVM plus `StorageRepositoryImplTest`, `StorageRepositorySizeGuardTest`, and `ReportRepositoryImplTest` on device.

### Tests for User Story 2

> Write T013 and T014 FIRST and verify RED before implementing T015–T017.

- [x] T013 [P] [TDD] [SUBAGENT] [US2] Create unit tests for normal English/Arabic names, `/`, `\`, `\u0000`, `..`, empty names, and 200-byte UTF-8 code-point/surrogate truncation in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/data/utils/ReportFileNameSanitizerTest.kt` (FR-006, FR-013)
- [x] T014 [P] [TDD] [SUBAGENT] [US2] Create MockK unit tests for `null` `openInputStream` (`FileRead`), `> maxBytes` (`ImportFileTooLarge`), `null` `openOutputStream` (`FileWrite`), `Bitmap.compress == false` partial-file deletion (`ReportGeneration`), and `CancellationException` propagation in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/data/repositories/RepositoryIoFailureUnitTest.kt` (FR-003, FR-005, FR-006, FR-008)

### Implementation for User Story 2

- [x] T015 [TDD] [US2] Implement `ReportFileNameSanitizer` in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/data/utils/ReportFileNameSanitizer.kt` enforcing `data-model.md` §3 (`studentName`, `month`, `sanitizedNameSegment`, and `fileName`) (FR-006, FR-013)
- [x] T016 [TDD] [US2] Migrate `app/src/main/java/dev/nenoeldeeb/education/absencerecord/data/repositories/StorageRepositoryImpl.kt` off `java.io.File` and `java.io.ByteArrayOutputStream` to `kotlinx-io` (`asSource`, `Buffer.readString`, `SystemFileSystem.sink`, `asSink`), enforcing `data-model.md` §2 (`maxBytes`, `READ_CHUNK_BYTES`, `totalBytes`, `buffer`, and null-output-stream `FileWrite` transitions) (FR-003, FR-004, FR-005, FR-008)
- [x] T017 [TDD] [REVIEW] [US2] Migrate `app/src/main/java/dev/nenoeldeeb/education/absencerecord/data/repositories/ReportRepositoryImpl.kt` to `kotlinx-io` (`Path`, `SystemFileSystem.createDirectories`, `Sink.asOutputStream`, `SystemFileSystem.delete`) and `ReportFileNameSanitizer`, enforcing `data-model.md` §3 (`reportPath` and failure cleanup invariant) while isolating `java.io.File` strictly to `FileProvider.getUriForFile` (FR-006, FR-007, FR-008, SC-002)
- [x] T018 [US2] Create `java.io.File`-free `kotlinx-io` test helper (`createDirectories`, recursive delete, UTF-8 read/write, byte length, `"file://$path".toUri()`) in `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories/TestFileSystemHelper.kt` (FR-012, FR-013)
- [x] T019 [P] [SUBAGENT] [US2] Migrate `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories/StorageRepositoryImplTest.kt` off `java.io.File` using `TestFileSystemHelper`, keeping file length ≤ 300 lines (FR-012, FR-013, SC-003)
- [x] T020 [P] [SUBAGENT] [US2] Migrate `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories/StorageRepositorySizeGuardTest.kt` off `java.io.File` using `TestFileSystemHelper` (FR-012, FR-013, SC-003)
- [x] T021 [P] [SUBAGENT] [US2] Migrate `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories/ReportRepositoryImplTest.kt` off `java.io.File` using `TestFileSystemHelper` and add path-unsafe student name (`"أحمد / مجموعة ١"`) coverage, keeping file length ≤ 300 lines (FR-006, FR-012, FR-013, SC-004)

**Execution notes**: Pause at T017 `[REVIEW]` to verify 200-byte UTF-8 boundary handling, pre-decode 32 MB chunk bail-out, and the single `FileProvider` `File` bridge before migrating `androidTest` suites.

**Checkpoint**: User Stories 1 and 2 independently functional and verified. Get human approval.

---

## Phase 5: User Story 3 - Localized Wall-Clock Time Formatting, Monotonic Feedback Timing & Governance Alignment (Priority: P3)

**Goal**: Replace `java.util.Calendar` in `TimeFormatter` (and `TimeFormatterTest`) with `kotlinx.datetime.LocalTime` + floor-mod `1440` + localized `strings.xml` templates, replace `System.currentTimeMillis()` in `SoundPlayer` with `TimeSource.Monotonic` (`null` initial mark), and align `AGENTS.md` and `README.md`.
**Independent Test**: Run `TimeFormatterUnitTest` and `SoundPlayerThrottleTest` on the JVM, run `TimeFormatterTest` and schedule UI tests on device across English/Arabic and 12h/24h modes, and inspect `AGENTS.md` and `README.md`.

### Tests for User Story 3

> Write T022 and T023 FIRST and verify RED before implementing T024 and T025.

- [x] T022 [P] [TDD] [SUBAGENT] [US3] Create unit tests for floor-mod `1440` normalization and 12h/24h projection across `-30`, `0`, `540`, `720`, `1380`, `1410`, `1440`, and `1680` minutes in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/TimeFormatterUnitTest.kt` per `contracts/localization-and-io-contracts.md` §1 (FR-009, FR-010)
- [x] T023 [P] [TDD] [SUBAGENT] [US3] Create unit tests using `kotlin.time.TestTimeSource` for first-tap `null`-mark playback, `< 150 ms` suppression, `>= 150 ms` allowance, and silent/vibrate ringer non-advancement in `app/src/test/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/SoundPlayerThrottleTest.kt` (FR-011)

### Implementation for User Story 3

- [x] T024 [TDD] [REVIEW] [US3] Migrate `app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/TimeFormatter.kt` off `java.util.Calendar` onto `kotlinx.datetime.LocalTime`, `DateFormat.is24HourFormat(context)`, and localized integer-placeholder resources (`time_format_24h`, `time_format_12h`, `time_period_am`, `time_period_pm`), enforcing `data-model.md` §4 (`minutes`, `normalizedMinutes`, `localTime`, `display12Hour`, and `isAm`) (FR-009, FR-010, SC-001, SC-005)
- [x] T025 [TDD] [US3] Migrate `app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/SoundPlayer.kt` off `System.currentTimeMillis()` onto `kotlin.time.TimeSource.Monotonic` and nullable `@Volatile` `TimeMark`, enforcing `data-model.md` §5 (`Uninitialized` `lastPlayedMark == null` and `Armed(mark)` `150.milliseconds` transitions) (FR-011, SC-001)
- [x] T026 [P] [SUBAGENT] [US3] Rewrite `app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/TimeFormatterTest.kt` without `java.util.Calendar` to verify 12h/24h formatting under English and Arabic locale contexts plus `-30`, `0`, `540`, `720`, `1380`, `1410`, `1440`, and `1680` minute inputs (FR-009, FR-010, FR-012, SC-005)
- [x] T027 [P] [SUBAGENT] [US3] Update `AGENTS.md` to document `kotlinx-io-core`, the zero-`java.*` requirement in `domain/` and `presentation/`, and the single `FileProvider.getUriForFile` Android SDK boundary rule (FR-014)
- [x] T028 [P] [SUBAGENT] [US3] Update `README.md` (`Tech Stack → Libraries`) to add `Kotlinx IO` alongside `Kotlinx Datetime` and `Kotlinx Serialization` (FR-014)

**Execution notes**: Pause at T024 `[REVIEW]` to confirm integer resource formatting preserves locale-native digits (`٩:٠٠ ص` / `9:00 AM`) and post-midnight TalkBack slider wraparound.

**Checkpoint**: All three user stories complete and independently testable. Get human approval.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Full-repository portability audit, formatting, static lint, JVM tests, multi-API device verification, and TalkBack spot-check.

- [x] T029 [REVIEW] Run all 5 static `java.*` portability and `<= 300`-line file-size audit commands in `specs/009-kotlin-library-migration/quickstart.md` §2 across `app/src/` (FR-013, SC-001, SC-002, SC-006)
- [x] T030 Run `./gradlew ktlintFormat && ./gradlew check` from repo root and resolve any formatting, lint (`MissingTranslation` / `ExtraTranslation`), or JVM unit test issues per `specs/009-kotlin-library-migration/quickstart.md` §3 (SC-006)
- [x] T031 Run `rm -rf app/build/outputs/androidTest-results/ && ./gradlew connectedDebugAndroidTest` on both an **API 26** and an **API 35** emulator/device (verifying `adb devices` shows active targets and non-zero test counts) per `specs/009-kotlin-library-migration/quickstart.md` §4 (SC-003, SC-004, SC-005)
- [x] T032 Perform the Arabic 12h/24h + TalkBack post-midnight `BusyAppointmentDialog` slider check and first-tap attendance tone spot-check in `specs/009-kotlin-library-migration/quickstart.md` §5 (Principle VI)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: No dependencies — start immediately (`T001`–`T002`).
- **Phase 2 (Foundational)**: Depends on Phase 1 (`T003`–`T007`) — **BLOCKS** User Story 2 (`kotlinx-io-core`) and User Story 3 (`time_*` string resources). *(Note: User Story 1 uses only Kotlin common stdlib and can even run concurrently with `T004`–`T006` after `T001`.)*
- **Phase 3 (US1 — P1 MVP)**: Independent of US2 and US3 (`T008`–`T012`).
- **Phase 4 (US2 — P2)**: Depends on `T004`/`T007` (`kotlinx-io-core`); independent of US1 and US3 (`T013`–`T021`). Within US2: `T013` → `T015` → `T017`; `T014` → `T016` & `T017`; `T018` → `T019`, `T020`, `T021` (parallel).
- **Phase 5 (US3 — P3)**: Depends on `T005`–`T007` (`strings.xml` + `values-ar/strings.xml`); independent of US1 and US2 (`T022`–`T028`). Within US3: `T022` → `T024` → `T026`; `T023` → `T025`; `T027` & `T028` parallel after `T003`.
- **Phase 6 (Polish)**: Depends on Phases 3, 4, and 5 (`T029`–`T032`).

### Parallel Opportunities

- **Foundational**: `T005` (`values/strings.xml`) and `T006` (`values-ar/strings.xml`) run in parallel.
- **Cross-Story Fan-Out (post-Phase 2)**:
  - Subagent A → **US1** (`T008`–`T012`: `domain/services/` + 2 unit tests)
  - Subagent B → **US2** (`T013`–`T021`: `data/utils/`, `data/repositories/`, and 3 `androidTest` suites)
  - Subagent C → **US3** (`T022`–`T028`: `presentation/utils/`, `TimeFormatterTest`, `AGENTS.md`, `README.md`)
- **Within US2**: `T013` and `T014` run in parallel; `T019`, `T020`, and `T021` run in parallel after `T018`.
- **Within US3**: `T022` and `T023` run in parallel; `T026`, `T027`, and `T028` run in parallel after `T024`.

## Parallel Example: User Story 2

```text
# 1. Parallel RED unit test authoring:
Task T013: "Create ReportFileNameSanitizerTest in app/src/test/.../data/utils/ReportFileNameSanitizerTest.kt"
Task T014: "Create RepositoryIoFailureUnitTest in app/src/test/.../data/repositories/RepositoryIoFailureUnitTest.kt"

# 2. Parallel androidTest migration (after T018 TestFileSystemHelper):
Task T019: "Migrate StorageRepositoryImplTest off java.io.File"
Task T020: "Migrate StorageRepositorySizeGuardTest off java.io.File"
Task T021: "Migrate ReportRepositoryImplTest off java.io.File + path-unsafe name test"
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 (`T001`–`T002`) and Phase 2 (`T003`–`T007`).
2. Complete Phase 3 (**US1**, `T008`–`T012`) to achieve 100% KMP-common purity across `domain/` and eliminate JVM `String.format` in unit tests.
3. Validate independently with `./gradlew testDebugUnitTest` before touching Android data/presentation layers.

### Incremental Delivery

1. **Foundation (`T001`–`T007`)** → Governance, `kotlinx-io-core`, and bilingual string templates ready.
2. **US1 (`T008`–`T012`)** → `domain/` KMP-pure + deterministic multi-locale tie-breaks verified.
3. **US2 (`T013`–`T021`)** → Multiplatform streaming backup I/O + sanitized report generation + `java.io.File`-free storage/report `androidTest` suites.
4. **US3 (`T022`–`T028`)** → Resource-localized `LocalTime` display + monotonic `SoundPlayer` + updated `AGENTS.md`/`README.md`.
5. **Polish (`T029`–`T032`)** → Static audit, `ktlintFormat` + `check`, API 26 + API 35 full device suites, and TalkBack verification.

---

## Superpowers Execution

### Execution Discipline by Marker

- **[TDD]**: Write failing test first → run targeted test (confirm RED) → implement minimal production code → run test (confirm GREEN) → refactor keeping every file ≤ 300 lines.
- **[SUBAGENT]**: Dispatch independent `[P] [SUBAGENT]` tasks concurrently where file sets do not overlap; otherwise execute sequentially in session.
- **[REVIEW]**: Pause execution (`T007`, `T017`, `T024`, `T029`), summarize findings/diffs, and wait for explicit user approval before continuing.
- **[P]**: Safe to batch in parallel within the same phase.

### Checkpoint Protocol

At every phase boundary:
1. Summarize completed tasks and line-count status (`<= 300` lines per `.kt` file).
2. Run applicable `./gradlew testDebugUnitTest` or static checks.
3. Report results and ask: `"Phase [N] complete. Proceed to Phase [N+1]?"`
4. Continue only after user confirmation.

---

## Phase 7: Convergence

- [x] T033 CRITICAL: Replace JVM-only `System.identityHashCode(originalData)` in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/domain/models/ParsedStudentImportData.kt` with a KMP-common ID strategy (assigning deterministic IDs in `ParseImportFileUseCase.kt` and updating `ParsedStudentImportDataTest.kt`) so `domain/` contains zero `java.*`/JVM-only calls per Constitution III, SC-001 (contradicts)
- [x] T034 CRITICAL: Replace JVM-only `javaClass` checks in `StringResource.equals` and `PluralResource.equals` in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/UiText.kt` with KMP-common type checks (`other !is StringResource` / `other !is PluralResource`) per Constitution III, SC-001 (contradicts)
- [x] T035 CRITICAL: Import KMP-common `kotlin.concurrent.Volatile` in `app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation/utils/SoundPlayer.kt` so `@Volatile` does not resolve to JVM-only `kotlin.jvm.Volatile` per Constitution III, SC-001 (contradicts)
