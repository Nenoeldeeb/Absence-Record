import java.util.Properties
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.inputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.jetbrains.kotlinx.serialization)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "dev.nenoeldeeb.education.absencerecord"
    compileSdk = libs.versions.compileSdk.get().toInt()
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "dev.nenoeldeeb.education.absencerecord"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = libs.versions.appVersionCode.get().toInt()
        versionName = libs.versions.appVersionName.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    androidResources {
        @Suppress("UnstableApiUsage")
        generateLocaleConfig = true
    }

    signingConfigs {
        val props = Properties()
        val localProperties = Path(rootDir.path, "signing.properties")
        if (localProperties.exists()) {
            localProperties.inputStream().use { props.load(it) }
        }
        getByName("debug") {
            storeFile = file(props.getProperty("debug.store.file"))
            storePassword = props.getProperty("debug.store.password")
            keyAlias = props.getProperty("debug.key.alias")
            keyPassword = props.getProperty("debug.key.password")
        }
        create("release") {
            storeFile = file(props.getProperty("release.store.file"))
            storePassword = props.getProperty("release.store.password")
            keyAlias = props.getProperty("release.key.alias")
            keyPassword = props.getProperty("release.key.password")
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            signingConfig = signingConfigs.getByName("debug")
        }

        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            isDefault = true
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        targetCompatibility(libs.versions.jvmTarget.get())
        sourceCompatibility(libs.versions.jvmTarget.get())
    }
    buildFeatures { compose = true }
    lint {
        // `./gradlew check` is the only quality gate in this repo, so lint errors
        // must fail the build. The baseline holds the 12 known errors
        // (LocalContext resource reads, missing Arabic "zero" quantity) so only
        // newly introduced issues break the build; delete app/lint-baseline.xml
        // once they are fixed.
        baseline = file("lint-baseline.xml")
    }
    testOptions { unitTests { all { it.useJUnitPlatform() } } }

    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

ktlint {
    version.set(libs.versions.ktlintEngine.get())
    android.set(true)
    verbose.set(true)
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.HTML)
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.CHECKSTYLE)
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.PLAIN)
    }
    filter {
        exclude { element -> element.file.path.contains("generated/") }
        exclude("**/generated/**")
    }
    kotlinScriptAdditionalPaths { include(fileTree("scripts/")) }
}

dependencies {

    // core library desugaring
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // implementation dependencies (alphabetical)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.jetbrains.kotlinx.coroutines.android)
    implementation(libs.jetbrains.kotlinx.coroutines.core)
    implementation(libs.jetbrains.kotlinx.datetime)
    implementation(libs.jetbrains.kotlinx.io.core)
    implementation(libs.jetbrains.kotlinx.serialization.json)

    // ksp
    ksp(libs.androidx.room.compiler)

    // debug implementations (alphabetical)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // androidTest implementations (alphabetical)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.jetbrains.kotlin.test)
    androidTestImplementation(libs.jetbrains.kotlinx.coroutines.test)
    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.mockk.android)

    // test implementations (alphabetical)
    testImplementation(libs.jetbrains.kotlin.test)
    testImplementation(libs.jetbrains.kotlinx.coroutines.test)
    testImplementation(libs.junit6.jupiter)
    testImplementation(libs.mockk)

    // test runtime-only
    testRuntimeOnly(libs.junit6.launcher)
}

tasks.named("lint").configure {
    dependsOn(tasks.ktlintCheck)
}
tasks.named("clean").configure {
    doLast {
        rootDir
            .listFiles { file ->
                file.isFile && file.name.contains(Regex("hs_err_pid|replay_pid"))
            }
            ?.forEach { it.delete() }
    }
}