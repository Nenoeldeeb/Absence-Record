# Contracts: Localization, Multiplatform I/O & Portability Boundaries

**Feature**: `009-kotlin-library-migration` | **Date**: 2026-12-27 | **Spec**: [spec.md](./spec.md)

---

## 1. Localized Wall-Clock Time Resource & Display Contract

### String Resources (`values/strings.xml` and `values-ar/strings.xml`)

| Resource Key | `values/strings.xml` (English) | `values-ar/strings.xml` (Arabic) | Arguments |
|--------------|-------------------------------|----------------------------------|-----------|
| `time_format_24h` | `%1$02d:%2$02d` | `%1$02d:%2$02d` | `%1$d` = `hour` (`0..23`), `%2$d` = `minute` (`0..59`) |
| `time_format_12h` | `%1$d:%2$02d %3$s` | `%1$d:%2$02d %3$s` | `%1$d` = `displayHour` (`1..12`), `%2$d` = `minute` (`0..59`), `%3$s` = localized period marker |
| `time_period_am` | `AM` | `ص` | None |
| `time_period_pm` | `PM` | `م` | None |

### Expected Output Matrix (`TimeFormatter`)

*(Note: Under Arabic locales configured with Eastern Arabic-Indic numerals `ar-u-nu-arab`, Android `Resources.getString` formats `%d` / `%02d` with `٠`–`٩`, e.g., `٩:٠٠ ص`.)*

| Input `minutes` | `normalized` (`mod 1440`) | 24-Hour (`en`) | 12-Hour (`en`) | 12-Hour (`ar`, Western / Eastern digits) |
|-----------------|---------------------------|----------------|----------------|------------------------------------------|
| `-30` | `1410` | `23:30` | `11:30 PM` | `11:30 م` / `١١:٣٠ م` |
| `0` | `0` | `00:00` | `12:00 AM` | `12:00 ص` / `١٢:٠٠ ص` |
| `540` | `540` | `09:00` | `9:00 AM` | `9:00 ص` / `٩:٠٠ ص` |
| `720` | `720` | `12:00` | `12:00 PM` | `12:00 م` / `١٢:٠٠ م` |
| `1380` | `1380` | `23:00` | `11:00 PM` | `11:00 م` / `١١:٠٠ م` |
| `1410` | `1410` | `23:30` | `11:30 PM` | `11:30 م` / `١١:٣٠ م` |
| `1440` | `0` | `00:00` | `12:00 AM` | `12:00 ص` / `١٢:٠٠ ص` |
| `1680` | `240` | `04:00` | `4:00 AM` | `4:00 ص` / `٤:٠٠ ص` |

---

## 2. Repository I/O & Filename Safety Contract

### `StorageRepository` (`domain/repositories/StorageRepository.kt` — signature unchanged)

- `suspend fun readTextFromUri(uriString: String, maxBytes: Long = ImportCaps.MAX_IMPORT_FILE_BYTES): Result<String>`
  - Reads in `8,192`-byte chunks into `kotlinx.io.Buffer`.
  - `totalBytes <= maxBytes` → `Result.success(utf8String)`.
  - `totalBytes > maxBytes` → aborts immediately without decoding → `Result.failure(StudentError.ImportFileTooLarge)`.
  - Null input stream or `IOException`/`SecurityException` → `Result.failure(StudentError.FileRead)`.
  - `CancellationException` → rethrown immediately.
- `suspend fun writeTextToUri(uriString: String, text: String): Result<Unit>`
  - `file://` URI → truncates and writes UTF-8 via `SystemFileSystem.sink(Path(path), append = false)`. Missing/blank `uri.path` or I/O error → `Result.failure(StudentError.FileWrite)`.
  - Non-`file` URI (`content://`) → truncates and writes UTF-8 via `ContentResolver.openOutputStream(uri, "wt")` bridged with `asSink()`. Null stream or I/O error → `Result.failure(StudentError.FileWrite)`.
  - `CancellationException` → rethrown immediately.

### `ReportRepository` (`domain/repositories/ReportRepository.kt` — signature unchanged)

- `suspend fun generateAndSaveReport(studentName: String, month: LocalDate, attendance: List<LocalDate>): Result<String>`
  - Target directory: `Path(context.cacheDir.path, "shared_images")`, created via `SystemFileSystem.createDirectories(cacheDirPath, mustCreate = false)`.
  - Target filename: `ReportFileNameSanitizer.buildReportFileName(studentName, month)`:
    - Normal names unchanged: `("Test Student", 2023-10-01)` → `"calendar_Test Student_2023-10-01.png"`, `("محمد أحمد", 2023-10-01)` → `"calendar_محمد أحمد_2023-10-01.png"`.
    - Path tokens sanitized: `("أحمد / مجموعة ١", 2023-10-01)` → `"calendar_أحمد _ مجموعة ١_2023-10-01.png"`, `("../secret", 2023-10-01)` → `"calendar___secret_2023-10-01.png"`.
    - Overlong multi-byte names capped: sanitized segment UTF-8 bytes `<= 200` on whole Unicode code-point boundaries.
  - Compression failure (`Bitmap.compress(...) == false` or thrown exception): deletes `reportPath` via `SystemFileSystem.delete(reportPath, mustExist = false)` and returns `Result.failure(StudentError.ReportGeneration)`.
  - Success: returns `Result.success("content://dev.nenoeldeeb.education.absencerecord.fileprovider/...")` via the single permitted `java.io.File(reportPath.toString())` conversion passed to `FileProvider.getUriForFile`.

---

## 3. Source-Tree Portability Audit Contract

Upon feature completion, the following machine checks define compliance with `SC-001` and `SC-002`:

1. **Zero `java.*` / `javax.*` in `domain/` and `presentation/`**:
   - `grep -rnE "\b(java|javax)\." app/src/main/java/dev/nenoeldeeb/education/absencerecord/domain app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation` → `0` matches.
2. **Zero `System.currentTimeMillis` in `app/src/main`**:
   - `grep -rn "System\.currentTimeMillis" app/src/main` → `0` matches.
3. **At most 1 isolated `java.io.File` reference across `app/src/main`** (strictly the `FileProvider.getUriForFile` call in `ReportRepositoryImpl.kt`, with `0` `import java.` lines if qualified inline or `1` documented boundary line, and `0` `ByteArrayOutputStream` / `Calendar` / `Locale` usages):
   - `grep -rnE "\b(ByteArrayOutputStream|Calendar|Locale)\b" app/src/main` → `0` matches.
4. **Zero `java.io.File` / `java.util.Calendar` in the 4 migrated `androidTest` files, zero `java.*`/`javax.*` in portable `domain` unit tests (excluding the intentional `@Isolated` JVM host-locale harness `LessonSlotPlannerLocaleTest.kt`), and zero JVM `String.format` in `app/src/test`**:
   - `grep -rnE "\b(java|javax)\." app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/presentation/utils` → `0` matches.
   - `grep -rnE "\b(java|javax)\." --exclude="LessonSlotPlannerLocaleTest.kt" app/src/test/java/dev/nenoeldeeb/education/absencerecord/domain` → `0` matches.
   - `grep -rn "\.format(" app/src/test` → `0` matches.
