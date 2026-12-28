# Quickstart & Validation Guide: Multiplatform-Compatible Standard Library Migration

**Feature**: `009-kotlin-library-migration` | **Date**: 2026-12-27
**References**: [spec.md](./spec.md) · [data-model.md](./data-model.md) · [contracts/localization-and-io-contracts.md](./contracts/localization-and-io-contracts.md)

## 1. Prerequisites

1. Ensure `signing.properties` exists in the repository root (`cp signing.properties.example signing.properties` with valid debug/release keystore paths — required for every Gradle task to configure).
2. For on-device verification (`SC-003`..`SC-005`), prepare two Android emulators or devices: **API 26** (minimum supported SDK) and **API 35+** (modern ICU/ART). Verify connectivity with `adb devices` before running instrumented suites.

---

## 2. Static Portability & File-Size Audit (`SC-001`, `SC-002`, `SC-006`)

Run from the repository root:

```bash
# 1. Verify zero java.*/javax.* references in domain/ and presentation/
grep -rnE "\b(java|javax)\." \
  app/src/main/java/dev/nenoeldeeb/education/absencerecord/domain \
  app/src/main/java/dev/nenoeldeeb/education/absencerecord/presentation

# 2. Verify zero Calendar, Locale, ByteArrayOutputStream, or System.currentTimeMillis in app/src/main
grep -rnE "\b(Calendar|Locale|ByteArrayOutputStream)\b|System\.currentTimeMillis" app/src/main

# 3. Verify java.io.File in app/src/main appears solely at the FileProvider.getUriForFile handoff
grep -rn "File" app/src/main/java/dev/nenoeldeeb/education/absencerecord/data/repositories/

# 4. Verify zero java.*/javax.* in migrated androidTest suites and portable domain unit tests (LessonSlotPlannerLocaleTest is an intentional @Isolated jvmTest harness), and zero .format( in app/src/test
grep -rnE "\b(java|javax)\." \
  app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/data/repositories \
  app/src/androidTest/java/dev/nenoeldeeb/education/absencerecord/presentation/utils
grep -rnE "\b(java|javax)\." --exclude="LessonSlotPlannerLocaleTest.kt" \
  app/src/test/java/dev/nenoeldeeb/education/absencerecord/domain
grep -rn "\.format(" app/src/test

# 5. Verify every Kotlin source and test file is <= 300 lines (Principle V)
find app/src -name "*.kt" -exec wc -l {} + | awk '$2 != "total" && $1 > 300 { print; found=1 } END { exit found }'
```

**Expected outcome**: Commands 1, 2, 4, and 5 produce empty output (exit cleanly); Command 3 shows only the single `FileProvider.getUriForFile` boundary conversion in `ReportRepositoryImpl.kt`.

---

## 3. Formatting, Lint & JVM Unit Tests (`SC-001`, `SC-006`)

```bash
# Format all Kotlin sources first (builds do not auto-format)
./gradlew ktlintFormat

# Run targeted JVM unit tests for migrated components
./gradlew testDebugUnitTest \
  --tests "dev.nenoeldeeb.education.absencerecord.domain.services.LessonSlotPlanner*" \
  --tests "dev.nenoeldeeb.education.absencerecord.data.utils.ReportFileNameSanitizerTest" \
  --tests "dev.nenoeldeeb.education.absencerecord.data.repositories.StorageRepository*" \
  --tests "dev.nenoeldeeb.education.absencerecord.data.repositories.ReportRepository*" \
  --tests "dev.nenoeldeeb.education.absencerecord.data.repositories.DayPlanningPerformanceTest" \
  --tests "dev.nenoeldeeb.education.absencerecord.presentation.utils.TimeFormatter*" \
  --tests "dev.nenoeldeeb.education.absencerecord.presentation.utils.SoundPlayer*"

# Full static & JVM gate (ktlintCheck + Android lint + all unit tests)
./gradlew check
```

**Expected outcome**: `BUILD SUCCESSFUL` with `0` lint regressions (including `MissingTranslation` / `ExtraTranslation` across `values/strings.xml` and `values-ar/strings.xml`) and `0` test failures.

---

## 4. On-Device Instrumented Verification on API 26 & API 35 (`SC-003`..`SC-005`)

> **Important**: AGP 9 rejects `--tests` on `connectedDebugAndroidTest`. Always clear `app/build/outputs/androidTest-results/` before per-class runs, and run the **full** suite on both API 26 and API 35 before completion.

```bash
# Check connected device(s) — a 0-test report means the device dropped
adb devices

# Targeted check during development (clear results dir first)
rm -rf app/build/outputs/androidTest-results/ && \
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class="dev.nenoeldeeb.education.absencerecord.data.repositories.StorageRepositoryImplTest,dev.nenoeldeeb.education.absencerecord.data.repositories.StorageRepositorySizeGuardTest,dev.nenoeldeeb.education.absencerecord.data.repositories.ReportRepositoryImplTest,dev.nenoeldeeb.education.absencerecord.presentation.utils.TimeFormatterTest"

# Full instrumented test suite gate (run once against API 26 and once against API 35)
rm -rf app/build/outputs/androidTest-results/ && ./gradlew connectedDebugAndroidTest
```

**Expected outcome**:
- `StorageRepositorySizeGuardTest` accepts a 1,024-byte payload and immediately rejects a 1,025-byte payload and a 600-character (~1,200-byte) Arabic payload with `StudentError.ImportFileTooLarge`.
- `StorageRepositoryImplTest` verifies UTF-8/Arabic round-trips, `file://` and `content://` overwrite truncation (shorter and empty payloads), and `ParcelFileDescriptor.parseMode("wt")` requesting `MODE_TRUNCATE`.
- `ReportRepositoryImplTest` verifies 1080×1920 PNG creation, overwrite, path-unsafe name sanitization, and `content://...fileprovider` URI generation.
- `TimeFormatterTest` and all 7 schedule/student-detail UI suites pass identically on both API 26 and API 35 across 12h/24h modes and English/Arabic locales.

---

## 5. Manual & TalkBack Spot Check (`Principle VI`)

1. Switch device to **Arabic + 12-hour clock**, open **Schedule** and **Student Detail → Busy → Add busy appointment**:
   - Confirm times display localized `ص`/`م` markers and locale numerals cleanly.
   - Set start time to `10:00 PM`, enable **TalkBack**, focus the **Duration** slider, and drag to `6 h` (post-midnight sum `1,680` min): confirm the dialog does not crash, shows the midnight-crossing validation error, disables Save, and announces the slider's spoken label/state cleanly.
2. Switch device to **24-hour clock** and verify `00:00`–`23:30` rendering.
3. Open **Calendar**, tap a date, and toggle attendance: confirm the very first tap plays the feedback tone immediately when ringer mode is Normal.
