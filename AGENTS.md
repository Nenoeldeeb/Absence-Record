# AGENTS.md - LLM Code Guidelines

## Core Architecture (Clean + MVI)

- **Domain (`domain/`)**: `models/`, `repositories/` (interfaces), `usecases/` (single action, `operator fun invoke`), `services/`.
- **Data (`data/`)**: `repositories/` (impls), `datasources/local/` (Room Entities/DAOs), `mappers/`.
  - **Rule**: Standardize return types to `Result<T>`. NO `try-catch` escaping to the domain/presentation layers; handle with `onSuccess`/`onFailure`.
- **Presentation (`presentation/`)**:
  - `screens/components/` (Shared UI composables).
  - `screens/[feature]/` (Feature-grouped files). Includes `Screen.kt`, `ViewModel.kt` (Suffix: `ViewModel`), `ScreenState.kt` (Suffix: `ScreenState`), `ScreenEvent.kt` (Suffix: `ScreenEvent`).
  - `theme/` and `utils/`.

## State & ViewModels

- **State**: Single immutable data class marked `@Stable`. Mutate strictly via `_uiState.update { it.copy(...) }`. Use `derivedStateOf` for derived properties.
- **Events**: Defined as `sealed interface ScreenEvent`.
- **Composable Observation**: Collect state ONLY via `collectAsStateWithLifecycle()`.
- **Async Execution**: Use `viewModelScope.launch`. NEVER create raw `Job` instances.

## Accessibility

- All interactive composables MUST have meaningful `contentDescription` values.
- Touch targets MUST be at least 48dp.
- Color MUST NOT be the sole indicator of state; use icons or text labels too.
- Test each screen with TalkBack before shipping.

## Code Quality

- Every source file (including test files) MUST NOT exceed 300 lines. Break
  large files into focused units.

## Code Boundaries & Dependency Direction

Dependencies point **inward only**:

```text
presentation/  ──►  domain/  ◄──  data/
                               (data implements the interfaces declared in domain)
```

- `domain/` MUST NOT import from `data/` or `presentation/`.
- `presentation/` MUST NOT import from `data/` directly — reach persistence only
  through use cases.
- Base package: `app/src/main/java/dev/nenoeldeeb/education/absencerecord/`
  - `domain/models|repositories|services|usecases/<group>/`
  - `data/datasources/local/{entities,daos}/`, `data/repositories/`, `data/mappers/`
  - `presentation/screens/<feature>/Screen.kt` (+ `ScreenContent.kt`, `ScreenState.kt`, `ScreenEvent.kt`, `ScreenUiEffect.kt` (e.g. `StudentDetailScreenUiEffect.kt`))
  - `presentation/screens/<feature>/{components,dialogs,delegates}/`
  - `presentation/screens/components/` = cross-feature shared composables
  - `app/navigation/` = composition-based navigation (NO navigation library)
- Every feature screen follows the same split: `Screen.kt` is thin (ViewModel
  wiring, `collectAsStateWithLifecycle()`, stable `onEvent`, platform launchers,
  navigation params); `ScreenContent.kt` is a separate file, stateless, and owns
  the Scaffold, message snackbar LaunchedEffects, body and dialog aggregator.
- New features group by **presentation feature**, not by scattering edits across
  every layer. Use-case dirs mirror the existing groups: `attendance`, `classes`,
  `report`, `schedule`, `student`, `transfer`.

## ViewModel Delegates

- When a ViewModel outgrows the 300-line cap, extract cohesive behaviour into
  `presentation/screens/<feature>/delegates/<Name>Delegate.kt`. The ViewModel owns
  state; the delegate holds the injected action/operation handler.
- Standard delegate contract: constructor `(deps..., scope: CoroutineScope,
  updateState: ((State) -> State) -> Unit)` worn as a trailing lambda at the
  wiring site (`Delegate(deps, viewModelScope) { _uiState.update(it) }`).
- Delegates mutate state ONLY via `updateState` and launch ONLY via their
  `scope` — never take a `MutableStateFlow`. Navigation/one-off side effects go
  through `emitX: suspend () -> Unit` constructor params.
- A `uiState: StateFlow` READ param is allowed when the delegate must observe
  state (flatMapLatest, snapshots); param order is then
  `(deps..., uiState, scope, updateState)`.
- Pure/stateless delegates (transform functions of passed-in values) may stay
  parameter-free; Result-returning pure delegates may remain where the
  ViewModel updates state right where the result is consumed.
- Dialogs live in `dialogs/` (one file per dialog); a screen showing more than
  one dialog gets an `XDialogs` aggregator composable at the feature root.
- `handlers/` is retired; extracted ViewModel logic lives only in `delegates/`.
- Established pattern: `ScheduleViewModel` → `HourManagementDelegate`;
  `StudentDetailViewModel` → `StudentScheduleTabsDelegate` + `BusyManagementDelegate`;
  `StudentsViewModel` → 4 delegates. Prefer this over letting a ViewModel grow.

## Kotlin & Project Specifics

- **Dates**: Use `kotlinx.datetime` exclusively (NO `java.time`).
- **Strings**: Use `strings.xml` (with `values-ar/` support) and the `UiText` wrapper state. NO hardcoded strings.
- **Serialization**: Use `kotlinx.serialization` (`@Serializable`).
- **I/O & KMP Portability**: Use `kotlinx-io` (`org.jetbrains.kotlinx:kotlinx-io-core` — `Buffer`, `Source`/`Sink`, `SystemFileSystem`, `Path`) for file and byte-stream operations, `kotlin.time.TimeSource.Monotonic` for elapsed-time throttling, and Kotlin common stdlib APIs (`String.lowercase()`, `padStart`). Production `domain/` and `presentation/` MUST contain zero `java.*` imports or JVM-only stdlib calls; `data/` confines `java.io.File` strictly to mandatory Android SDK signatures with no multiplatform overload (`FileProvider.getUriForFile`).
- **DI**: Manual via `AppContainer` and `AppViewModelProvider`.
- **Room migrations**: Any schema change MUST add an explicit `Migration` with a
  version bump. Destructive migration is NOT acceptable (user data). Commit the
  regenerated `app/schemas/` JSON and add a migration test in `androidTest/`
  (see `ScheduleDaoMigrationTest`).
  - **Do NOT use `ALTER TABLE … RENAME COLUMN`**: it needs SQLite 3.25 (API 30)
    and this app supports API 26, so the migration fails outright below that.
    Rebuild the table instead, and set `PRAGMA legacy_alter_table = ON` first —
    otherwise renaming rewrites the child foreign keys, leaving them pointing at
    the discarded copy, whose `DROP` then CASCADE-deletes the child rows
    (see `ScheduleDaoMigrationRebuildTest`).
  - Test migrations on more than one device. A second API 26 emulator is what
    exposed the above; a single API 35 run reported green throughout.
- **Lesson length, not headcount**: a lesson block's size is its LENGTH in
  minutes (10–120, steps of 10). Student capacity is DERIVED as `length / 10`
  and is never stored, never editable, and never displayed as a separate input.
  Anything that still says "max students" as a *stored* value is a bug.
- **Derived running order**: a student's position in a block is not stored
  either. It is recomputed on every read by `LessonSlotPlanner` from the block's
  students, their commitments and the block's length. Do NOT cache it, do NOT
  add an ordering column, and do NOT re-sort the list the UI receives — the
  order arriving from the repository is the order to render.
- **Per-slot conflict checks**: a student is validated against their OWN ten
  minutes, never against the block's full extent. A commitment later inside the
  block must not reject or evict them (FR-027, FR-038).
- **Conflicting edits are two-phase**: anything that could drop students returns
  a proposal without writing, and commits only after an explicit confirmation.
  A reported removal must actually be performed, not merely named.
- **Class Filter Pattern**: Unified multi-select class filter shared across Calendar (attendance dialog) and Students screens.
  - `ClassFilterRepository` (domain/repositories/) + `ClassFilterRepositoryImpl` (data/repositories/) share an in-memory `selectedClassIds: StateFlow<Set<Int>>` (default `emptySet()`) observed by both ViewModels.
  - `ClassCheckboxFilter` (presentation/screens/components/) is the shared multi-select checkbox dropdown used by both screens.
  - Filter semantics: empty set = unassigned students only; checked classes = enrolled students in those classes; no "Select All" entry.

## Testing (JUnit 6 + MockK)

- **Philosophy**: MUST explicitly test BOTH `onSuccess` and `onFailure` paths. Verify ViewModel error state bindings.
- **Unit tests (JVM)**: JUnit 6 + MockK is the standard. `mockk(relaxed = true)` is fine here.
- **On-device UI tests**: `mockk-android` CANNOT mock final ViewModel classes on
  device. Do NOT attempt it — and do not ship a test that works with one and
  passes only on a modern emulator. Instead extract a stateless content composable
  and drive it through a hand-rolled harness backed by `MutableStateFlow` plus an
  event recorder — see `ScheduleScreenContent` / `ScheduleScreenTestHarness` and
  `CalendarScreenContent`.
- **Async Tests**: Advance virtual time with `runTest`.

## Import & Backup Bounds

- **Backups are versioned** (`BACKUP_VERSION`, currently 3). A shape change must
  be signalled TWICE: bump the version AND rename the field, so either signal
  alone identifies the format.
- **A backup entry must never be guessed at.** Carrying both a length field and
  a legacy count — or neither — is malformed: skip it and count it (FR-046).
- **Cap what is parsed, not only what is written.** Record caps applied after
  decoding bound the database write but NOT the parse, by which point the memory
  is already spent. A file-size guard must run *before* decode
  (`StorageRepository.readTextFromUri`), and caps must live in `ImportCaps`
  with a comment giving the basis for each number.
- Anything skipped, capped or malformed is **counted and reported** in the
  import summary. A partial import is still an import.

## Naming, Branching & Commits

- **Files**: `PascalCase.kt`; lowercase directories.
- **Branches**: spec features use `NNN-kebab-case-feature-name`
  (e.g. `007-lesson-scheduling`); ad-hoc use `feat/`, `fix/`, `chore/`,
  `refactor/`. Long-lived: `develop`, `release`.
- **Commits**: Conventional Commits **with a scope** naming the affected feature
  or area — e.g. `feat(schedule): ...`, `fix(student-detail): ...`,
  `refactor(calendar): ...`.

## Build & Lint Commands

- **Setup**: A `signing.properties` file in the repo root is REQUIRED before any
  Gradle task can configure (`app/build.gradle.kts` reads it for both the debug
  and release signing configs). Copy the tracked template and fill it in:
  `cp signing.properties.example signing.properties`. Keystore paths in that
  file are resolved relative to the `app/` module directory
  (`../keystores/x.jks` = `<repo-root>/keystores/x.jks`).
- **Never commit** `signing.properties` or `keystores/` — they are git-ignored;
  only `signing.properties.example` is tracked.
- **Unit Test**: `./gradlew testDebugUnitTest --tests "PackageOrClass"`
- **UI Test**: `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class="PackageOrClass"` (AGP 9 does NOT support `--tests` on this task)
  - **Run the WHOLE suite, not one class at a time.** Per-class invocations
    overwrite each other's results under `app/build/outputs/androidTest-results/`,
    so a green exit code can belong to neither run. `rm -rf` that directory first
    if you must run per class.
  - **Test on more than one API level.** API 26 and API 35 together have caught a
    crash-in-migration (SQLite < 3.25) and a mock that only intercepts on newer
    ART — neither visible on API 35 alone.
  - AGP 9 creates **no** `connectedReleaseAndroidTest` task, so instrumented
    timings are debug-build timings. Treat a cold-start figure as meaningless and
    report warm numbers separately.
  - A run reporting **zero tests** means the device dropped, not a pass. Check
    `adb devices` before believing any result.
- **Format**: `./gradlew ktlintFormat` (ALWAYS run before commit; builds do **NOT** auto-format — the `lint` task also runs `ktlintCheck`)
- **Validate**: `./gradlew check` (ktlint + lint + tests)
- **Note**: There is no CI in this repository — all gates are run locally and
  manually. Do not assume a pipeline will catch violations.

<!-- SPECKIT START -->
For additional context about technologies to be used, project structure,
shell commands, and other important information, read the current plan:
specs/009-kotlin-library-migration/plan.md
<!-- SPECKIT END -->

## Active Technologies

- Kotlin 2.4.0+ / Kotlin JVM 25 + Jetpack Compose, Room, Kotlinx Datetime, Kotlinx IO, Kotlinx Serialization (001-refactor-students-viewmodel, 009-kotlin-library-migration)
- Room SQLite database (001-refactor-students-viewmodel)

## Recent Changes

- 009-kotlin-library-migration: Replaced avoidable JVM-only `java.*` standard library imports and inline calls with KMP-compatible equivalents across production and test suites: `LessonSlotPlanner` uses Kotlin common `String.lowercase()`; `StorageRepositoryImpl` and `ReportRepositoryImpl` use `kotlinx-io-core` (`0.9.3`) with streaming 32 MB `Buffer` reads, explicit null-stream/compression-failure errors, pure `ReportFileNameSanitizer` (path-token sanitization + 200-byte UTF-8 code-point cap), and `java.io.File` isolated strictly to `FileProvider.getUriForFile`; `TimeFormatter` uses `mod(1440)` + `kotlinx.datetime.LocalTime` + `DateFormat.is24HourFormat` + bilingual `strings.xml` templates; `SoundPlayer` uses `TimeSource.Monotonic` with a `null` initial `TimeMark`; migrated unit-test `String.format` calls and the 4 affected `androidTest` suites (`TestFileSystemHelper` + resource-contract `TimeFormatterTest`).

- 007-lesson-scheduling: Added weekly lesson scheduling. The Schedule page (pager page 2, next to Calendar) is the weekly availability plan ONLY: Saturday-first `WeekdaySelector` + list of hours with occupancy "x / y" (add/edit/delete via `HourDialog` — start time from a Material3 `TimePickerDialog` at exact-minute granularity — + delete confirm); each `HourRow` is expandable (`expandedHourIds` in `ScheduleViewModel` state, surviving tap-to-profile return) to show assigned student names READ-ONLY; tapping a name pushes `AppDestination.StudentDetail`. Assignment and busy management moved to the Student Detail screen (2026-08-09 spec revision): a Saturday-first `WeekdaySelector` (reused from schedule/components) + `SecondaryTabRow` "Lessons" | "Busy". Lessons tab: per-weekday lessons with unassign (hour id resolved from `observeHoursForWeekdayUseCase` by matching `startMinutes` + `assignedStudentIds`), "Add lesson" unavailable when the student already has a lesson that day (FR-019), `AddLessonDialog` offers only eligible hours (capacity FR-007, no busy overlap FR-009, "no hours for this day" hint FR-018). Busy tab: per-weekday busy CRUD via `BusyAppointmentDialog` (Material3 time picker start at exact-minute granularity + 0.5h–6h duration slider in 30-min steps with a live "Ends at" preview; a midnight-crossing block is invalid and blocks confirm) with PREVIEW-AND-CONFIRM — conflicting lessons are listed and removed only after the teacher confirms (FR-011); delete restores assignability (FR-012). Room schema: `available_lesson_hours`, `lesson_assignments`, `busy_appointments` tables with cascading deletes and overlap guards in `ScheduleDao` (busy insert/update auto-removal report retained at the data layer). Domain: `AvailableLessonHour`/`HourWithOccupancy`/`BusyAppointment`, `ScheduleRepository`, `ScheduleRules` (domain/services), use cases. Delegates: `ScheduleViewModel` → `HourManagementDelegate`; `StudentDetailViewModel` → `StudentScheduleTabsDelegate` + `BusyManagementDelegate` + `StudentScheduleDelegate` + `StudentDetailReportDelegate`. Instrumented UI tests use a mockk-free `ScheduleScreenTestHarness` (MutableStateFlow + event recorder + `ScheduleScreenContent` stateless extraction) because mockk-android cannot mock final ViewModels on-device; `connectedDebugAndroidTest` must use `-Pandroid.testInstrumentationRunnerArguments.class=...` (no `--tests` in AGP 9). Backup/restore (rev 3, 2026-08-09): the Students-screen import/export now carries schedule data via a single versioned JSON object `{version: 2, students, availableHours}` (superseded: `BACKUP_VERSION` is now 3, see "Import & Backup Bounds")` — export always writes the FULL availability plan regardless of selected students plus each selected student's `lessonAssignments`/`busyAppointments` (natural-key `weekday`+`startMinutes`, ids rebuilt on import); import merges additively (hours overlapping an existing hour skipped, imported busy wins over existing lessons, existing-hour capacity raised to fit imported lessons, orphan/duplicate/malformed entries skipped + counted), legacy flat-array files still restore students + dates only, unknown/higher versions rejected with `StudentError.UnsupportedBackupVersion`, and the post-import message reports schedule outcomes (FR-022…FR-033). Transfer use cases (data: `ScheduleBackupData`/`ParsedImportData` models): `ExportStudentsUseCase`, `ParseImportFileUseCase`, `PerformImportUseCase`.
- 006-student-detail-screen: Added Student Detail screen (view/edit name, change class, delete, month-filtered attendance calendar with per-month share image) reachable by tapping a student. Composition-based navigation in `app/navigation/` (`AppDestination` sealed interface + `AppNavigation` with `rememberSaveable` back-stack, `BackHandler`, `AnimatedContent`) — NO navigation library. Retired the Report screen: pager was then 2 pages (0: Students, 1: Calendar; 007 later added Schedule as page 2 → 3 pages today) and `presentation/screens/report/**` + its tests were deleted; share/attendance reporting moved into Student Detail (ReportUseCases kept for Detail share). Added a sort control on the Students top bar: `StudentsTopBar` with a `SortType` `DropdownMenu` (ByName/ByAttendance, existing 2-value enum — NOT expanded), threaded through `StudentsViewModel.loadData()` via `_uiState.map { it.sortType }.distinctUntilChanged()` + `flatMapLatest`. DI: `AppViewModelProvider.studentDetailFactory(studentId)` added; ReportViewModel
  initializer removed.
- 005-unified-class-filter: Unified class filter via `ClassFilterRepository`/`ClassFilterRepositoryImpl` (in-memory `selectedClassIds: StateFlow<Set<Int>>`), shared `ClassCheckboxFilter` across Calendar/Report/Students, and removed `ClassFilterDropdown`/`ClassFilter`.
- 002-class-filter-refactor: Moved class filter from top bar into attendance dialog as multi-select checkbox dropdown. Added `applyMultiClassFilter` extension, `ClassCheckboxFilter` composable, `Set<Int>` filter state, dynamic count, and attendance count clamping. Removed old filter icon and `ClassFilterDropdown` from calendar screen.
- 001-refactor-students-viewmodel: Added Kotlin 2.4.0+ / Kotlin JVM 25 + Jetpack Compose, Room, Kotlinx Datetime, Kotlinx Serialization
- 003-resolve-constitution-violations: Fixed 10 file-size violations + 6 architecture/accessibility violations. Added handler classes (`handlers/`), DayCell extraction, test base class pattern, and split use cases.
