# Foundation Phase 1 — Scaffold & Build Setup — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stand up the light multi-module Android project (`:app`, `:core`, `:design`) so it builds, launches an empty Material 3 screen, and runs a green unit test in every module.

**Architecture:** Three Gradle modules. `:app` (Android application, Compose UI, Hilt host) depends on `:core` and `:design`. `:core` (Android library: domain + Room later) and `:design` (Android library: Compose design system) do not depend on each other or on `:app`. Plugins are applied per-module from a shared version catalog; convention plugins are deferred until module count grows.

**Tech Stack:** Kotlin 2.1.0, AGP 8.7.3, KSP, Jetpack Compose (BOM) + Material 3, Hilt, JUnit4 + Google Truth + Robolectric. Room/Navigation/DataStore/Turbine/MockK/Roborazzi are declared in the catalog now but consumed in later phases.

> **Version note:** the versions below are a known-compatible set as of 2026-01. Run the build; if any fails to resolve or is incompatible, bump it to the latest stable on the library's page. Keep **Kotlin + KSP + the Compose compiler plugin** in lockstep (KSP version = `<kotlin>-<ksp>`, compose-plugin version = Kotlin version).

---

## File Structure

| File | Responsibility |
|---|---|
| `gradle/wrapper/gradle-wrapper.properties` | pin Gradle version |
| `gradle.properties` | JVM args, AndroidX, KSP/Compose flags |
| `gradle/libs.versions.toml` | single source of dependency versions |
| `settings.gradle.kts` | repositories + module includes |
| `build.gradle.kts` (root) | plugin aliases (`apply false`) |
| `core/build.gradle.kts` | `:core` Android library config |
| `design/build.gradle.kts` | `:design` Android library + Compose config |
| `app/build.gradle.kts` | `:app` application + Compose + Hilt config |
| `app/src/main/AndroidManifest.xml` | app manifest (declares `TallyApp`, `MainActivity`) |
| `app/src/main/java/com/tally/app/TallyApp.kt` | `@HiltAndroidApp` Application |
| `app/src/main/java/com/tally/app/MainActivity.kt` | `@AndroidEntryPoint` entry screen |
| `{core,design,app}/src/test/java/.../SmokeTest.kt` | prove each module's unit-test infra runs |

---

## Task 1: Gradle wrapper & properties

**Files:**
- Create: `gradle/wrapper/gradle-wrapper.properties`
- Create: `gradle.properties`

- [ ] **Step 1: Generate the Gradle wrapper**

If `gradle` isn't installed: `brew install gradle`. Then from the repo root:

Run: `gradle wrapper --gradle-version 8.11.1 --distribution-type bin`
Expected: creates `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`.

- [ ] **Step 2: Pin the wrapper distribution**

Confirm `gradle/wrapper/gradle-wrapper.properties` contains:

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 3: Create `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.parallel=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
ksp.incremental=true
```

- [ ] **Step 4: Verify the wrapper runs**

Run: `./gradlew --version`
Expected: prints `Gradle 8.11.1`.

- [ ] **Step 5: Commit**

```bash
git add gradlew gradlew.bat gradle/ gradle.properties
git commit -m "build: add Gradle 8.11.1 wrapper and gradle.properties"
```

---

## Task 2: Version catalog

**Files:**
- Create: `gradle/libs.versions.toml`

- [ ] **Step 1: Write the catalog**

```toml
[versions]
agp = "8.7.3"
kotlin = "2.1.0"
ksp = "2.1.0-1.0.29"
coreKtx = "1.15.0"
activityCompose = "1.9.3"
composeBom = "2024.12.01"
lifecycle = "2.8.7"
hilt = "2.53.1"
hiltNavigationCompose = "1.2.0"
room = "2.6.1"
navigationCompose = "2.8.5"
datastore = "1.1.1"
coroutines = "1.9.0"
junit = "4.13.2"
truth = "1.4.4"
mockk = "1.13.13"
turbine = "1.2.0"
robolectric = "4.14.1"
roborazzi = "1.30.0"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
compose-ui = { group = "androidx.compose.ui", name = "ui" }
compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }
compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltNavigationCompose" }
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
junit = { group = "junit", name = "junit", version.ref = "junit" }
truth = { group = "com.google.truth", name = "truth", version.ref = "truth" }
mockk = { group = "io.mockk", name = "mockk", version.ref = "mockk" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }
robolectric = { group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }
roborazzi = { group = "io.github.takahirom.roborazzi", name = "roborazzi", version.ref = "roborazzi" }
roborazzi-compose = { group = "io.github.takahirom.roborazzi", name = "roborazzi-compose", version.ref = "roborazzi" }
roborazzi-junit = { group = "io.github.takahirom.roborazzi", name = "roborazzi-junit-rule", version.ref = "roborazzi" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
roborazzi = { id = "io.github.takahirom.roborazzi", version.ref = "roborazzi" }
```

- [ ] **Step 2: Commit**

```bash
git add gradle/libs.versions.toml
git commit -m "build: add version catalog"
```

---

## Task 3: settings & root build

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`

- [ ] **Step 1: Write `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "tally"
include(":app", ":core", ":design")
```

- [ ] **Step 2: Write the root `build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.roborazzi) apply false
}
```

- [ ] **Step 3: Commit**

```bash
git add settings.gradle.kts build.gradle.kts
git commit -m "build: add settings and root build script"
```

---

## Task 4: `:core` module

**Files:**
- Create: `core/build.gradle.kts`
- Test: `core/src/test/java/com/tally/core/SmokeTest.kt`

- [ ] **Step 1: Write the failing smoke test**

```kotlin
package com.tally.core

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test fun testInfraWorks() {
        assertThat(2 + 2).isEqualTo(4)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew :core:testDebugUnitTest`
Expected: FAIL — project `:core` has no build script yet (`Project 'core' not found` or no `build.gradle.kts`).

- [ ] **Step 3: Write `core/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.tally.core"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew :core:testDebugUnitTest`
Expected: PASS (`SmokeTest > testInfraWorks PASSED`).

- [ ] **Step 5: Commit**

```bash
git add core/
git commit -m "build: add :core module with passing smoke test"
```

---

## Task 5: `:design` module

**Files:**
- Create: `design/build.gradle.kts`
- Test: `design/src/test/java/com/tally/design/SmokeTest.kt`

- [ ] **Step 1: Write the failing smoke test**

```kotlin
package com.tally.design

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test fun testInfraWorks() {
        assertThat("tally").hasLength(5)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew :design:testDebugUnitTest`
Expected: FAIL — `:design` has no build script yet.

- [ ] **Step 3: Write `design/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.tally.design"
    compileSdk = 35

    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew :design:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add design/
git commit -m "build: add :design module (Compose) with passing smoke test"
```

---

## Task 6: `:app` module + entry point

**Files:**
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/tally/app/TallyApp.kt`
- Create: `app/src/main/java/com/tally/app/MainActivity.kt`
- Test: `app/src/test/java/com/tally/app/SmokeTest.kt`

- [ ] **Step 1: Write the failing smoke test**

```kotlin
package com.tally.app

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test fun testInfraWorks() {
        assertThat(listOf(1, 2, 3)).hasSize(3)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew :app:testDebugUnitTest`
Expected: FAIL — `:app` has no build script yet.

- [ ] **Step 3: Write `app/build.gradle.kts`**

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.tally.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tally"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":design"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
```

- [ ] **Step 4: Create an empty release ProGuard file**

Create `app/proguard-rules.pro` (empty is fine):

```pro
# Keep rules added per-feature as needed.
```

- [ ] **Step 5: Write the manifest**

`app/src/main/AndroidManifest.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:name=".TallyApp"
        android:allowBackup="true"
        android:label="tally"
        android:supportsRtl="true"
        android:theme="@style/Theme.Tally">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.Tally">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 6: Add the bootstrap theme resource**

`app/src/main/res/values/themes.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Tally" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```

> This is only the Android-manifest launch theme. The real Compose `TallyTheme` (M3, schemes) arrives in Phase 2.

- [ ] **Step 7: Write `TallyApp.kt`**

```kotlin
package com.tally.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class TallyApp : Application()
```

- [ ] **Step 8: Write `MainActivity.kt`**

```kotlin
package com.tally.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Placeholder()
                }
            }
        }
    }
}

@Composable
private fun Placeholder() {
    Text(text = "tally", modifier = Modifier.wrapContentSize())
}
```

- [ ] **Step 9: Run the smoke test to verify it passes**

Run: `./gradlew :app:testDebugUnitTest`
Expected: PASS.

- [ ] **Step 10: Commit**

```bash
git add app/
git commit -m "feat: add :app module with Hilt host and Compose entry screen"
```

---

## Task 7: Full build verification

**Files:** none (verification only)

- [ ] **Step 1: Clean build of everything**

Run: `./gradlew clean build`
Expected: `BUILD SUCCESSFUL`. Compiles all 3 modules, runs lint + all unit tests.

- [ ] **Step 2: Assemble the debug APK**

Run: `./gradlew :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`; APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 3: Launch on a device/emulator (manual)**

Run: `./gradlew :app:installDebug` (with an emulator or device connected), then open the **tally** app.
Expected: a blank screen showing the text "tally". No crash (proves Hilt + Compose + the module graph are wired).

- [ ] **Step 4: Confirm all module tests run green**

Run: `./gradlew testDebugUnitTest`
Expected: `:core`, `:design`, `:app` each report their `SmokeTest` PASSED.

- [ ] **Step 5: Final commit**

```bash
git add -A
git commit -m "build: verify Phase 1 scaffold builds, launches, and tests green"
```

---

## Done when

- `./gradlew clean build` is green.
- The app installs and launches to a screen reading "tally" without crashing.
- `:core`, `:design`, `:app` each have a passing `SmokeTest`.
- Branch `feat/foundation` holds the scaffold; ready for Phase 2 (design system).
