# Phase 0 Research: Multiplatform-Compatible Standard Library Migration

**Feature**: `009-kotlin-library-migration` | **Date**: 2026-12-27 | **Spec**: [spec.md](./spec.md)

All technical choices and carried-forward questions (`Q1`–`Q10` in [spec.md](./spec.md)) are resolved below. Zero `NEEDS CLARIFICATION` items remain.

---

## D1 — Locale-Invariant Case Folding in `domain/`

- **Decision**: Replace `import java.util.Locale` and `.lowercase(Locale.ROOT)` in `domain/services/LessonSlotPlanner.kt` with Kotlin's common standard library no-argument `String.lowercase()`.
- **Rationale**:
  - Since Kotlin 1.5 (project uses Kotlin `2.4.21`), no-argument `String.lowercase()` in `kotlin.text` is part of `kotlin-stdlib` common across all Kotlin Multiplatform targets (JVM, Android, Native, JS, Wasm) and is guaranteed to perform locale-invariant Unicode case mapping (compiling directly to `toLowerCase(Locale.ROOT)` on JVM).
  - Removes the **only** `java.*` import in the entire `domain/` package (53 of 54 external imports in `domain/` are already `kotlinx.*` / `kotlin.*`), achieving 100% KMP-common purity in `domain/` with zero new dependencies and identical Turkish (`I`/`İ`/`ı`/`i`), English, and Arabic sorting behavior.
- **Alternatives considered**:
  - *Custom ASCII-only `lowercase` helper*: Rejected — fails to case-fold non-ASCII Latin/Cyrillic/Greek student names consistently with Unicode rules.
  - *Third-party KMP ICU collation library*: Rejected — unnecessary dependency weight; FR-002 requires deterministic locale-invariant alphabetical tie-breaking, which `String.lowercase()` provides natively.

---

## D2 — Multiplatform I/O Library Selection & Governance

- **Decision**: Add JetBrains' official `org.jetbrains.kotlinx:kotlinx-io-core` (version `0.9.3`) to `gradle/libs.versions.toml` and `app/build.gradle.kts`, and record the addition in `.specify/memory/constitution.md`, `AGENTS.md`, and `README.md` per Constitution Governance.
- **Rationale**:
  - Official JetBrains multiplatform library matching the project's existing `kotlinx-coroutines`, `kotlinx-datetime`, and `kotlinx-serialization-json` stack.
  - Supports Android `minSdk 21+` (project `minSdk = 26`), providing `Buffer`, `RawSource`/`Source`, `RawSink`/`Sink`, `kotlinx.io.files.Path`, `SystemFileSystem`, and JVM stream bridges (`InputStream.asSource()`, `OutputStream.asSink()`, `Sink.asOutputStream()`).
- **Alternatives considered**:
  - *Square Okio (`com.squareup.okio:okio`)*: Rejected — introduces a non-JetBrains third-party dependency when the official `kotlinx-io` library already covers every required stream, buffer, and filesystem operation.
  - *Keep `java.io.File` and `java.io.ByteArrayOutputStream` (Assessment Option A)*: Rejected by project owner during `/speckit-assess-shape` in favor of Option B (`decision.md`).

---

## D3 — Streaming 32 MB Size-Guarded Backup Reads & Truncating Writes

- **Decision**:
  - **Read path (`StorageRepositoryImpl.readTextFromUri`)**: Wrap `ContentResolver.openInputStream(uri)` via `inputStream.asSource()` (`RawSource`) inside `.use`, read chunks of `READ_CHUNK_BYTES` (`8,192` bytes) directly into a `kotlinx.io.Buffer` via `rawSource.readAtMostTo(buffer, READ_CHUNK_BYTES.toLong())`, accumulate `totalBytes`, bail immediately with `Result.failure(StudentError.ImportFileTooLarge)` the instant `totalBytes > maxBytes`, and decode UTF-8 directly from pooled segments via `buffer.readString()`.
  - **Write path (`StorageRepositoryImpl.writeTextToUri`)**:
    - For `uri.scheme == "file"`: validate `uri.path` is non-null/non-blank (else `StudentError.FileWrite`), construct `kotlinx.io.files.Path(path)`, and write via `SystemFileSystem.sink(path, append = false).buffered().use { it.writeString(text) }` (truncating existing content cleanly).
    - For `content://` and other schemes: require a non-null stream from `context.contentResolver.openOutputStream(uri, "wt")` — requesting `O_TRUNC` (`MODE_TRUNCATE`) so shorter overwrites truncate on Android 10+ (API 29+) as well as API 26–28, and returning `Result.failure(StudentError.FileWrite)` if `null` (`Q5` / `FR-005`) — and write via `outputStream.asSink().buffered().use { it.writeString(text) }`.
- **Rationale**:
  - `Buffer.readString()` decodes UTF-8 while consuming and recycling 8 KB buffer segments in place, avoiding `ByteArrayOutputStream.toByteArray()`'s extra full-size contiguous byte-array copy at the 32 MB limit (`Q7` / `FR-003`).
  - Eliminates both `import java.io.File` and the inline `java.io.ByteArrayOutputStream()` from `StorageRepositoryImpl.kt`, and closes the silent-success bug when `openOutputStream` returns `null`.
- **Alternatives considered**:
  - *`source.buffered().readByteArray()`*: Rejected — reads the entire stream into memory before size checking, violating FR-003 / FR-063.
  - *Always using `ContentResolver.openOutputStream` even for `file://` URIs*: Rejected — `SystemFileSystem.sink(Path, append = false)` directly exercises multiplatform file I/O for local file URIs and guarantees truncation across all Android API levels (API 26–37).

---

## D4 — Report PNG Caching, Path-Safe 200-Byte Filename Sanitization & Single OS `FileProvider` Bridge

- **Decision**:
  - Extract a pure, multiplatform-compatible helper `ReportFileNameSanitizer` in `data/utils/ReportFileNameSanitizer.kt` that builds `"calendar_${sanitizedSegment}_$month.png"`:
    1. Replace `..` sequences and any `/`, `\`, or `\u0000` characters in `studentName` with `_` (`Q6` / `FR-006`). If the resulting segment is empty, fall back to `"_"`.
    2. Cap the sanitized student-name segment at `200` UTF-8 bytes (`MAX_NAME_UTF8_BYTES = 200`) on whole Unicode code-point boundaries (never splitting a 2-, 3-, or 4-byte UTF-8 sequence / UTF-16 surrogate pair) so the full filename (`"calendar_"` 9 B + `<= 200` B + `"_YYYY-MM-DD.png"` ~15 B ≤ 224 B) stays safely below the 255-byte `ext4`/`f2fs` `NAME_MAX` ceiling (`Q10` / `FR-006`).
  - In `ReportRepositoryImpl.generateAndSaveReport`:
    1. Build `cacheDirPath = Path(context.cacheDir.path, "shared_images")` and call `SystemFileSystem.createDirectories(cacheDirPath, mustCreate = false)`.
    2. Build `reportPath = Path(cacheDirPath, fileName)` and compress via `SystemFileSystem.sink(reportPath, append = false).buffered().use { sink -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, sink.asOutputStream()) }`.
    3. If `compress` returns `false` (or throws), delete any incomplete file via `SystemFileSystem.delete(reportPath, mustExist = false)` and return `Result.failure(StudentError.ReportGeneration)` (`Q5` / `FR-006`).
    4. Confine the **sole** platform file reference in `app/src/main` to the `FileProvider.getUriForFile(context, authority, java.io.File(reportPath.toString()))` call (`Q2` / `FR-007`), because `androidx.core.content.FileProvider` offers no `Path` or `String` overload.
- **Rationale**:
  - Isolating `ReportFileNameSanitizer` keeps `ReportRepositoryImpl.kt` well under 80 lines and enables fast, exhaustive JVM JUnit 6 unit tests for path traversal, Arabic 2-byte characters, and 4-byte emoji surrogate boundaries.
  - Confining `java.io.File` to the single `FileProvider.getUriForFile` argument avoids the scope blowout of re-implementing AndroidX `FileProvider` (`concept.md` Out of Scope).
- **Alternatives considered**:
  - *Custom `ContentProvider` serving `kotlinx.io.files.Path`*: Rejected — high security/URI-permission surface area and explicitly excluded in `concept.md` and `spec.md`.
  - *Hashing student names into ASCII hex*: Rejected in `Q6`/`Q10` — destroys human-readable shared attachment filenames (`calendar_محمد أحمد_2023-10-01.png`) and breaks existing `ReportRepositoryImplTest` expectations.

---

## D5 — Localized Wall-Clock Time Formatting Without `java.util.Calendar`

- **Decision**:
  - Remove `java.util.Calendar` and `DateFormat.getTimeFormat(context).format(calendar.time)` from `presentation/utils/TimeFormatter.kt`.
  - Normalize any `minutes: Int` input via Kotlin's floor-modulo `val normalized = minutes.mod(MINUTES_PER_DAY)` (`MINUTES_PER_DAY = 1440`) into `0..1439`, then construct `val time = LocalTime(normalized / 60, normalized % 60)` (`kotlinx.datetime.LocalTime`) (`Q4` / `FR-009`).
  - Check device 12/24-hour preference with `android.text.format.DateFormat.is24HourFormat(context)`:
    - **24-hour mode**: `context.getString(R.string.time_format_24h, time.hour, time.minute)` where `time_format_24h` is `"%1$02d:%2$02d"` in both `values/strings.xml` and `values-ar/strings.xml`.
    - **12-hour mode**: compute `displayHour = if (time.hour % 12 == 0) 12 else time.hour % 12` and `period = context.getString(if (time.hour < 12) R.string.time_period_am else R.string.time_period_pm)` (`"AM"`/`"PM"` in `values/strings.xml`, `"ص"`/`"م"` in `values-ar/strings.xml`), formatted via `context.getString(R.string.time_format_12h, displayHour, time.minute, period)` (`"%1$d:%2$02d %3$s"`).
  - Expose a pure `internal fun formatNormalized(...)` or `is24Hour: Boolean` overload on `TimeFormatter` so 12-hour, 24-hour, negative, `1440`, and `1680` cases can be unit-tested deterministically on the JVM as well as on device.
- **Rationale**:
  - Passing integer `hour` and `minute` arguments to `context.getString(...)` delegates numeral formatting to `String.format(currentLocale, ...)` inside Android's `Resources`, rendering Eastern Arabic-Indic digits (`٩:٠٠ ص`) when the active Arabic locale uses `arab` digits and Western digits (`9:00 AM`) in English — matching `DateFormatter.kt`'s `UiText.StringResource` pattern (`Q7` / `FR-010`).
  - Eliminates both `java.util.Calendar` and the API 26 (`\u0020`) vs API 35 (`\u202F`) ICU whitespace inconsistency in `java.text.DateFormat`.
- **Alternatives considered**:
  - *`kotlinx.datetime.LocalTime.Format` string interpolation*: Rejected in `Q7` — always emits ASCII digits `0–9`, losing locale-native Arabic-Indic numeral support.
  - *Clamping or rejecting `minutes > 1440`*: Rejected in `Q4` — `BusyAppointmentDialog.kt:124` passes post-midnight sums (`startMinutes + effectiveDuration`, up to `1770`) unconditionally for TalkBack `stateDescription`; floor-mod `1440` prevents crashes.

---

## D6 — Monotonic Audio Debounce Timing in `SoundPlayer`

- **Decision**:
  - Replace `System.currentTimeMillis()` and `lastPlayedTimestampMs: Long = 0L` in `presentation/utils/SoundPlayer.kt` with `kotlin.time.TimeSource` (defaulting to `TimeSource.Monotonic`, with an `internal` throttling helper or `TimeSource` hook for deterministic JVM unit testing via `kotlin.time.TestTimeSource`) and `@Volatile private var lastPlayedMark: TimeMark? = null` (`kotlin.time.Duration.Companion.milliseconds`, `MIN_INTERVAL = 150.milliseconds`).
  - When `lastPlayedMark` is `null` (first tap after lazy singleton initialization) or `mark.elapsedNow() >= MIN_INTERVAL`, check ringer mode and update `lastPlayedMark = timeSource.markNow()` **only** when playback is permitted (`Q9` / `FR-011`).
- **Rationale**:
  - Monotonic `TimeMark` is immune to NTP/manual backward wall-clock jumps (`FR-011`), is part of Kotlin common `kotlin.time`, and starting at `null` ensures lazy class loading on the user's first attendance tap never swallows the first tone.
- **Alternatives considered**:
  - *`kotlin.time.Clock.System.now()`*: Rejected — still a wall clock subject to NTP/manual clock shifts.
  - *Initializing `lastPlayedMark = TimeSource.Monotonic.markNow()` at object load*: Rejected in `Q9` — swallows the first sound when `object SoundPlayer` initializes on that very tap.

---

## D7 — Multiplatform String Formatting in Unit Tests & `java.*`-Free `androidTest` Suites

- **Decision**:
  - **JVM unit tests (`app/src/test`)**:
    - `LessonSlotPlannerOrderingTest.kt:217`: replace `"P%02d".format(it)` with `"P${it.toString().padStart(2, '0')}"`.
    - `DayPlanningPerformanceTest.kt:94`: replace `"%.1f".format(medianMs)` with a pure 3-line multiplatform helper formatting to 1 decimal place via `(ms * 10.0).roundToLong()` (`"${tenths / 10}.${tenths % 10}"`).
  - **On-device tests (`app/src/androidTest`)**:
    - Extract a small shared `androidTest` helper `TestFileSystemHelper.kt` (`app/src/androidTest/.../data/repositories/TestFileSystemHelper.kt`) wrapping `SystemFileSystem` recursive directory deletion, text read/write, byte-size inspection (`SystemFileSystem.metadataOrNull(path)?.size`), and `"file://$path".toUri()` construction so `StorageRepositoryImplTest.kt` (`250` lines), `StorageRepositorySizeGuardTest.kt` (`122` lines), and `ReportRepositoryImplTest.kt` (`249` lines) drop `import java.io.File` **and** shrink in line count well below the 300-line cap (`Q8` / `FR-012`, `FR-013`).
    - Rewrite `TimeFormatterTest.kt` without `java.util.Calendar`, testing `TimeFormatter.format` across 12h/24h modes, English and Arabic locale configurations (`context.createConfigurationContext`), and boundary/overflow inputs (`-30`, `0`, `540`, `720`, `1380`, `1410`, `1440`, `1680`).
- **Rationale**:
  - Keeps all test frameworks untouched (JUnit 6 + MockK on JVM; AndroidJUnit4 on device) while removing every `java.*` import and JVM-only `String.format` call across both `test/` and the 4 affected `androidTest/` suites, and prevents `StorageRepositoryImplTest` (`250` lines) and `ReportRepositoryImplTest` (`249` lines) from breaching the 300-line limit when new failure/sanitization tests are added.
- **Alternatives considered**:
  - *Leaving `java.io.File` in `androidTest` fixtures*: Rejected by project owner in `Q8`.

---

## D8 — Retaining `coreLibraryDesugaring` (`desugar_jdk_libs`)

- **Decision**: Retain `isCoreLibraryDesugaringEnabled = true` and `coreLibraryDesugaring(libs.desugar.jdk.libs)` (`2.1.5`) in `app/build.gradle.kts`.
- **Rationale**:
  - On Android (`minSdk = 26`), `kotlinx-datetime:0.8.0` compiles against and delegates internally to `java.time.*` classes whose post-API-26 backports and bug fixes come from `desugar_jdk_libs`. Removing desugaring is an explicit Non-Goal in `problem.md`, `decision.md`, and `spec.md` Assumptions.
- **Alternatives considered**:
  - *Dropping `desugar_jdk_libs`*: Rejected — risks `NoSuchMethodError` / `NoClassDefFoundError` inside `kotlinx-datetime` on API 26 devices.
