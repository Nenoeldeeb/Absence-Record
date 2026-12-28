# Idea Intake: Replace Java libraries with Kotlin equivalents

- **Slug**: kotlin-library-migration
- **Created**: 2026-12-25
- **Source**: pasted text (plus repo pointer: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/**`)
- **Type**: improvement

## Idea (as captured)

> "replace each Java lib in this app with Kotlin equivalent"

## Restated

Identify every library (or JDK API) the Absencerecord app currently relies on that is Java-based, and replace each with a Kotlin-first / Kotlin-native equivalent where one exists.

## Origin & Context

- **Raised by**: project owner (nenoeldeeb) — [NEEDS CLARIFICATION: confirm]
- **Trigger**: [NEEDS CLARIFICATION: motivation not stated — KMP readiness, consistency with the "kotlinx.datetime exclusively" rule in AGENTS.md, smaller APK, dropping desugaring, test-stack modernization?]

### Codebase snapshot (as of commit `7c26522`, recorded for reference — not evaluated)

**Java-authored dependencies declared in the build** (`gradle/libs.versions.toml`, `app/build.gradle.kts`):

| Scope | Library | Notes |
|---|---|---|
| `coreLibraryDesugaring` | `com.android.tools:desugar_jdk_libs` 2.1.5 | Backports `java.*` APIs to API 26 |
| `testImplementation` | `org.junit.jupiter:junit-jupiter` 6.1.3 (+ `junit-platform-launcher`) | JVM unit-test framework (AGENTS.md mandates "JUnit 6 + MockK") |
| `androidTestImplementation` | `junit:junit` 4.13.2 | Instrumented runner dependency |
| `androidTestImplementation` | `androidx.test:runner`, `androidx.test:rules`, `androidx.test.ext:junit`, `androidx.test.espresso:espresso-core` | AndroidX test stack (Java) |
| `ksp` / runtime | `androidx.room:*` 2.8.5 | Room runtime is partially Java; Room 2.7+ ships KMP/Kotlin codegen |

Already Kotlin: Compose, lifecycle-ktx, core-ktx, kotlinx-coroutines, kotlinx-datetime, kotlinx-serialization, MockK, kotlin-test.

**Direct JDK (`java.*`) API usage in source** (3 distinct imports):

- `java.io.File` — `data/repositories/StorageRepositoryImpl.kt`, `data/repositories/ReportRepositoryImpl.kt` + their tests (`StorageRepositoryImplTest`, `StorageRepositorySizeGuardTest`, `ReportRepositoryImplTest`)
- `java.util.Calendar` — `presentation/utils/TimeFormatter.kt` (+ `TimeFormatterTest`)
- `java.util.Locale` — `domain/services/LessonSlotPlanner.kt`

## Clarifications (2026-12-25, from project owner)

- **Scope of "Java lib"**: direct `java.*` imports in source code (`java.io.File`, `java.util.Calendar`, `java.util.Locale`) — not Gradle dependencies.
- **Test libraries**: excluded (JUnit 6/4, AndroidX Test, Espresso stay as-is).
- **Goal**: replacements MUST be Kotlin Multiplatform-compatible, not merely Kotlin-idiomatic.

## First-Glance Unknowns

- [NEEDS CLARIFICATION: Scope of "Java lib" — Gradle dependencies written in Java, direct `java.*` JDK API imports in source, or both?]
- [NEEDS CLARIFICATION: Do test dependencies count (JUnit 6/4, AndroidX Test, Espresso)? Replacing JUnit 6 contradicts the current AGENTS.md testing standard.]
- [NEEDS CLARIFICATION: Are Android framework / AndroidX libraries with Java internals (Room runtime, androidx.test) in scope, or only third-party libraries with no Kotlin-first API?]
- [NEEDS CLARIFICATION: What is the goal — is a Kotlin equivalent required to be KMP-compatible (e.g. `kotlinx-io`/Okio for `File`), or just Kotlin-idiomatic?]
- [NEEDS CLARIFICATION: Is removing `coreLibraryDesugaring` an explicit objective, and what currently depends on it?]
- [NEEDS CLARIFICATION: Where no mature Kotlin equivalent exists, should the library stay, be wrapped, or be dropped?]
- [NEEDS CLARIFICATION: Acceptable risk to on-device test infrastructure (API 26 + API 35 runs) and to the Room migration test suite?]
