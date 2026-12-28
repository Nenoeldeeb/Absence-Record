# Feature Specification: Multiplatform-Compatible Standard Library Migration

**Feature Branch**: `009-kotlin-library-migration`
**Created**: 2026-12-26
**Status**: Draft
**Input**: User description: "[decision.md](.specify/assessments/kotlin-library-migration/decision.md)"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Portable Core Business Rules & Deterministic Student Ordering (Priority: P1)

An educator viewing or editing a weekly lesson block sees assigned students ordered consistently by earliest relevant commitment and locale-independent alphabetical tie-breaking regardless of the device's active display language, while a maintainer can compile and verify the entire core business-rules layer and its unit tests with zero platform-locked standard library dependencies.

**Why this priority**: The core business-rules layer holds pure scheduling, attendance, and import-merge logic; making it 100% free of platform-specific standard library calls delivers immediate multiplatform portability with zero external dependency risk.

**Independent Test**: Can be verified independently by auditing the core business-rules layer and its unit tests for zero legacy platform standard library references and confirming all student slot-ordering scenarios (including mixed-case, duplicate-name, and multi-locale tie-breaks) produce identical deterministic results.

**Acceptance Scenarios**:

1. **Given** multiple students tied on their next commitment time whose names differ in letter casing (including characters sensitive to locale-specific case rules such as `I`/`i`), **When** a lesson block's running order is planned under English, Arabic, or Turkish device settings, **Then** the resulting student order is identical across all locales.
2. **Given** the core business-rules package and its portable unit test suite (`LessonSlotPlannerOrderingTest`), **When** a maintainer inspects all external dependencies and runs the unit test suite, **Then** zero legacy platform-only standard library references or formatting helpers exist and 100% of ordering and capacity tests pass; host-JVM default-locale mutation coverage (`LessonSlotPlannerLocaleTest`) is isolated in a dedicated `@Isolated` JVM boundary harness.

---

### User Story 2 - Multiplatform File & Stream Handling for Backups and Shared Reports (Priority: P2)

An educator importing a backup file, exporting student and schedule records, or sharing a monthly attendance report image experiences unchanged reliability, complete file truncation on overwrite, and immediate rejection of files exceeding 32 MB before full memory allocation, while file-path and byte-stream operations run on multiplatform I/O primitives rather than legacy platform file/stream buffers.

**Why this priority**: Backup transfer and report generation account for all remaining legacy file and byte-buffer dependencies in the data persistence layer and safeguard user data against memory exhaustion and partial overwrites.

**Independent Test**: Can be tested independently on device by writing, overwriting, and reading UTF-8 backup files (including multi-byte Arabic text), verifying the 32 MB streaming size cap rejects an oversize file by 1 byte without loading it completely, and generating a shareable monthly attendance image URI.

**Acceptance Scenarios**:

1. **Given** a backup file whose UTF-8 byte length exceeds the configured maximum (32 MB, or a lower test threshold by 1 byte, including multi-byte Arabic content), **When** the educator initiates an import, **Then** reading aborts immediately upon crossing the byte threshold without buffering the entire file in memory and surfaces the oversize-file error message.
2. **Given** an existing destination file containing longer prior text, **When** the educator exports a shorter backup (including an empty payload) to that destination, **Then** the previous contents are truncated completely and reading the file back returns the exact exported text.
3. **Given** a student's monthly attendance record (including Arabic student names and leap-year months), **When** the educator shares the monthly report, **Then** a valid 1080×1920 image file is written to the shared cache directory, any prior image for that student and month is cleanly overwritten, and a valid shareable content URI is returned, with any legacy platform file reference confined strictly to the single operating-system URI-sharing handoff.

---

### User Story 3 - Localized Wall-Clock Time Formatting, Monotonic Feedback Timing & Governance Alignment (Priority: P3)

An educator browsing lesson blocks and busy commitments sees wall-clock times rendered according to their device's 12-hour or 24-hour clock setting and active English or Arabic language — including start-of-day (`00:00`) and end-of-day (`24:00`) boundaries — and hears attendance audio cues throttled reliably even if the device wall clock shifts, while project governance documents accurately record the approved multiplatform library set.

**Why this priority**: Completes removal of legacy calendar and wall-clock utilities from the presentation layer and brings project governance and developer documentation into full alignment.

**Independent Test**: Can be tested independently by formatting boundary and mid-day minute values under 12-hour and 24-hour modes in English and Arabic locales, verifying rapid versus spaced attendance audio checks against clock jumps, and auditing project governance documents for completeness.

**Acceptance Scenarios**:

1. **Given** a device configured for 12-hour display in English or Arabic, **When** wall-clock times such as `540` minutes (9:00 AM) and `1380` minutes (11:00 PM) are formatted, **Then** the displayed text shows the localized 12-hour time and localized morning/evening period marker (`AM`/`PM` in English, `ص`/`م` in Arabic).
2. **Given** a device configured for 24-hour display, **When** wall-clock times including `0`, `540`, `1380`, `1410`, and the `1440` end-of-day boundary are formatted, **Then** each renders as a valid 24-hour time without error (with `1440` normalizing cleanly to midnight).
3. **Given** an educator toggling student attendance twice within 150 ms versus at least 150 ms apart while the system wall clock jumps backward or forward, **When** audio feedback eligibility is evaluated, **Then** throttling depends solely on monotonic elapsed time rather than wall-clock timestamps.
4. **Given** the completed migration, **When** a maintainer reviews the project constitution and contributor guides, **Then** the adopted multiplatform I/O capability and standard library boundaries are documented consistently across all required governance files.

### Edge Cases

- **End-of-day (`1440` minutes), post-midnight overflow, and negative minute inputs**: Live UI previews (such as the busy-appointment duration slider's accessibility state description when start time plus duration exceeds `1440` minutes, e.g., `1680`) pass values outside `0..1439` to time formatting; the formatter must floor-mod any integer input modulo `1440` into `0..1439` (so `1440` → `00:00`, `1680` → `04:00`, `-30` → `23:30`) rather than crashing with an out-of-range hour error.
- **Noon (`720` minutes) vs. midnight (`0` / `1440` minutes) in 12-hour mode & locale-native digits**: Both `0` and `720` display hour `12` rather than `0`, paired with the morning marker at midnight and the afternoon/evening marker at noon, and integer hour/minute placeholders allow device locales using Eastern Arabic-Indic numerals (`٠`–`٩`) to render native digits (`٩:٠٠ ص`) while Western-digit locales render `9:00 AM`.
- **Peak memory during 32 MB streaming backup reads**: Multiplatform chunked buffering must transfer and decode UTF-8 text directly from pooled buffer segments rather than holding separate raw-byte and copied-array duplicates alongside the decoded text at the 32 MB ceiling.
- **Multi-byte UTF-8 size enforcement**: A file containing 600 two-byte Arabic characters (~1,200 bytes) must be measured by raw UTF-8 byte count — not character count — so a 1,024-byte limit refuses it immediately.
- **Truncation on file overwrite**: Writing shorter or empty content over a longer existing file or cached report image must truncate trailing bytes rather than leaving corrupted remainder data.
- **Path separators, traversal tokens, or overlong multi-byte student names during report generation**: A student name containing `/`, `\`, null characters, or `..` (e.g., `"أحمد / مجموعة ١"`) must have those path-unsafe tokens sanitized to underscores (`_`), and the sanitized name segment must be truncated on whole Unicode character/code-point boundaries to at most `200` UTF-8 bytes so `"calendar_<name>_<month>.png"` never escapes `shared_images` or exceeds the 255-byte OS filename limit (`ENAMETOOLONG`).
- **Unreadable, missing, or unopenable URI targets & partial image failures**: Attempting to read a non-existent URI, receiving a null output stream when writing to a content URI, or encountering a false/failed image compression outcome must return a structured file-read, file-write, or report-generation failure (deleting any incomplete cached report file) rather than silently succeeding or throwing an unhandled exception.
- **Cross-OS whitespace differences in legacy time tests (`\u0020` vs `\u202F`)**: Older OS versions emit regular ASCII spaces in system time formatters while newer OS versions emit narrow no-break spaces (`\u202F`); on-device time-formatting tests must validate against the application's localized resource contract (including 12-hour, 24-hour, English, Arabic, and boundary values) without relying on legacy calendar or inconsistent OS whitespace oracles.
- **First-tap audio initialization & muted taps**: Lazy initialization of the audio helper on the user's very first attendance tap must leave the monotonic time mark unset (`null`) prior to playback so the first audible tap is never throttled, and silent/vibrate-suppressed or throttled taps must not advance the mark.
- **System wall-clock adjustments during attendance marking**: Automatic network time updates or manual clock changes backward must never freeze audio feedback until the old wall-clock timestamp catches up.

#### Brainstorm Prompts

- **Boundary conditions**: Are any minute-of-day values outside `0..1440` ever passed to time display helpers, and how should wrap-around behave?
- **Error scenarios**: Do multiplatform I/O exceptions map to the exact same user-facing file read, file write, and report generation error states as before?
- **Scale**: Does chunked multiplatform buffering maintain constant small chunk allocations up to the 32 MB import ceiling?
- **Security**: Are file-size guards still enforced strictly prior to text decoding and JSON parsing?
- **User confusion**: Does localized 12-hour and 24-hour time formatting match user expectations in both left-to-right (English) and right-to-left (Arabic) layouts?
- **Data integrity**: Are exported backup files and generated PNG reports byte-complete and properly flushed/closed on all success and failure paths?
- **Backwards compatibility**: Do existing version 2, version 3, and legacy flat-array backup files continue to import identically?

## Open Questions

| # | Question | Status | Resolution |
|---|----------|--------|------------|
| Q1 | Should inline/unimported legacy runtime calls (byte-stream buffering in backup reading, wall-clock timestamp throttling in audio feedback, and legacy string-format helpers in unit tests) be migrated alongside top-of-file imports? | Resolved | Yes — migrating them eliminates hidden runtime coupling in touched modules and improves clock-jump resilience in audio throttling. |
| Q2 | How should the operating-system file-sharing URI provider boundary be handled where the platform API mandates a platform file object? | Resolved | All directory creation, path composition, and byte-stream writing migrate to multiplatform I/O; conversion to a platform file reference is confined strictly to the single operating-system URI-provider call site. |
| Q3 | What exact formatting contract applies when replacing legacy calendar-based time display with multiplatform time values and localized string resources? | Resolved | Honor device 12/24-hour preference; format 24-hour times as two-digit hour and two-digit minute (`00:00`–`23:59`), and 12-hour times as `1`–`12` hour with two-digit minute and localized English (`AM`/`PM`) or Arabic (`ص`/`م`) markers via string resources. |
| Q4 | How should wall-clock time formatting handle minute values outside `0..1439` (such as `1440` or post-midnight live slider sums like `1680` in `BusyAppointmentDialog`)? | Resolved | Wrap any integer input via floor-modulo `1440` into `0..1439` (`1440` → `00:00`, `1680` → `04:00`, `-30` → `23:30`), preserving legacy lenient wraparound and preventing out-of-range crashes. |
| Q5 | How should migrated I/O paths handle a null content output stream during backup export or a `false` return from report image compression? | Resolved | Fail explicitly with structured `FileWrite` or `ReportGeneration` errors respectively, and delete any partially created report file on compression failure. |
| Q6 | How should report filenames handle student names containing path separators (`/`, `\`), null bytes, or `..` traversal sequences? | Resolved | Sanitize only path-unsafe tokens (`/`, `\`, `\u0000`, and `..`) to `_` when building the cached report filename, preserving spaces and Unicode/Arabic letters so existing safe names stay unchanged and generated files never escape `shared_images`. |
| Q7 | Should `TimeFormatter` pre-format ASCII digits via multiplatform `LocalTime.Format` or pass integer hour/minute arguments to localized string templates? | Resolved | Pass integer hour and minute values to localized string resource templates (`%1$d:%2$02d %3$s` for 12-hour, `%1$02d:%2$02d` for 24-hour) so the OS renders locale-native numerals (e.g., `٩:٠٠ ص` or `9:00 AM`) automatically. |
| Q8 | Should the 4 on-device test files (`StorageRepositoryImplTest`, `StorageRepositorySizeGuardTest`, `ReportRepositoryImplTest`, `TimeFormatterTest`) also drop their `java.io.File` and `java.util.Calendar` imports? | Resolved | Yes — migrate all 4 on-device test files to multiplatform file/path helpers and string-URI builders, and assert `TimeFormatterTest` against the localized string-resource contract so API 26 and API 35 pass identically without `\u202F` vs `\u0020` ICU drift. |
| Q9 | How should the monotonic time mark in `SoundPlayer` be initialized and updated across first play, rapid taps, and muted ringer modes? | Resolved | Keep the mark uninitialized (`null`) until the first sound is actually permitted so lazy class loading on the first tap never swallows playback, and update the mark only when a sound is allowed to play. |
| Q10 | How should report filenames guard against the 255-byte OS filename limit (`ENAMETOOLONG`) when multi-byte Arabic/Unicode student names are long? | Resolved | Bound the sanitized student-name segment to at most `200` UTF-8 bytes on whole Unicode character boundaries so normal names stay identical while overlong multi-byte names stay safely below 255 bytes. |

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The core business-rules module MUST perform all locale-independent text normalization and student name tie-break ordering using multiplatform-portable operations, with zero legacy platform-locked standard library references.
- **FR-002**: Student running-order tie-breaking by name MUST remain case-insensitive and deterministic across all device locales, producing identical orderings regardless of the active system language.
- **FR-003**: Backup file reading MUST stream incoming data in bounded chunks into a multiplatform segment buffer (decoding UTF-8 directly from the buffer without allocating a duplicate full-size intermediate byte array) and abort immediately with an oversize-file failure the moment cumulative bytes read exceed the maximum byte limit (default 32 MB / `33,554,432` bytes), prior to text decoding.
- **FR-004**: Backup file size limits MUST measure raw byte count rather than character count so multi-byte UTF-8 text (such as Arabic names) cannot bypass the memory cap.
- **FR-005**: Backup file writing MUST use multiplatform I/O primitives for direct file-URI destinations (truncating any pre-existing file content completely) and platform content-stream writing in truncating write mode (`"wt"`) for non-file content URIs so both `file://` and `content://` destinations truncate pre-existing content completely on API 26–37, returning an explicit file-write failure if the platform returns a null output stream.
- **FR-006**: Monthly attendance report saving MUST create the shared image cache directory, sanitize path-separator and traversal tokens (`/`, `\`, null bytes, and `..`) in the student's name to underscores while keeping spaces and Unicode/Arabic characters intact, cap the sanitized name segment at `200` UTF-8 bytes on whole character boundaries so the filename never exceeds the 255-byte filesystem limit or escapes the shared cache directory, and stream compressed PNG image bytes using multiplatform file and sink primitives (overwriting any existing report file cleanly); if image compression reports failure (`false`) or throws, the operation MUST delete any incomplete report file and return a structured report-generation failure.
- **FR-007**: Platform-specific file object references in production code MUST be eliminated everywhere except at the single operating-system file-sharing URI provider handoff where the platform contract provides no multiplatform path overload.
- **FR-008**: All file-read, file-write, and report-generation failures MUST continue to be caught at the data boundary and returned as structured application error states (file read, file write, oversize import file, and report generation errors) while preserving task cancellation propagation.
- **FR-009**: Wall-clock time display formatting MUST normalize any integer minute input into `0..1439` using floor-modulo `1440` (`1440` → `00:00`, post-midnight sums like `1680` → `04:00`, negative values wrapped into the preceding 24-hour cycle) before constructing a multiplatform time value, without legacy calendar or date-wrapper utilities.
- **FR-010**: Wall-clock time display formatting MUST respect the user's device 12-hour versus 24-hour clock preference and pass integer hour and minute arguments into localized application text resource templates (`1`–`12` hour with zero-padded two-digit minute and localized `AM`/`PM` or `ص`/`م` marker in 12-hour mode; zero-padded two-digit hour and minute in 24-hour mode) so locale-native numerals (such as Eastern Arabic-Indic digits `٩:٠٠ ص`) render automatically, with no hardcoded user-facing strings.
- **FR-011**: Attendance audio feedback debounce timing MUST measure minimum inter-tone intervals (150 ms) using a multiplatform monotonic time mark that starts uninitialized (`null`) — ensuring the first audible attendance tap in a session always plays immediately — and updates only when playback is permitted.
- **FR-012**: Both unit tests and the four affected on-device test suites MUST replace legacy platform-locked file, calendar, and string-formatting calls with multiplatform I/O helpers, string-based URI construction, multiplatform string padding/formatting, and localized resource time assertions while keeping test frameworks and test runners unchanged.
- **FR-013**: Every created or modified source and test file MUST remain at or below 300 lines.
- **FR-014**: Project governance and contributor documentation (the project constitution, agent guidelines, and project overview documentation) MUST be updated to approve and document the multiplatform I/O capability and standard library portability rules before completion.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% of production files in the core business-rules and user-interface presentation modules contain zero legacy platform-locked standard library imports or inline calls.
- **SC-002**: Across the entire main application source tree and the four migrated on-device test suites, legacy platform file and calendar references are reduced from 8 files to at most 1 isolated operating-system file-sharing URI handoff call site in production code.
- **SC-003**: 100% of backup import/export scenarios — including empty files, multi-byte Arabic text, overwrite truncation, unreadable locations, acceptance at the exact 32 MB byte limit, and immediate refusal at 1 byte over the limit — pass verification on both minimum-supported and current target operating-system versions.
- **SC-004**: 100% of monthly attendance report generation and URI-sharing scenarios — including Arabic student names, leap-year months, and file overwrites — produce valid 1080×1920 images and shareable content links on device.
- **SC-005**: 100% of wall-clock time formatting checks across midnight (`0` and `1440` minutes), noon (`720` minutes), morning (`540` minutes), and late-evening (`1380` and `1410` minutes) values render accurately in both 12-hour and 24-hour device modes across English and Arabic languages, with all schedule and student-detail screen checks passing.
- **SC-006**: 0 source or test files exceed the 300-line limit, and 100% of automated style, static quality, unit test, and governance documentation checks pass without regression.

## Assumptions

- Test frameworks and test-runner libraries (unit and on-device test harnesses) are explicitly excluded from replacement, per the approved assessment decision.
- Build-level runtime library backporting for older mobile operating-system versions remains enabled because existing multiplatform date/time capabilities still rely on backported platform support under the hood on mobile devices.
- Replacing the operating system's built-in file-sharing provider component with a custom provider is out of scope; bridging a multiplatform file path to a platform file reference at that single OS call site is the intended boundary.
- Localized time display text templates for English and Arabic follow the same resource-based localization model already established for month and weekday formatting in the application, using locale-appropriate period labels (`AM`/`PM` and `ص`/`م`) and standard number formatting.

## Brainstorm Log

<!--
  This section records insights from /speckit.superspec.brainstorm sessions.
  Each entry is dated and summarizes what was discovered and decided.
  Do not edit manually — this is maintained by the brainstorm command.
-->

### Session 2026-12-26
**Focus**: Boundary conditions, I/O failure modes, report filename path safety, and localized numeral rendering
**Key insights**:
- `BusyAppointmentDialog` evaluates `formatTime(startMinutes + effectiveDuration)` unconditionally for TalkBack `stateDescription`, producing inputs > `1440` (up to `1770`); floor-modulo `1440` prevents `LocalTime` crashes while matching legacy wraparound (Q4).
- `StorageRepositoryImpl.writeTextToUri` silently succeeded on `null` content output streams and `ReportRepositoryImpl` ignored `Bitmap.compress` returning `false`; both must now return explicit domain failures and clean up partial files (Q5).
- Embedded student names in cached report filenames could contain `/` or `..`, causing nested segment failures or path escape under multiplatform `Path`; path-unsafe tokens must be sanitized to `_` while preserving spaces and Arabic/Unicode characters (Q6).
- Passing integer hour/minute arguments to localized string templates preserves OS locale-native numeral rendering (such as `٩:٠٠ ص`), and decoding UTF-8 directly from pooled multiplatform buffer segments avoids duplicate 32 MB byte-array allocations (Q7).
**Spec updates**: Updated FR-003, FR-005, FR-006, FR-009, FR-010; added Q4–Q7 to Open Questions; expanded Edge Cases across all four areas.

### Session 2026-12-27
**Focus**: On-device test portability & cross-OS ICU parity, first-tap monotonic audio initialization, and multi-byte filesystem filename limits
**Key insights**:
- All 4 affected on-device test suites (`StorageRepositoryImplTest`, `StorageRepositorySizeGuardTest`, `ReportRepositoryImplTest`, `TimeFormatterTest`) will drop `java.io.File` and `java.util.Calendar`, and `TimeFormatterTest` will assert against the localized resource contract to avoid API 26 (`\u0020`) vs API 35 (`\u202F`) ICU whitespace drift (Q8).
- Because `SoundPlayer` loads lazily on the first attendance tap, initializing its monotonic mark via `markNow()` at object load would swallow the first audible feedback; the mark must start `null` and update only when playback is permitted (Q9).
- Mobile `ext4`/`f2fs` filesystems enforce a 255-byte `NAME_MAX` limit per filename component, which long 2-byte-per-character Arabic names can exceed; capping the sanitized name segment at `200` UTF-8 bytes on whole character boundaries prevents `ENAMETOOLONG` without altering normal filenames (Q10).
**Spec updates**: Updated FR-006, FR-011, FR-012, and SC-002; added Q8–Q10 to Open Questions; added three Edge Cases; all Q1–Q10 resolved.
