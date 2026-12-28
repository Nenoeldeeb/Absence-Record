# Data Model & Value Invariants: Multiplatform-Compatible Standard Library Migration

**Feature**: `009-kotlin-library-migration` | **Date**: 2026-12-27 | **Spec**: [spec.md](./spec.md)

## Persistence & Backup Schema Impact

- **Room Database (`StudentDatabase`)**: **Unchanged** (remains at schema version `4`; zero table, column, DAO, or `TypeConverter` changes; no Room `Migration` required).
- **Backup JSON Format (`ScheduleBackupData` / `StudentExportData`)**: **Unchanged** (remains at `BACKUP_VERSION = 3` with backward-compatible v2 and legacy flat-array import).

---

## Domain & Utility Value Models

### 1. Locale-Invariant Student Sort Key (`domain/services/LessonSlotPlanner.kt`)

| Field / Input | Type | Rule / Invariant |
|---------------|------|------------------|
| `StudentInput.name` | `String` | Arbitrary Unicode student display name (English, Arabic, Turkish, mixed script). |
| `normalizedSortName` | `String` (derived) | `name.lowercase()` (Kotlin common locale-invariant Unicode case folding; never stored). |
| Tie-break comparator | `(nextCommitment, normalizedSortName, id)` | Ascending `nextCommitment` (`Int.MAX_VALUE` if none) → ascending `normalizedSortName` → ascending `id` (FR-001, FR-002). |

---

### 2. Bounded Multiplatform Byte Stream (`data/repositories/StorageRepositoryImpl.kt`)

| Element | Type | Rule / Invariant |
|---------|------|------------------|
| `maxBytes` | `Long` | Defaults to `ImportCaps.MAX_IMPORT_FILE_BYTES` (`33,554,432` bytes = 32 MB). |
| `READ_CHUNK_BYTES` | `Long` | `8,192` bytes per `RawSource.readAtMostTo(buffer, READ_CHUNK_BYTES)` call. |
| `totalBytes` | `Long` | Cumulative raw UTF-8 byte count read so far (measured in bytes, never characters — FR-004). |
| `buffer` | `kotlinx.io.Buffer` | Pooled segment buffer holding at most `maxBytes + READ_CHUNK_BYTES` prior to refusal; decoded via `buffer.readString()` (FR-003). |

**State Transitions (`readTextFromUri`)**:
1. `Opening` → stream is `null` or throws → `Result.failure(StudentError.FileRead)`.
2. `Streaming (totalBytes <= maxBytes)` → EOF (`read == -1L`) → `Decoding` (`buffer.readString()`) → `Result.success(text)`.
3. `Streaming` → `totalBytes > maxBytes` → close stream immediately without decoding → `Result.failure(StudentError.ImportFileTooLarge)`.

**State Transitions (`writeTextToUri`)**:
1. `uri.scheme == "file"` → `uri.path` missing/blank → `Result.failure(StudentError.FileWrite)`; otherwise truncate & write UTF-8 via `SystemFileSystem.sink(Path(path), append = false)` → `Result.success(Unit)`.
2. Other URI schemes (`content://`) → `openOutputStream(uri, "wt")` returns `null` → `Result.failure(StudentError.FileWrite)` (FR-005); otherwise truncate (`O_TRUNC`) and write UTF-8 via `outputStream.asSink()` → `Result.success(Unit)`.

---

### 3. Sanitized Report Cache Path (`data/utils/ReportFileNameSanitizer.kt` & `ReportRepositoryImpl.kt`)

| Element | Type | Rule / Invariant |
|---------|------|------------------|
| `studentName` | `String` | Raw student name (may contain spaces, Arabic letters, `/`, `\`, `..`, emoji, or > 200 UTF-8 bytes). |
| `month` | `kotlinx.datetime.LocalDate` | First day of target report month (ISO string `YYYY-MM-DD`, 10 ASCII bytes). |
| `sanitizedNameSegment` | `String` | 1) Replace `..` tokens and `/`, `\`, `\u0000` with `_` (fallback `"_"` if empty).<br>2) Truncate on whole Unicode code-point boundaries (never splitting a UTF-16 surrogate pair) so `encodeToByteArray().size <= 200` (FR-006). |
| `fileName` | `String` | `"calendar_${sanitizedNameSegment}_$month.png"` — total UTF-8 byte length `<= 224` bytes (`< 255` `NAME_MAX`). |
| `reportPath` | `kotlinx.io.files.Path` | `Path(context.cacheDir.path, "shared_images", fileName)` — guaranteed direct child of `shared_images`. |

**Failure & Cleanup Invariant**:
- If `Bitmap.compress(PNG, 100, sink.asOutputStream())` returns `false` or throws an exception (other than `CancellationException`), `SystemFileSystem.delete(reportPath, mustExist = false)` MUST run before returning `Result.failure(StudentError.ReportGeneration)` (FR-006, FR-008).

---

### 4. Normalized Wall-Clock Display Time (`presentation/utils/TimeFormatter.kt`)

| Element | Type | Rule / Invariant |
|---------|------|------------------|
| `minutes` | `Int` | Any signed integer minute offset (standard `0..1439`, midnight end `1440`, live post-midnight slider preview up to `1770`, or negative values). |
| `normalizedMinutes` | `Int` | `minutes.mod(1440)` — guaranteed in `0..1439` (`1440 → 0`, `1680 → 240`, `-30 → 1410`) (FR-009). |
| `localTime` | `kotlinx.datetime.LocalTime` | `LocalTime(normalizedMinutes / 60, normalizedMinutes % 60)` (`hour` in `0..23`, `minute` in `0..59`). |
| `display12Hour` | `Int` | `if (localTime.hour % 12 == 0) 12 else localTime.hour % 12` (`1..12`). |
| `isAm` | `Boolean` | `localTime.hour < 12` (`00:00`–`11:59` → AM/`ص`; `12:00`–`23:59` → PM/`م`). |

---

### 5. Monotonic Audio Debounce State (`presentation/utils/SoundPlayer.kt`)

| State | Condition | Ringer = Normal | Ringer = Silent / Vibrate |
|-------|-----------|-----------------|---------------------------|
| `Uninitialized` (`lastPlayedMark == null`) | First attendance tap after app launch / lazy load | Play tone; transition to `Armed(timeSource.markNow())` | Do not play; remain `Uninitialized` (`null`) |
| `Armed(mark)` | `mark.elapsedNow() < 150.milliseconds` | Suppress tone (throttled); keep existing `mark` | Suppress tone; keep existing `mark` |
| `Armed(mark)` | `mark.elapsedNow() >= 150.milliseconds` | Play tone; update to `Armed(timeSource.markNow())` | Do not play; keep existing `mark` |
