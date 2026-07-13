# Android App Shell — Auth + Natural-Language Logging Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the first Android UI slice — a Kotlin/Jetpack Compose app that silently authenticates (no login screen), lets the user type a natural-language workout/meal entry, sends it to the already-deployed `parse-log` Edge Function, and shows the structured result for review, with confirm/discard actions and no persistence yet.

**Architecture:** A new `android/` Gradle project using `supabase-kt` for session management and Edge Function invocation. Pure logic (session bootstrap, API request/response mapping, uncertain-field highlighting, screen view models) is split into small, JVM-testable classes; real Android/network adapters are thin and verified by compilation + manual device testing. Navigation is a 3-route Compose `NavHost` (Splash → Log Entry → Result) built once in Task 7 and filled in incrementally.

**Tech Stack:** Kotlin 2.3.21, Jetpack Compose (BOM 2026.06.00), AGP 9.2.0, Gradle 9.4.1, `supabase-kt` 3.6.0 (`auth-kt`, `functions-kt`), Ktor client (Android engine) 3.4.0, kotlinx.serialization 1.11.0, JUnit4 + kotlinx-coroutines-test for unit tests.

## Global Constraints

- Package/applicationId: `com.asmitghosh.gym`. `minSdk = 26`, `compileSdk = targetSdk = 37` (Android 17 / API 37, stable since 2026-06-16 — `androidx.core:core-ktx:1.19.0` requires compiling against API 37+, discovered when Task 1's build failed against API 36).
- No login screen. On launch, the app silently signs in using credentials read from a gitignored `android/local.properties` file (surfaced via `BuildConfig`) only if no session is already persisted.
- Session storage uses `supabase-kt`'s default Android session persistence (app-private `SharedPreferences`, unencrypted) — this is deliberate, not a gap: the OS app sandbox is the trust boundary on this personal, non-shared device, and `EncryptedSharedPreferences` is deprecated as of 2026 with no drop-in encrypted replacement in `supabase-kt`.
- The result-review screen is view-only. Fields with `confidence: "uncertain"` are visually flagged. **Discard** returns to the log entry screen with the raw text preserved. **Confirm** shows a success indicator and does **not** write to the database — persistence is a separate, later slice.
- A failed or errored `parse-log` call shows an inline, non-blocking, retryable error. The raw text the user typed is never cleared on failure.
- Pure logic (no Android framework dependency) is unit tested with JUnit4 + kotlinx-coroutines-test, TDD-style. Screens are verified manually on a physical device via USB (no Compose UI test framework in this slice, per the approved spec).
- Source root for the app module: `android/app/src/main/kotlin/com/asmitghosh/gym/`; tests: `android/app/src/test/kotlin/com/asmitghosh/gym/`.

---

### Task 1: Bootstrap the Gradle project skeleton

**Files:**
- Create: `android/settings.gradle.kts`
- Create: `android/build.gradle.kts`
- Create: `android/gradle.properties`
- Create: `android/app/build.gradle.kts`
- Create: `android/app/src/main/AndroidManifest.xml`
- Create: `android/app/src/main/res/values/strings.xml`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/ui/theme/GymTheme.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`
- Create: `android/gradlew`, `android/gradlew.bat`, `android/gradle/wrapper/gradle-wrapper.properties`, `android/gradle/wrapper/gradle-wrapper.jar` (generated, not hand-written)
- Modify: `.gitignore`

**Interfaces:**
- Produces: a buildable, installable empty Compose app (`MainActivity`, `GymTheme`) — the foundation every later task builds on. Package root `com.asmitghosh.gym` is relied on by every subsequent task.

- [ ] **Step 1: Create the root Gradle files**

Create `android/settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        google()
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

rootProject.name = "gym-android"
include(":app")
```

Create `android/build.gradle.kts`:

```kotlin
plugins {
    id("com.android.application") version "9.2.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.21" apply false
}
```

Note: AGP 9.x has built-in Kotlin support, so `org.jetbrains.kotlin.android` is no longer applied —
only `org.jetbrains.kotlin.plugin.compose` and `org.jetbrains.kotlin.plugin.serialization` remain as
separate plugins, both version-pinned to match the Kotlin version AGP 9.2.0 bundles (2.3.21).

Create `android/gradle.properties`:

```
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
```

- [ ] **Step 2: Create the app module build file**

Create `android/app/build.gradle.kts`:

```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.asmitghosh.gym"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.asmitghosh.gym"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.activity:activity-compose:1.13.0")

    testImplementation("junit:junit:4.13.2")
}
```

- [ ] **Step 3: Create the Android manifest and app resources**

Create `android/app/src/main/AndroidManifest.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />

    <application
        android:allowBackup="true"
        android:label="@string/app_name"
        android:theme="@android:style/Theme.Material.Light.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
```

Create `android/app/src/main/res/values/strings.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Gym</string>
</resources>
```

- [ ] **Step 4: Create the theme and MainActivity**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/ui/theme/GymTheme.kt`:

```kotlin
package com.asmitghosh.gym.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

@Composable
fun GymTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colorScheme, content = content)
}
```

Create `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`:

```kotlin
package com.asmitghosh.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.asmitghosh.gym.ui.theme.GymTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GymTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    PlaceholderScreen()
                }
            }
        }
    }
}

@Composable
private fun PlaceholderScreen() {
    Box {
        Text("Gym app shell")
    }
}
```

- [ ] **Step 5: Generate the Gradle wrapper**

No system-wide Gradle is installed, so bootstrap one temporarily to generate the wrapper:

```bash
cd /Users/asmitghosh/Desktop/gym
curl -sL -o /tmp/gradle-9.4.1-bin.zip https://services.gradle.org/distributions/gradle-9.4.1-bin.zip
unzip -q -o /tmp/gradle-9.4.1-bin.zip -d /tmp
cd android
/tmp/gradle-9.4.1/bin/gradle wrapper --gradle-version 9.4.1 --distribution-type bin
cd ..
rm -rf /tmp/gradle-9.4.1 /tmp/gradle-9.4.1-bin.zip
```

Expected: `android/gradlew`, `android/gradlew.bat`, `android/gradle/wrapper/gradle-wrapper.jar`, and `android/gradle/wrapper/gradle-wrapper.properties` now exist.

- [ ] **Step 5b: Ensure the API 37 platform is installed**

`androidx.core:core-ktx:1.19.0` (Task 1's own dependency) requires compiling against API 37+. Check
whether it's already installed, and install it if not:

```bash
~/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager --list_installed | grep "platforms;android-37"
```

If nothing prints, install it:

```bash
yes | ~/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager "platforms;android-37.1"
```

- [ ] **Step 6: Build**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew assembleDebug
```

Expected: `BUILD SUCCESSFUL` (first run downloads AGP/Kotlin/Compose dependencies and may take several minutes).

- [ ] **Step 7: Update .gitignore and commit**

Add to the root `.gitignore`:

```
android/.gradle/
android/build/
android/app/build/
android/.idea/
android/local.properties
android/.cxx/
android/*.iml
android/app/*.iml
```

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/settings.gradle.kts android/build.gradle.kts android/gradle.properties \
  android/app/build.gradle.kts android/app/src android/gradlew android/gradlew.bat \
  android/gradle/wrapper/gradle-wrapper.properties android/gradle/wrapper/gradle-wrapper.jar \
  .gitignore
git commit -m "feat: bootstrap Android Gradle project skeleton"
```

---

### Task 2: Local secrets → BuildConfig

**Files:**
- Modify: `android/app/build.gradle.kts`
- Create: `android/local.properties.example`

**Interfaces:**
- Consumes: nothing new.
- Produces: `BuildConfig.SUPABASE_URL`, `BuildConfig.SUPABASE_ANON_KEY`, `BuildConfig.SUPABASE_EMAIL`, `BuildConfig.SUPABASE_PASSWORD` (all `String`) — used by Task 3 (`SupabaseClientProvider`) and Task 7 (`MainActivity`'s credential wiring).

- [ ] **Step 1: Wire local.properties into BuildConfig**

In `android/app/build.gradle.kts`, add imports at the top:

```kotlin
import java.io.FileInputStream
import java.util.Properties
```

Add `buildConfig = true` to the existing `buildFeatures` block:

```kotlin
    buildFeatures {
        compose = true
        buildConfig = true
    }
```

Add this above `defaultConfig` inside the `android { }` block:

```kotlin
    val localProperties = Properties().apply {
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            load(FileInputStream(localPropertiesFile))
        }
    }
```

Add these lines inside `defaultConfig { }`, after `versionName`:

```kotlin
        buildConfigField("String", "SUPABASE_URL", "\"${localProperties.getProperty("SUPABASE_URL", "")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProperties.getProperty("SUPABASE_ANON_KEY", "")}\"")
        buildConfigField("String", "SUPABASE_EMAIL", "\"${localProperties.getProperty("SUPABASE_EMAIL", "")}\"")
        buildConfigField("String", "SUPABASE_PASSWORD", "\"${localProperties.getProperty("SUPABASE_PASSWORD", "")}\"")
```

- [ ] **Step 2: Create the committed template**

Create `android/local.properties.example`:

```
# Copy to android/local.properties (gitignored) and fill in real values.
# sdk.dir is normally added automatically by Android Studio; leave it if present.

SUPABASE_URL=https://your-project-ref.supabase.co
SUPABASE_ANON_KEY=your-anon-key
SUPABASE_EMAIL=your-account-email
SUPABASE_PASSWORD=your-account-password
```

- [ ] **Step 3: Fill in your real local.properties**

This is a manual, one-time step outside of code: copy `android/local.properties.example` to `android/local.properties` (already gitignored from Task 1) and fill in the real Supabase project URL, anon key, and the email/password of the account already created in the live project (`dumitmwscpufaywftrxd`).

- [ ] **Step 4: Verify BuildConfig generation**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew assembleDebug
find app/build -name "BuildConfig.java" -exec cat {} \;
```

Expected: `BUILD SUCCESSFUL`, and the printed file declares `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_EMAIL`, `SUPABASE_PASSWORD` as `String` fields.

- [ ] **Step 5: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/build.gradle.kts android/local.properties.example
git commit -m "feat: wire local.properties secrets into BuildConfig"
```

---

### Task 3: supabase-kt dependencies + client provider

**Files:**
- Modify: `android/app/build.gradle.kts`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/data/SupabaseClientProvider.kt`

**Interfaces:**
- Consumes: `BuildConfig.SUPABASE_URL`, `BuildConfig.SUPABASE_ANON_KEY` (Task 2).
- Produces: `SupabaseClientProvider.client: SupabaseClient` (with `Auth` and `Functions` plugins installed) — used by Task 5 (`SupabaseAuthGateway`) and Task 9 (`SupabaseParseLogService`).

- [ ] **Step 1: Add dependencies**

In `android/app/build.gradle.kts`, add `id("org.jetbrains.kotlin.plugin.serialization")` to the `plugins { }` block:

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
```

Add to the `dependencies { }` block:

```kotlin
    implementation(platform("io.github.jan-tennert.supabase:bom:3.6.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:functions-kt")
    implementation("io.ktor:ktor-client-android:3.4.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
```

- [ ] **Step 2: Create the client provider**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/data/SupabaseClientProvider.kt`:

```kotlin
package com.asmitghosh.gym.data

import com.asmitghosh.gym.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions

object SupabaseClientProvider {

    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = BuildConfig.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
        ) {
            install(Auth)
            install(Functions)
        }
    }
}
```

- [ ] **Step 3: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/build.gradle.kts android/app/src/main/kotlin/com/asmitghosh/gym/data/SupabaseClientProvider.kt
git commit -m "feat: add supabase-kt client provider"
```

---

### Task 4: Session bootstrap logic (TDD)

**Files:**
- Modify: `android/app/build.gradle.kts`
- Create: `android/app/src/test/kotlin/com/asmitghosh/gym/auth/SessionBootstrapperTest.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/auth/AuthGateway.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SessionBootstrapper.kt`

**Interfaces:**
- Consumes: nothing new.
- Produces: `AuthGateway` interface (`awaitInitialization()`, `hasValidSession(): Boolean`, `signInWithPassword(email, password)`), `AccountCredentials(email, password)`, `BootstrapResult` (`Ready` / `Failed(message)`), `SessionBootstrapper(authGateway, credentials).ensureSession(): BootstrapResult` — used by Task 5 (`SupabaseAuthGateway` implements `AuthGateway`) and Task 6 (`BootstrapViewModel` consumes `SessionBootstrapper`).

- [ ] **Step 1: Add the coroutines test dependency**

Add to `android/app/build.gradle.kts`'s `dependencies { }`:

```kotlin
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
```

- [ ] **Step 2: Write the failing test**

Create `android/app/src/test/kotlin/com/asmitghosh/gym/auth/SessionBootstrapperTest.kt`:

```kotlin
package com.asmitghosh.gym.auth

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAuthGateway(
    private var sessionExists: Boolean,
    private val signInShouldFail: Boolean = false,
) : AuthGateway {
    var awaitInitializationCalled = false
        private set
    var signInCalledWith: Pair<String, String>? = null
        private set

    override suspend fun awaitInitialization() {
        awaitInitializationCalled = true
    }

    override suspend fun hasValidSession(): Boolean = sessionExists

    override suspend fun signInWithPassword(email: String, password: String) {
        if (signInShouldFail) throw IllegalStateException("invalid credentials")
        signInCalledWith = email to password
        sessionExists = true
    }
}

class SessionBootstrapperTest {

    @Test
    fun `does not sign in when a session already exists`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = true)
        val bootstrapper = SessionBootstrapper(gateway, AccountCredentials("a@b.com", "pw"))

        val result = bootstrapper.ensureSession()

        assertEquals(BootstrapResult.Ready, result)
        assertTrue(gateway.awaitInitializationCalled)
        assertEquals(null, gateway.signInCalledWith)
    }

    @Test
    fun `signs in with stored credentials when no session exists`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = false)
        val bootstrapper = SessionBootstrapper(gateway, AccountCredentials("a@b.com", "pw"))

        val result = bootstrapper.ensureSession()

        assertEquals(BootstrapResult.Ready, result)
        assertEquals("a@b.com" to "pw", gateway.signInCalledWith)
    }

    @Test
    fun `returns Failed when sign-in throws`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = false, signInShouldFail = true)
        val bootstrapper = SessionBootstrapper(gateway, AccountCredentials("a@b.com", "pw"))

        val result = bootstrapper.ensureSession()

        assertTrue(result is BootstrapResult.Failed)
        assertEquals("invalid credentials", (result as BootstrapResult.Failed).message)
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.auth.SessionBootstrapperTest"
```

Expected: FAIL — `AuthGateway`/`SessionBootstrapper`/`AccountCredentials`/`BootstrapResult` are unresolved references.

- [ ] **Step 4: Implement AuthGateway and SessionBootstrapper**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/auth/AuthGateway.kt`:

```kotlin
package com.asmitghosh.gym.auth

interface AuthGateway {
    suspend fun awaitInitialization()
    suspend fun hasValidSession(): Boolean
    suspend fun signInWithPassword(email: String, password: String)
}
```

Create `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SessionBootstrapper.kt`:

```kotlin
package com.asmitghosh.gym.auth

data class AccountCredentials(val email: String, val password: String)

sealed class BootstrapResult {
    data object Ready : BootstrapResult()
    data class Failed(val message: String) : BootstrapResult()
}

class SessionBootstrapper(
    private val authGateway: AuthGateway,
    private val credentials: AccountCredentials,
) {
    suspend fun ensureSession(): BootstrapResult {
        return try {
            authGateway.awaitInitialization()
            if (!authGateway.hasValidSession()) {
                authGateway.signInWithPassword(credentials.email, credentials.password)
            }
            BootstrapResult.Ready
        } catch (e: Exception) {
            BootstrapResult.Failed(e.message ?: "Sign-in failed")
        }
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.auth.SessionBootstrapperTest"
```

Expected: `BUILD SUCCESSFUL`, 3 tests passed.

- [ ] **Step 6: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/build.gradle.kts android/app/src/main/kotlin/com/asmitghosh/gym/auth/AuthGateway.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/auth/SessionBootstrapper.kt \
  android/app/src/test/kotlin/com/asmitghosh/gym/auth/SessionBootstrapperTest.kt
git commit -m "feat: add session bootstrap logic"
```

---

### Task 5: Real AuthGateway adapter

**Files:**
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SupabaseAuthGateway.kt`

**Interfaces:**
- Consumes: `AuthGateway` (Task 4), `SupabaseClientProvider.client` shape (Task 3, `SupabaseClient`).
- Produces: `SupabaseAuthGateway(client: SupabaseClient) : AuthGateway` — used by Task 7 (`MainActivity`'s `BootstrapViewModel` construction).

- [ ] **Step 1: Implement the adapter**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SupabaseAuthGateway.kt`:

```kotlin
package com.asmitghosh.gym.auth

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus

class SupabaseAuthGateway(client: SupabaseClient) : AuthGateway {

    private val auth: Auth = client.auth

    override suspend fun awaitInitialization() {
        auth.awaitInitialization()
    }

    override suspend fun hasValidSession(): Boolean {
        return auth.sessionStatus.value is SessionStatus.Authenticated
    }

    override suspend fun signInWithPassword(email: String, password: String) {
        auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }
}
```

- [ ] **Step 2: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/auth/SupabaseAuthGateway.kt
git commit -m "feat: add real supabase-kt auth gateway adapter"
```

---

### Task 6: BootstrapViewModel (TDD)

**Files:**
- Modify: `android/app/build.gradle.kts`
- Create: `android/app/src/test/kotlin/com/asmitghosh/gym/auth/BootstrapViewModelTest.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/auth/BootstrapViewModel.kt`

**Interfaces:**
- Consumes: `SessionBootstrapper`, `BootstrapResult`, `AuthGateway`, `AccountCredentials` (Task 4).
- Produces: `BootstrapUiState` (`Loading` / `Ready` / `Error(message)`), `BootstrapViewModel(sessionBootstrapper: SessionBootstrapper) : ViewModel` exposing `uiState: StateFlow<BootstrapUiState>` — used by Task 7 (`SplashScreen`, `MainActivity`).

- [ ] **Step 1: Add lifecycle-viewmodel dependencies**

Add to `android/app/build.gradle.kts`'s `dependencies { }`:

```kotlin
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
```

- [ ] **Step 2: Write the failing test**

Create `android/app/src/test/kotlin/com/asmitghosh/gym/auth/BootstrapViewModelTest.kt`:

```kotlin
package com.asmitghosh.gym.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeAuthGatewayAlwaysAuthenticated : AuthGateway {
    override suspend fun awaitInitialization() {}
    override suspend fun hasValidSession(): Boolean = true
    override suspend fun signInWithPassword(email: String, password: String) {}
}

private class FakeAuthGatewayThatFails : AuthGateway {
    override suspend fun awaitInitialization() {}
    override suspend fun hasValidSession(): Boolean = false
    override suspend fun signInWithPassword(email: String, password: String) {
        throw IllegalStateException("boom")
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BootstrapViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `emits Ready when bootstrap succeeds`() = runTest {
        val bootstrapper = SessionBootstrapper(
            FakeAuthGatewayAlwaysAuthenticated(),
            AccountCredentials("a@b.com", "pw"),
        )
        val viewModel = BootstrapViewModel(bootstrapper)

        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(BootstrapUiState.Ready, viewModel.uiState.value)
    }

    @Test
    fun `emits Error when bootstrap fails`() = runTest {
        val bootstrapper = SessionBootstrapper(
            FakeAuthGatewayThatFails(),
            AccountCredentials("a@b.com", "pw"),
        )
        val viewModel = BootstrapViewModel(bootstrapper)

        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is BootstrapUiState.Error)
        assertEquals("boom", (state as BootstrapUiState.Error).message)
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.auth.BootstrapViewModelTest"
```

Expected: FAIL — `BootstrapUiState`/`BootstrapViewModel` are unresolved references.

- [ ] **Step 4: Implement BootstrapViewModel**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/auth/BootstrapViewModel.kt`:

```kotlin
package com.asmitghosh.gym.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class BootstrapUiState {
    data object Loading : BootstrapUiState()
    data object Ready : BootstrapUiState()
    data class Error(val message: String) : BootstrapUiState()
}

class BootstrapViewModel(
    private val sessionBootstrapper: SessionBootstrapper,
) : ViewModel() {

    private val _uiState = MutableStateFlow<BootstrapUiState>(BootstrapUiState.Loading)
    val uiState: StateFlow<BootstrapUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = when (val result = sessionBootstrapper.ensureSession()) {
                is BootstrapResult.Ready -> BootstrapUiState.Ready
                is BootstrapResult.Failed -> BootstrapUiState.Error(result.message)
            }
        }
    }
}
```

- [ ] **Step 5: Run the test to verify it passes**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.auth.BootstrapViewModelTest"
```

Expected: `BUILD SUCCESSFUL`, 2 tests passed.

- [ ] **Step 6: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/build.gradle.kts android/app/src/main/kotlin/com/asmitghosh/gym/auth/BootstrapViewModel.kt \
  android/app/src/test/kotlin/com/asmitghosh/gym/auth/BootstrapViewModelTest.kt
git commit -m "feat: add BootstrapViewModel"
```

---

### Task 7: Navigation skeleton + Splash screen

**Files:**
- Modify: `android/app/build.gradle.kts`
- Modify: `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SplashScreen.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`

**Interfaces:**
- Consumes: `BootstrapViewModel`, `BootstrapUiState` (Task 6); `SupabaseAuthGateway` (Task 5); `SupabaseClientProvider.client` (Task 3); `AccountCredentials` (Task 4); `BuildConfig.SUPABASE_EMAIL`/`SUPABASE_PASSWORD` (Task 2).
- Produces: `GymNavHost(bootstrapViewModel, logEntryViewModel, navController)` composable with routes `splash`, `log_entry` (placeholder), `result` (placeholder) — the `log_entry` and `result` placeholders are replaced in Task 11 and Task 13. `GymNavHost` takes a `logEntryViewModel: com.asmitghosh.gym.parselog.LogEntryViewModel` parameter from the start so Task 11/13 only need to swap placeholder bodies, not change the signature — Task 7 itself passes a temporary stub value from `MainActivity` (see Step 3) since `LogEntryViewModel` doesn't exist until Task 10.

Since `LogEntryViewModel` doesn't exist yet, this task defers wiring it. Instead, `GymNavHost` in this task only takes `bootstrapViewModel` — Task 11 will widen its signature. This keeps Task 7 self-contained.

- [ ] **Step 1: Add navigation-compose**

Add to `android/app/build.gradle.kts`'s `dependencies { }`:

```kotlin
    implementation("androidx.navigation:navigation-compose:2.9.8")
```

- [ ] **Step 2: Create the Splash screen**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/auth/SplashScreen.kt`:

```kotlin
package com.asmitghosh.gym.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SplashScreen(
    viewModel: BootstrapViewModel,
    onReady: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state) {
        if (state is BootstrapUiState.Ready) {
            onReady()
        }
    }

    when (val current = state) {
        is BootstrapUiState.Loading, is BootstrapUiState.Ready -> Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
        }
        is BootstrapUiState.Error -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Couldn't sign in: ${current.message}")
        }
    }
}
```

- [ ] **Step 3: Create the navigation host**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`:

```kotlin
package com.asmitghosh.gym

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.asmitghosh.gym.auth.BootstrapViewModel
import com.asmitghosh.gym.auth.SplashScreen

object Routes {
    const val SPLASH = "splash"
    const val LOG_ENTRY = "log_entry"
    const val RESULT = "result"
}

@Composable
fun GymNavHost(
    bootstrapViewModel: BootstrapViewModel,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                viewModel = bootstrapViewModel,
                onReady = {
                    navController.navigate(Routes.LOG_ENTRY) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.LOG_ENTRY) {
            Text("Log entry placeholder")
        }
        composable(Routes.RESULT) {
            Text("Result placeholder")
        }
    }
}
```

- [ ] **Step 4: Wire MainActivity**

Replace the full contents of `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`:

```kotlin
package com.asmitghosh.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asmitghosh.gym.auth.AccountCredentials
import com.asmitghosh.gym.auth.BootstrapViewModel
import com.asmitghosh.gym.auth.SessionBootstrapper
import com.asmitghosh.gym.auth.SupabaseAuthGateway
import com.asmitghosh.gym.data.SupabaseClientProvider
import com.asmitghosh.gym.ui.theme.GymTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GymTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val bootstrapViewModel: BootstrapViewModel = viewModel {
                        BootstrapViewModel(
                            SessionBootstrapper(
                                authGateway = SupabaseAuthGateway(SupabaseClientProvider.client),
                                credentials = AccountCredentials(
                                    email = BuildConfig.SUPABASE_EMAIL,
                                    password = BuildConfig.SUPABASE_PASSWORD,
                                ),
                            ),
                        )
                    }
                    GymNavHost(bootstrapViewModel = bootstrapViewModel)
                }
            }
        }
    }
}
```

- [ ] **Step 5: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/build.gradle.kts android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/auth/SplashScreen.kt
git commit -m "feat: add navigation skeleton and splash screen"
```

---

### Task 8: ParseLog domain models + API client (TDD)

**Files:**
- Create: `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClientTest.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogModels.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClient.kt`

**Interfaces:**
- Consumes: nothing new (pure Kotlin + kotlinx.serialization, mirrors `supabase/functions/parse-log/types.ts`).
- Produces: `LogType` (`WORKOUT`/`MEAL`), `ParseLogRequest(logType, rawText, date)`, `ParsedSet`, `ParsedMealItem`, `ParseResult` (`Workout`/`Meal` sealed class), `ParseLogResult` (`Success`/`Failure` sealed class), `ParseLogHttpException(statusCode, message)`, `ParseLogService` (fun interface with `suspend fun parse(request): ParseLogResult`), `ParseLogApiClient(invokeFunction: suspend (JsonObject) -> String) : ParseLogService` — used by Task 9 (`SupabaseParseLogService` builds the `invokeFunction` lambda), Task 10 (`LogEntryViewModel` consumes `ParseLogService`), and Task 12 (`ResultRowMapper` consumes `ParseResult`).

- [ ] **Step 1: Write the failing tests**

Create `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClientTest.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseLogApiClientTest {

    @Test
    fun `decodes a successful workout response`() = runTest {
        var capturedBody: JsonObject? = null
        val client = ParseLogApiClient { body ->
            capturedBody = body
            """{"logType":"workout","sets":[{"exerciseName":"bench press","weightKg":70,"reps":8,"rpe":null,"confidence":"confident"}],"notes":null}"""
        }

        val result = client.parse(ParseLogRequest(LogType.WORKOUT, "bench 1x8 70kg", "2026-07-12"))

        assertTrue(result is ParseLogResult.Success)
        val parsed = (result as ParseLogResult.Success).result
        assertTrue(parsed is ParseResult.Workout)
        assertEquals(1, (parsed as ParseResult.Workout).sets.size)
        assertEquals("bench press", parsed.sets[0].exerciseName)
        assertEquals("workout", capturedBody?.get("logType")?.jsonPrimitive?.content)
    }

    @Test
    fun `decodes a successful meal response`() = runTest {
        val client = ParseLogApiClient { _ ->
            """{"logType":"meal","mealType":"lunch","items":[{"foodName":"roti","quantityDescription":"3 rotis","caloriesKcal":270,"proteinG":9,"carbsG":48,"fatG":3,"confidence":"confident"}]}"""
        }

        val result = client.parse(ParseLogRequest(LogType.MEAL, "3 roti", "2026-07-12"))

        assertTrue(result is ParseLogResult.Success)
        val parsed = (result as ParseLogResult.Success).result as ParseResult.Meal
        assertEquals("lunch", parsed.mealType)
        assertEquals(1, parsed.items.size)
        assertEquals("roti", parsed.items[0].foodName)
    }

    @Test
    fun `returns Failure with status code when the function call throws ParseLogHttpException`() = runTest {
        val client = ParseLogApiClient { _ ->
            throw ParseLogHttpException(502, "Anthropic API error")
        }

        val result = client.parse(ParseLogRequest(LogType.WORKOUT, "bench 1x8 70kg", "2026-07-12"))

        assertTrue(result is ParseLogResult.Failure)
        assertEquals("Parsing failed (502): Anthropic API error", (result as ParseLogResult.Failure).message)
    }

    @Test
    fun `returns Failure when the function call throws a network exception`() = runTest {
        val client = ParseLogApiClient { _ ->
            throw java.io.IOException("no connectivity")
        }

        val result = client.parse(ParseLogRequest(LogType.WORKOUT, "bench 1x8 70kg", "2026-07-12"))

        assertTrue(result is ParseLogResult.Failure)
        assertEquals("Network error: no connectivity", (result as ParseLogResult.Failure).message)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.ParseLogApiClientTest"
```

Expected: FAIL — `ParseLogApiClient`/`ParseLogRequest`/`LogType`/etc. are unresolved references.

- [ ] **Step 3: Implement the models**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogModels.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import kotlinx.serialization.Serializable

enum class LogType(val wireValue: String) {
    WORKOUT("workout"),
    MEAL("meal"),
}

data class ParseLogRequest(
    val logType: LogType,
    val rawText: String,
    val date: String,
)

data class ParsedSet(
    val exerciseName: String,
    val weightKg: Double?,
    val reps: Int?,
    val rpe: Double?,
    val confidence: String,
)

data class ParsedMealItem(
    val foodName: String,
    val quantityDescription: String,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val confidence: String,
)

sealed class ParseResult {
    data class Workout(val sets: List<ParsedSet>, val notes: String?) : ParseResult()
    data class Meal(val mealType: String?, val items: List<ParsedMealItem>) : ParseResult()
}

sealed class ParseLogResult {
    data class Success(val result: ParseResult) : ParseLogResult()
    data class Failure(val message: String) : ParseLogResult()
}

class ParseLogHttpException(val statusCode: Int, message: String) : Exception(message)

@Serializable
internal data class ParsedSetDto(
    val exerciseName: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val rpe: Double? = null,
    val confidence: String,
)

@Serializable
internal data class ParsedMealItemDto(
    val foodName: String,
    val quantityDescription: String,
    val caloriesKcal: Double? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val confidence: String,
)

@Serializable
internal data class WorkoutResultDto(
    val sets: List<ParsedSetDto>,
    val notes: String? = null,
)

@Serializable
internal data class MealResultDto(
    val mealType: String? = null,
    val items: List<ParsedMealItemDto>,
)
```

- [ ] **Step 4: Implement the API client**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClient.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val parseLogJson = Json { ignoreUnknownKeys = true }

fun interface ParseLogService {
    suspend fun parse(request: ParseLogRequest): ParseLogResult
}

class ParseLogApiClient(
    private val invokeFunction: suspend (requestBody: JsonObject) -> String,
) : ParseLogService {

    override suspend fun parse(request: ParseLogRequest): ParseLogResult {
        val body = buildJsonObject {
            put("logType", request.logType.wireValue)
            put("rawText", request.rawText)
            put("date", request.date)
        }

        return try {
            val responseText = invokeFunction(body)
            ParseLogResult.Success(decodeResult(request.logType, responseText))
        } catch (e: ParseLogHttpException) {
            ParseLogResult.Failure("Parsing failed (${e.statusCode}): ${e.message}")
        } catch (e: Exception) {
            ParseLogResult.Failure("Network error: ${e.message ?: "unknown"}")
        }
    }

    private fun decodeResult(logType: LogType, responseText: String): ParseResult {
        return when (logType) {
            LogType.WORKOUT -> {
                val dto = parseLogJson.decodeFromString(WorkoutResultDto.serializer(), responseText)
                ParseResult.Workout(
                    sets = dto.sets.map {
                        ParsedSet(it.exerciseName, it.weightKg, it.reps, it.rpe, it.confidence)
                    },
                    notes = dto.notes,
                )
            }
            LogType.MEAL -> {
                val dto = parseLogJson.decodeFromString(MealResultDto.serializer(), responseText)
                ParseResult.Meal(
                    mealType = dto.mealType,
                    items = dto.items.map {
                        ParsedMealItem(
                            it.foodName, it.quantityDescription, it.caloriesKcal,
                            it.proteinG, it.carbsG, it.fatG, it.confidence,
                        )
                    },
                )
            }
        }
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.ParseLogApiClientTest"
```

Expected: `BUILD SUCCESSFUL`, 4 tests passed.

- [ ] **Step 6: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogModels.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClient.kt \
  android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ParseLogApiClientTest.kt
git commit -m "feat: add parse-log domain models and API client"
```

---

### Task 9: Real Edge Function invoker adapter

**Files:**
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/SupabaseParseLogService.kt`

**Interfaces:**
- Consumes: `ParseLogApiClient`, `ParseLogHttpException` (Task 8); `SupabaseClientProvider.client` shape (Task 3, `SupabaseClient`).
- Produces: `createSupabaseParseLogService(client: SupabaseClient): ParseLogApiClient` — used by Task 11 (`MainActivity`'s `LogEntryViewModel` construction).

- [ ] **Step 1: Implement the adapter**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/SupabaseParseLogService.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

private val errorJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class ErrorResponseDto(val error: String)

fun createSupabaseParseLogService(client: SupabaseClient): ParseLogApiClient {
    return ParseLogApiClient { requestBody ->
        try {
            val response = client.functions.invoke(
                function = "parse-log",
                body = requestBody,
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                },
            )
            response.bodyAsText()
        } catch (e: RestException) {
            throw ParseLogHttpException(e.statusCode, extractErrorMessage(e.error))
        } catch (e: HttpRequestTimeoutException) {
            throw IOException("Request timed out", e)
        } catch (e: HttpRequestException) {
            throw IOException(e.message, e)
        }
    }
}

private fun extractErrorMessage(rawBody: String): String {
    return try {
        errorJson.decodeFromString(ErrorResponseDto.serializer(), rawBody).error
    } catch (e: Exception) {
        rawBody
    }
}
```

- [ ] **Step 2: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/SupabaseParseLogService.kt
git commit -m "feat: add real parse-log Edge Function adapter"
```

---

### Task 10: LogEntryViewModel (TDD)

**Files:**
- Create: `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModelTest.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryUiState.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModel.kt`

**Interfaces:**
- Consumes: `LogType`, `ParseLogRequest`, `ParseResult`, `ParseLogResult`, `ParseLogService` (Task 8).
- Produces: `LogEntryUiState(logType, date, rawText, isLoading, errorMessage, parseResult, confirmed)`, `LogEntryViewModel(parseLogService: ParseLogService, initialDate: String) : ViewModel` exposing `uiState: StateFlow<LogEntryUiState>` and `onLogTypeChange`, `onDateChange`, `onRawTextChange`, `onParseClicked`, `onDiscardResult`, `onConfirmResult`, `onConfirmedAcknowledged` — used by Task 11 (`LogEntryScreen`, `MainActivity`, `GymNavHost`) and Task 13 (`ResultScreen`).

- [ ] **Step 1: Write the failing tests**

Create `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModelTest.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LogEntryViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `parsing success populates parseResult and clears loading`() = runTest {
        val fakeResult = ParseResult.Workout(sets = emptyList(), notes = null)
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Success(fakeResult) },
            initialDate = "2026-07-12",
        )
        viewModel.onRawTextChange("bench 4x8 70kg")

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(fakeResult, state.parseResult)
        assertTrue(!state.isLoading)
        assertNull(state.errorMessage)
    }

    @Test
    fun `parsing failure sets errorMessage and clears loading`() = runTest {
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Failure("Parsing failed (502): boom") },
            initialDate = "2026-07-12",
        )
        viewModel.onRawTextChange("bench 4x8 70kg")

        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Parsing failed (502): boom", state.errorMessage)
        assertNull(state.parseResult)
        assertTrue(!state.isLoading)
    }

    @Test
    fun `discard clears parseResult but keeps rawText for editing`() = runTest {
        val fakeResult = ParseResult.Workout(sets = emptyList(), notes = null)
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Success(fakeResult) },
            initialDate = "2026-07-12",
        )
        viewModel.onRawTextChange("bench 4x8 70kg")
        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.onDiscardResult()

        val state = viewModel.uiState.value
        assertNull(state.parseResult)
        assertEquals("bench 4x8 70kg", state.rawText)
    }

    @Test
    fun `confirm clears parseResult and rawText and sets confirmed flag`() = runTest {
        val fakeResult = ParseResult.Workout(sets = emptyList(), notes = null)
        val viewModel = LogEntryViewModel(
            parseLogService = ParseLogService { ParseLogResult.Success(fakeResult) },
            initialDate = "2026-07-12",
        )
        viewModel.onRawTextChange("bench 4x8 70kg")
        viewModel.onParseClicked()
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.onConfirmResult()

        val state = viewModel.uiState.value
        assertNull(state.parseResult)
        assertEquals("", state.rawText)
        assertTrue(state.confirmed)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.LogEntryViewModelTest"
```

Expected: FAIL — `LogEntryViewModel`/`LogEntryUiState` are unresolved references.

- [ ] **Step 3: Implement LogEntryUiState and LogEntryViewModel**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryUiState.kt`:

```kotlin
package com.asmitghosh.gym.parselog

data class LogEntryUiState(
    val logType: LogType = LogType.WORKOUT,
    val date: String = "",
    val rawText: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val parseResult: ParseResult? = null,
    val confirmed: Boolean = false,
)
```

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModel.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LogEntryViewModel(
    private val parseLogService: ParseLogService,
    initialDate: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogEntryUiState(date = initialDate))
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    fun onLogTypeChange(logType: LogType) {
        _uiState.update { it.copy(logType = logType) }
    }

    fun onDateChange(date: String) {
        _uiState.update { it.copy(date = date) }
    }

    fun onRawTextChange(rawText: String) {
        _uiState.update { it.copy(rawText = rawText) }
    }

    fun onParseClicked() {
        val current = _uiState.value
        if (current.rawText.isBlank() || current.isLoading) return

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val request = ParseLogRequest(current.logType, current.rawText, current.date)
            when (val result = parseLogService.parse(request)) {
                is ParseLogResult.Success -> _uiState.update {
                    it.copy(isLoading = false, parseResult = result.result)
                }
                is ParseLogResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onDiscardResult() {
        _uiState.update { it.copy(parseResult = null) }
    }

    fun onConfirmResult() {
        _uiState.update {
            it.copy(parseResult = null, rawText = "", confirmed = true)
        }
    }

    fun onConfirmedAcknowledged() {
        _uiState.update { it.copy(confirmed = false) }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.LogEntryViewModelTest"
```

Expected: `BUILD SUCCESSFUL`, 4 tests passed.

- [ ] **Step 5: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryUiState.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModel.kt \
  android/app/src/test/kotlin/com/asmitghosh/gym/parselog/LogEntryViewModelTest.kt
git commit -m "feat: add LogEntryViewModel"
```

---

### Task 11: Log entry screen + navigation wiring

**Files:**
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryScreen.kt`
- Modify: `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`
- Modify: `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`

**Interfaces:**
- Consumes: `LogEntryViewModel`, `LogEntryUiState`, `LogType` (Task 10); `createSupabaseParseLogService` (Task 9); `SupabaseClientProvider.client` (Task 3).
- Produces: `LogEntryScreen(viewModel, onParsed)` composable; `GymNavHost` now takes a `logEntryViewModel: LogEntryViewModel` parameter and its `log_entry` route renders the real screen — used by Task 13 (adds the `result` route and reads `logEntryViewModel` too).

- [ ] **Step 1: Create the Log entry screen**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryScreen.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LogEntryScreen(
    viewModel: LogEntryViewModel,
    onParsed: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.parseResult) {
        if (state.parseResult != null) {
            onParsed()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.logType == LogType.WORKOUT,
                onClick = { viewModel.onLogTypeChange(LogType.WORKOUT) },
                label = { Text("Workout") },
            )
            FilterChip(
                selected = state.logType == LogType.MEAL,
                onClick = { viewModel.onLogTypeChange(LogType.MEAL) },
                label = { Text("Meal") },
            )
        }

        OutlinedTextField(
            value = state.date,
            onValueChange = viewModel::onDateChange,
            label = { Text("Date") },
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = state.rawText,
            onValueChange = viewModel::onRawTextChange,
            label = { Text("What did you do?") },
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
        )

        state.errorMessage?.let { message ->
            Text(message)
        }

        if (state.confirmed) {
            Text("Last entry confirmed")
        }

        Button(
            onClick = viewModel::onParseClicked,
            enabled = !state.isLoading && state.rawText.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Text(if (state.errorMessage != null) "Retry" else "Parse")
            }
        }
    }
}
```

- [ ] **Step 2: Wire it into the navigation host**

In `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`, add imports:

```kotlin
import com.asmitghosh.gym.parselog.LogEntryScreen
import com.asmitghosh.gym.parselog.LogEntryViewModel
```

Change the `GymNavHost` function signature to:

```kotlin
@Composable
fun GymNavHost(
    bootstrapViewModel: BootstrapViewModel,
    logEntryViewModel: LogEntryViewModel,
    navController: NavHostController = rememberNavController(),
) {
```

Replace the `composable(Routes.LOG_ENTRY) { ... }` block with:

```kotlin
        composable(Routes.LOG_ENTRY) {
            LogEntryScreen(
                viewModel = logEntryViewModel,
                onParsed = { navController.navigate(Routes.RESULT) },
            )
        }
```

- [ ] **Step 3: Construct LogEntryViewModel in MainActivity**

In `android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt`, add imports:

```kotlin
import com.asmitghosh.gym.parselog.LogEntryViewModel
import com.asmitghosh.gym.parselog.createSupabaseParseLogService
import java.time.LocalDate
```

Inside `setContent { GymTheme { Surface(...) { ... } } }`, after the existing `bootstrapViewModel` declaration, add:

```kotlin
                    val logEntryViewModel: LogEntryViewModel = viewModel {
                        LogEntryViewModel(
                            parseLogService = createSupabaseParseLogService(SupabaseClientProvider.client),
                            initialDate = LocalDate.now().toString(),
                        )
                    }
```

Update the `GymNavHost` call to:

```kotlin
                    GymNavHost(
                        bootstrapViewModel = bootstrapViewModel,
                        logEntryViewModel = logEntryViewModel,
                    )
```

- [ ] **Step 4: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/LogEntryScreen.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/MainActivity.kt
git commit -m "feat: add log entry screen and wire navigation"
```

---

### Task 12: Result row mapping + uncertain highlighting (TDD)

**Files:**
- Create: `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ResultRowMapperTest.kt`
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultRowMapper.kt`

**Interfaces:**
- Consumes: `ParseResult`, `ParsedSet`, `ParsedMealItem` (Task 8).
- Produces: `ResultRow(primaryText, secondaryText, isUncertain)`, `ParseResult.toResultRows(): List<ResultRow>` — used by Task 13 (`ResultScreen`).

- [ ] **Step 1: Write the failing tests**

Create `android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ResultRowMapperTest.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultRowMapperTest {

    @Test
    fun `maps workout sets and flags uncertain confidence`() {
        val result = ParseResult.Workout(
            sets = listOf(
                ParsedSet("bench press", 70.0, 8, null, "confident"),
                ParsedSet("mystery machine", null, null, null, "uncertain"),
            ),
            notes = null,
        )

        val rows = result.toResultRows()

        assertEquals(2, rows.size)
        assertEquals("bench press", rows[0].primaryText)
        assertFalse(rows[0].isUncertain)
        assertTrue(rows[1].isUncertain)
        assertEquals("No details", rows[1].secondaryText)
    }

    @Test
    fun `maps meal items and flags uncertain confidence`() {
        val result = ParseResult.Meal(
            mealType = "lunch",
            items = listOf(
                ParsedMealItem("roti", "3 rotis", 270.0, 9.0, 48.0, 3.0, "confident"),
                ParsedMealItem("mystery curry", "1 bowl", null, null, null, null, "uncertain"),
            ),
        )

        val rows = result.toResultRows()

        assertEquals(2, rows.size)
        assertFalse(rows[0].isUncertain)
        assertTrue(rows[1].isUncertain)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.ResultRowMapperTest"
```

Expected: FAIL — `toResultRows`/`ResultRow` are unresolved references.

- [ ] **Step 3: Implement the mapper**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultRowMapper.kt`:

```kotlin
package com.asmitghosh.gym.parselog

data class ResultRow(
    val primaryText: String,
    val secondaryText: String,
    val isUncertain: Boolean,
)

fun ParseResult.toResultRows(): List<ResultRow> {
    return when (this) {
        is ParseResult.Workout -> sets.map { set ->
            ResultRow(
                primaryText = set.exerciseName,
                secondaryText = listOfNotNull(
                    set.weightKg?.let { "${it}kg" },
                    set.reps?.let { "${it} reps" },
                    set.rpe?.let { "RPE ${it}" },
                ).joinToString(" · ").ifEmpty { "No details" },
                isUncertain = set.confidence == "uncertain",
            )
        }
        is ParseResult.Meal -> items.map { item ->
            ResultRow(
                primaryText = item.foodName,
                secondaryText = listOfNotNull(
                    item.quantityDescription,
                    item.caloriesKcal?.let { "${it} kcal" },
                    item.proteinG?.let { "${it}g protein" },
                ).joinToString(" · "),
                isUncertain = item.confidence == "uncertain",
            )
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew testDebugUnitTest --tests "com.asmitghosh.gym.parselog.ResultRowMapperTest"
```

Expected: `BUILD SUCCESSFUL`, 2 tests passed.

- [ ] **Step 5: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultRowMapper.kt \
  android/app/src/test/kotlin/com/asmitghosh/gym/parselog/ResultRowMapperTest.kt
git commit -m "feat: add result row mapping with uncertain-field highlighting"
```

---

### Task 13: Result screen + navigation wiring

**Files:**
- Create: `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultScreen.kt`
- Modify: `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`

**Interfaces:**
- Consumes: `LogEntryViewModel`, `LogEntryUiState` (Task 10); `ResultRow`, `toResultRows()` (Task 12).
- Produces: `ResultScreen(viewModel, onDiscarded, onConfirmed)` composable, wired as the `result` route — completes the navigation graph for this slice.

- [ ] **Step 1: Create the Result screen**

Create `android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultScreen.kt`:

```kotlin
package com.asmitghosh.gym.parselog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ResultScreen(
    viewModel: LogEntryViewModel,
    onDiscarded: () -> Unit,
    onConfirmed: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val parseResult = state.parseResult ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(parseResult.toResultRows()) { row ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (row.isUncertain) Color(0xFFFFF3CD) else Color.Transparent
                        )
                        .padding(8.dp),
                ) {
                    Text(row.primaryText, style = MaterialTheme.typography.titleMedium)
                    Text(row.secondaryText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    viewModel.onDiscardResult()
                    onDiscarded()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Discard")
            }
            Button(
                onClick = {
                    viewModel.onConfirmResult()
                    onConfirmed()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("Confirm")
            }
        }
    }
}
```

- [ ] **Step 2: Wire it into the navigation host**

In `android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt`, add import:

```kotlin
import com.asmitghosh.gym.parselog.ResultScreen
```

Replace the `composable(Routes.RESULT) { ... }` block with:

```kotlin
        composable(Routes.RESULT) {
            ResultScreen(
                viewModel = logEntryViewModel,
                onDiscarded = { navController.popBackStack() },
                onConfirmed = { navController.popBackStack() },
            )
        }
```

Also remove the now-unused `import androidx.compose.material3.Text` from `GymNavHost.kt` if no placeholder `Text(...)` calls remain in the file.

- [ ] **Step 3: Verify it compiles**

Run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew assembleDebug
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
cd /Users/asmitghosh/Desktop/gym
git add android/app/src/main/kotlin/com/asmitghosh/gym/parselog/ResultScreen.kt \
  android/app/src/main/kotlin/com/asmitghosh/gym/GymNavHost.kt
git commit -m "feat: add result screen and complete navigation graph"
```

---

### Task 14: Manual end-to-end verification on a physical device

**Files:** none (verification only).

**Interfaces:**
- Consumes: the complete app from Tasks 1–13.
- Produces: confirmation that the real device flow works end-to-end, per the approved spec's testing section.

- [ ] **Step 1: Install on the device**

Connect the Android phone via USB with USB debugging enabled, then run:

```bash
cd /Users/asmitghosh/Desktop/gym/android && adb devices
```

Expected: the device is listed with state `device` (not `unauthorized`).

```bash
cd /Users/asmitghosh/Desktop/gym/android && ./gradlew installDebug
```

Expected: `BUILD SUCCESSFUL`, app installed.

- [ ] **Step 2: Verify the happy path**

Launch the app manually on the device. Verify:
- A brief loading spinner appears, then the log entry screen loads directly — no login screen.
- Select "Workout", leave today's date, type `bench 4x8 70kg`, tap Parse.
- After a short loading state, the result screen shows 4 bench press rows (or however Claude segments it) with weight/reps, none highlighted amber.
- Tap Confirm — returns to the log entry screen, raw text is cleared, and "Last entry confirmed" is shown.

- [ ] **Step 3: Verify the meal + uncertain-field path**

Select "Meal", type something with an ambiguous quantity, e.g. `some dal and a bit of rice`, tap Parse. Verify:
- The result screen shows parsed items.
- Any item Claude flags as uncertain (vague quantity) has an amber-highlighted row.
- Tap Discard — returns to the log entry screen with the raw text still present in the field, editable.

- [ ] **Step 4: Verify the error path**

Turn on airplane mode on the device, type a new entry, tap Parse. Verify:
- After the request fails, an inline error message appears on the log entry screen.
- The raw text is still present (not cleared).
- The button now reads "Retry".
- Turn airplane mode back off, tap Retry — the request succeeds and the result screen appears.

- [ ] **Step 5: Record the outcome**

No commit needed for this task — it's manual verification. If any step fails, fix the underlying code in the relevant earlier task's files, re-run that task's automated checks, then repeat this task's device walkthrough from Step 2.
