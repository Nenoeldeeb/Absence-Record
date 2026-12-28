# Superspec Code Review Checklist — `009-kotlin-library-migration`

**Date**: 2026-12-27
**Branch**: `009-kotlin-library-migration`
**Protocol**: Built-in Superspec 5-dimension review (Superpowers `requesting-code-review` not installed)
**Status**: All 3 findings fixed and verified across static audit, `./gradlew check` (`693` JVM unit tests), `assembleDebugAndroidTest`, and full `connectedDebugAndroidTest` on both API 26 (`Android_API_26`: `345/345`) and API 35 (`Resizable_API_35`: `345/345`).

---

## Dimension Summary (Post-Fix)

| Dimension | Status | Notes |
|-----------|--------|-------|
| **1. Spec Compliance** | **Pass** | US1 (`LessonSlotPlanner.lowercase()`, portable `LessonSlotPlannerOrderingTest`, `@Isolated` host-locale `LessonSlotPlannerLocaleTest`), US2 (32 MB chunked `Buffer` cap, `"wt"` `content://` truncation, `ReportFileNameSanitizer`, isolated `FileProvider` `java.io.File` bridge), and US3 (`stringResource`-reactive `TimeFormatter`, monotonic `SoundPlayer`, governance docs) match `spec.md`. |
| **2. Edge Case Coverage** | **Pass** | `mod(1440)` negative/`1440`/`1680` wraparound, 12h/24h native numerals, 8 KB pooled-segment 32 MB cap, multi-byte UTF-8 byte counting, 200-byte surrogate-safe filename sanitization, `Bitmap.compress == false` partial-file cleanup, `null` initial `TimeMark`, and `content://` `"wt"` overwrite truncation are covered. |
| **3. Constitution Compliance** | **Pass** | Zero `java.*`/`javax.*` in `domain/`, `presentation/`, migrated `androidTest` suites, and portable `domain` unit tests; sole `java.*` in `app/src/main` is `ReportRepositoryImpl.kt:55`. Max `.kt` file length is `<= 300` lines across `app/src/`. `ktlintCheck` and `lintRelease` pass with `0` errors. |
| **4. Code Quality** | **Pass** | `openOutputStream(uri, "wt")` requests `O_TRUNC` (`MODE_TRUNCATE`) on API 26–37; `TimeFormatter.formatTime` observes Compose `LocalResources`/`LocalConfiguration` via `stringResource(...)`; `LessonSlotPlannerLocaleTest` is `@Isolated`; `CancellationException` propagation is preserved; `compileDebugAndroidTestKotlin` emits zero deprecation warnings on `TimeFormatterTest.kt`. |
| **5. Test Coverage** | **Pass** | `693/693` JVM unit tests pass (`0` failures), `345/345` instrumented tests pass on API 26 (`Android_API_26`, `0` failures, `0` errors, `0` skipped), and `345/345` instrumented tests pass on API 35 (`Resizable_API_35`, `0` failures, `0` errors, `0` skipped). |

---

## Findings & Resolutions

### Critical

#### 1. `ContentResolver.openOutputStream(uri, "w")` did not truncate existing `content://` files on Android 10+ (API 29–37)
- **Status**: **Fixed**
- **Changes**:
  - Updated `StorageRepositoryImpl.kt` (`writeTextToUri` non-`file` branch) from `"w"` to `"wt"` to request `O_TRUNC` (`MODE_TRUNCATE`) on API 29+ as well as API 26–28, with updated FR-005 comment.
  - Updated all 3 `openOutputStream` stubs in `RepositoryIoFailureUnitTest.kt` to `"wt"` and added `verify(exactly = 1) { contentResolver.openOutputStream(uri, "wt") }`.
  - Added `TestFileSystemHelper.toCacheContentUri(subDir, fileName)` via `Uri.Builder` (zero `java.*` imports, matching `res/xml/file_paths.xml`).
  - Added `writeTextToUri_contentUri_truncatesShorterAndEmptyOverwrites` and `openOutputStreamModeWt_requestsTruncateFlagOnDevice` (`ParcelFileDescriptor.parseMode("wt") and MODE_TRUNCATE != 0`) to `StorageRepositoryImplTest.kt`.
  - Aligned `"wt"` documentation across `spec.md` (`FR-005`), `research.md` (`D3`), `data-model.md`, `contracts/localization-and-io-contracts.md`, and `quickstart.md` §4.

### Important

#### 2. `LessonSlotPlannerLocaleTest` imported `java.util.Locale` in `domain` tests without `@Isolated`
- **Status**: **Fixed**
- **Changes**:
  - Annotated `LessonSlotPlannerLocaleTest` with `@org.junit.jupiter.api.parallel.Isolated` and updated its KDoc to document it as the intentional `jvmTest`-only host-locale boundary harness.
  - Added pure `commonTest`-portable test `` `mixed case names tie break case insensitively with id fallback` `` to `LessonSlotPlannerOrderingTest.kt` (zero `java.*` imports).
  - Updated `spec.md` (`US1 Acceptance Scenario 2`), `contracts/localization-and-io-contracts.md` (§3 item 4), and `quickstart.md` (§2 item 4) to enforce zero `java.*`/`javax.*` across portable `domain` unit tests while explicitly excluding `LessonSlotPlannerLocaleTest.kt`.

### Suggestion

#### 3. `@Composable TimeFormatter.formatTime` read `LocalContext.current` resources without observing configuration changes
- **Status**: **Fixed**
- **Changes**:
  - Updated `TimeFormatter.formatTime(minutes: Int, is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current))` to format directly via `stringResource(...)` (subscribing to `LocalResources` / `LocalConfiguration` and keeping source compatibility for all 1-arg call sites).
  - Updated `TimeFormatterTest.kt` to use `androidx.compose.ui.test.junit4.v2.createComposeRule` (no deprecation warning) and added `formatTime_composable_recomposesWhenLocaleResourcesChange`, providing `LocalConfiguration` and `LocalResources` without replacing `LocalContext`.

---

## Verification Evidence (2026-12-27)

- **Static Portability & Line-Cap Audit**:
  - `java.*`/`javax.*` in `domain/` and `presentation/`: `0` matches.
  - `Calendar`/`Locale`/`ByteArrayOutputStream`/`System.currentTimeMillis` code usages in `app/src/main`: `0` matches (only comments/string text referencing the Calendar screen matched the word `Calendar`).
  - `java.*`/`javax.*` in `app/src/main`: `1` match — `ReportRepositoryImpl.kt:55` (`FileProvider.getUriForFile` boundary).
  - `java.*`/`javax.*` in migrated `androidTest` dirs (`data/repositories`, `presentation/utils`): `0` matches.
  - `java.*`/`javax.*` in portable `app/src/test/.../domain` (excluding `LessonSlotPlannerLocaleTest.kt`): `0` matches.
  - `.format(` in `app/src/test`: `0` JVM `String.format` matches (only `TimeFormatter.format(...)` calls in `TimeFormatterUnitTest.kt`).
  - Kotlin files `> 300` lines under `app/src`: `0` (`StorageRepositoryImpl.kt`: 90, `RepositoryIoFailureUnitTest.kt`: 246, `TestFileSystemHelper.kt`: 63, `StorageRepositoryImplTest.kt`: 275, `LessonSlotPlannerLocaleTest.kt`: 106, `LessonSlotPlannerOrderingTest.kt`: 274, `TimeFormatter.kt`: 60, `TimeFormatterTest.kt`: 141).
- **`./gradlew check`**: `BUILD SUCCESSFUL` — `ktlintCheck` clean, `lintRelease` `0 errors, 12 warnings (and 62 warnings filtered by baseline lint-baseline.xml)`, `testDebugUnitTest` `693 tests, 0 failures, 0 skipped`.
- **`./gradlew ktlintFormat && ./gradlew ktlintCheck assembleDebugAndroidTest`**: `BUILD SUCCESSFUL` — all `androidTest` sources (345 methods total including the 3 newly added methods) compile and package cleanly with zero warnings on `TimeFormatterTest.kt`.
- **On-device `connectedDebugAndroidTest` — API 26 (`Android_API_26`)**: **Pass** — `345` tests, `0` failures, `0` errors, `0` skipped (`StorageRepositoryImplTest` `12/12` including `writeTextToUri_contentUri_truncatesShorterAndEmptyOverwrites` and `openOutputStreamModeWt_requestsTruncateFlagOnDevice`; `TimeFormatterTest` `6/6` including `formatTime_composable_recomposesWhenLocaleResourcesChange`).
- **On-device `connectedDebugAndroidTest` — API 35 (`Resizable_API_35`)**: **Pass** — `345` tests, `0` failures, `0` errors, `0` skipped (`StorageRepositoryImplTest` `12/12` including `writeTextToUri_contentUri_truncatesShorterAndEmptyOverwrites` and `openOutputStreamModeWt_requestsTruncateFlagOnDevice`; `TimeFormatterTest` `6/6` including `formatTime_composable_recomposesWhenLocaleResourcesChange`).
