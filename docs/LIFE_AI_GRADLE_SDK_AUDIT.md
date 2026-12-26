# LIFE AI — GRADLE & ANDROID SDK AUDIT (PHASE 02)

- **Audit Date:** 2026-12-25
- **Audited Files:** `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `app/proguard-rules.pro`
- **Status:** **COMPATIBLE & COMPILABLE** (Debug build + 15 tests + Lint passed locally; Release signing & minification notes documented)

---

## 1. Toolchain & SDK Compatibility Matrix

| Component | Configured Value | Compatibility Assessment |
|---|---|---|
| **Gradle Wrapper** | `9.3.1` (`gradle-9.3.1-bin.zip`) | Verified active via `./gradlew --version` |
| **Android Gradle Plugin (AGP)** | `9.1.1` (`com.android.application`) | Matches Gradle 9.3.1 and built-in Kotlin support (`compileSdk 37`) |
| **Kotlin Compose Plugin** | `2.4.21` (`org.jetbrains.kotlin.plugin.compose`) | Compiles Compose UI cleanly (`buildFeatures.compose = true`) |
| **KSP** | `2.3.14` (`com.google.devtools.ksp`) | Successfully generates Room 2.7.0 DAO/Database code (`:app:kspDebugKotlin`) |
| **Google Services Plugin** | `4.5.0` (`com.google.gms.google-services`) | Parses `app/google-services.json` into generated string resources |
| **Secrets Gradle Plugin** | `2.0.1` (`com.google.android.libraries.mapsplatform.secrets-gradle-plugin`) | Reads `.env` / `.env.example`; ignores `FIREBASE_APPCHECK_DEBUG_TOKEN` |
| **compileSdk / targetSdk** | `37` (`minorApiLevel = 0`) / `37` | Matches local `$ANDROID_SDK_ROOT` (`platforms/android-37`, `build-tools/37.0.0`) |
| **minSdk** | `24` (Android 7.0) | Exceeds user's Android 10+ (API 29) requirement; supports Android 7–17 |
| **Java Source / Target** | `JavaVersion.VERSION_11` (Daemon/Launcher JDK `21.0.13.1`) | Compatible with AGP 9.1.1 & Room/Firebase |
| **applicationId** | `com.aistudio.lifeai.kxrqvn` | **Exact match** with `app/google-services.json` & `res/xml/shortcuts.xml` |
| **namespace** | `com.example` | Consistent across all 40 `.kt` files & generated `R`/`BuildConfig` |

---

## 2. Dependencies Audit (`app/build.gradle.kts` & `gradle/libs.versions.toml`)

### Active Runtime Dependencies (Clean, Real Libraries)
- **Jetpack Compose BOM:** `2026.06.01` (`material3`, `material-icons-core`, `material-icons-extended`, `ui`, `ui-graphics`, `ui-tooling-preview`, `activity-compose 1.10.1`)
- **Lifecycle & Coroutines:** `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` (`2.8.7`), `kotlinx-coroutines-core/android` (`1.10.2`)
- **Offline Persistence & Background:** `androidx.room:room-runtime/ktx/compiler` (`2.7.0` via KSP), `androidx.work:work-runtime-ktx` (`2.10.0`), `androidx.core:core-ktx` (`1.18.0`)
- **Firebase BOM (`35.1.0`):** `firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-recaptcha`, `firebase-appcheck-debug`
- **Google Auth (Jetpack Credential Manager):** `androidx.credentials` (`1.5.0`), `credentials-play-services-auth` (`1.5.0`), `googleid` (`1.1.1`)
- **Testing:** `junit 4.13.2`, `robolectric 4.16.1`, `kotlinx-coroutines-test 1.10.2`, `androidx.test:core 1.6.1`, `androidx.test.ext:junit 1.3.0`, `androidx.compose.ui:ui-test-junit4`

### Commented-Out (Unused) Template Dependencies — Properly Excluded From APK
`accompanist-permissions`, `androidx-camera-*`, `androidx-datastore-preferences`, `androidx-navigation-compose`, `coil-compose`, `retrofit`, `converter-moshi`, `okhttp`, `logging-interceptor`, `moshi-kotlin`, `play-services-location` are all commented out in `app/build.gradle.kts` to keep Debug APK size down (**29 MB**). Note: `navigation-compose` or `coil-compose` / `biometric` will be needed in Phase 03 if adding visual memories or biometric lock.

---

## 3. Gradle Configuration Risks & Findings

1. **Permissive Missing `google-services.json` Passthrough (`app/build.gradle.kts:81`, `gradle.properties:28`):**
   - Both `missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN` and `googleServices.missing.passthrough=true` are enabled.
   - **Risk:** If `app/google-services.json` is accidentally absent on a clean CI checkout, Gradle emits a warning instead of failing fast, producing an APK missing `default_web_client_id`, `project_id`, and `google_app_id`.
2. **Release Build Minification & Keystore (`app/build.gradle.kts:27-51`):**
   - `isMinifyEnabled = false` in `release` keeps APK size unoptimized (~29 MB+) and leaves Kotlin symbols unobfuscated.
   - `signingConfigs.release` reads `KEYSTORE_PATH` (`${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, and `KEY_PASSWORD` via `System.getenv(...)`; missing locally, so `:app:assembleRelease` is blocked without upload credentials (intentional for CI secrets security, must remain untouched per build rules).
3. **ProGuard Rules (`app/proguard-rules.pro`):**
   - Currently default/empty comments only. `@Keep` and `@IgnoreExtraProperties` are correctly applied to `FirestoreTask`, `FirestoreRoutine`, and `FirestorePreferences` (`Models.kt:194-249`), which protects Firestore DTOs if R8 is enabled later—but custom reflection targets (e.g., `R.string.recaptcha_site_key` lookup via `getIdentifier` in `AppCheckHelper.kt:46`) would be at risk under `isShrinkResources = true` unless converted to direct `R.string.recaptcha_site_key` access.
4. **Configuration Cache & Toolchain (`gradle.properties`):**
   - `org.gradle.jvmargs=-Xmx4g`, `org.gradle.parallel=true`, `org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `kotlin.compiler.execution.strategy=in-process`, `android.nonTransitiveRClass=true` are all enabled and verified working (configuration cache reused cleanly during local build).
5. **Lint Dependency Notices (Non-Fatal):**
   - `:app:lintDebug` reported 35 `GradleDependency` / `NewerVersionAvailable` info/warning items in `gradle/libs.versions.toml` (e.g., AGP 9.5.3, Compose BOM 2026.12.00, Room 2.8.5, Firebase BOM 35.3.0). **Recommendation:** Do NOT upgrade AGP/Kotlin/SDK versions blindly in Phase 03 unless addressing a concrete bug, because the current version set is verified compatible and builds cleanly.
