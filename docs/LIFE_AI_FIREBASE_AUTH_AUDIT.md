# LIFE AI — FIREBASE, AUTH & APP CHECK AUDIT (PHASE 02)

- **Audit Date:** 2026-12-25
- **Audited Artifacts:** `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, `firestore.rules`, `firestore.test.js`, `firebase-blueprint.json`, `firebase.json`, `GoogleAuthHelper.kt`, `AppCheckHelper.kt`, `CloudSyncRepository.kt`, `FirestoreErrorHandler.kt`, `LifeAiAssistant.kt`

---

## 1. Firebase Configuration & Package Verification

| Field | Value in Repo | Match Status |
|---|---|---|
| **Firebase `project_id`** | `gen-lang-client-0747091576` (`app/google-services.json`) | **VERIFIED MATCH** |
| **Firebase `project_number`** | `103608159060` | **VERIFIED MATCH** |
| **Android `package_name` vs `applicationId`** | `com.aistudio.lifeai.kxrqvn` == `com.aistudio.lifeai.kxrqvn` | **EXACT MATCH** |
| **`mobilesdk_app_id` (`google_app_id`)** | `1:103608159060:android:e9102306fea8875df556c1` | **PRESENT & ASSERTED** |
| **`firestore_database_id`** | `ai-studio-android-lifeaicr-b7f1c75e-2bf8-44ac-9b12-e36c2369e77a` (`firebase_applet_config.xml` & `firebase.json`) | **PRESENT & ASSERTED** |
| **`recaptcha_site_key`** | Present in `res/values/firebase_applet_config.xml` | **PRESENT** (see `getIdentifier` risk below) |
| **OAuth Client Type `1` (Android)** | `package_name = com.aistudio.lifeai.kxrqvn`, `certificate_hash = 54f3dcbbece2c90c6c5dcc0e6a52bd71720d2be9` | **MATCHES `debug.keystore` SHA-1** (`54:F3:DC:BB:...:2B:E9`) |
| **OAuth Client Type `3` (Web Client ID)** | Present (`103608159060-...apps.googleusercontent.com`) -> generates `R.string.default_web_client_id` | **PRESENT & ASSERTED** in `ExampleRobolectricTest` |

---

## 2. Google Sign-In & `default_web_client_id` Root-Cause Analysis

### Current Local State
- `ExampleRobolectricTest.kt:62-85` verifies at test time that `R.string.default_web_client_id`, `R.string.project_id`, `R.string.gcm_defaultSenderId`, `R.string.google_app_id`, and `R.string.firestore_database_id` are all generated and match `gen-lang-client-0747091576`.
- `GoogleAuthHelper.kt` cleanly uses Jetpack **Credential Manager**:
  - `attemptSilentGoogleSignIn` (`GetGoogleIdOption`, `setFilterByAuthorizedAccounts(true)`, `setAutoSelectEnabled(true)`)
  - `launchInteractiveGoogleSignIn` (`GetSignInWithGoogleOption(serverClientId = default_web_client_id)`)
  - `signOutGoogle` (`ClearCredentialStateRequest()` + `Firebase.auth.signOut()` inside `NonCancellable`)

### Why `default_web_client_id` Errors Occur Historically & Remaining Auth Risks
1. **Why historical builds failed:** When `app/google-services.json` was missing, malformed, had a mismatched `package_name`, or lacked a `client_type: 3` Web OAuth client, the `googleServices` plugin with `MissingGoogleServicesStrategy.WARN` allowed compilation to continue without generating `R.string.default_web_client_id`. `GoogleAuthHelper.kt:98` caught `Resources.NotFoundException` and surfaced `"Google Sign-In configuration missing (default_web_client_id)."` at runtime.
2. **Release Keystore OAuth Gap (`P1`):** `app/google-services.json` currently contains **only** the debug keystore SHA-1 (`54f3dcbb...`). If a Release APK/AAB is signed with a production upload keystore (`my-upload-key.jks`) or Play App Signing key whose SHA-1 is not registered in Firebase Console -> Project Settings -> Your Apps -> Android App, Credential Manager / Google Auth will fail on physical devices with `NoCredentialException` / `DeveloperError` (status 10).
3. **Runtime Unverified (`BLOCKED` in container):** Live Google Sign-In cannot execute without Google Play Services, a real user Google account, and an Android device/emulator.

---

## 3. Firebase App Check & Gemini AI Logic (`Firebase.ai`) Audit

- **Initialization Order (`MainActivity.kt:104`):** `configureAppCheck(this, intent)` runs in `onCreate()` before `setContent {}` and before `LifeAiViewModel` initialization — **correct**.
- **Debug Builds (`AppCheckHelper.kt:24-44`):** Installs `DebugAppCheckProviderFactory` and reads optional `FIREBASE_APPCHECK_DEBUG_TOKEN` Intent extra via synchronous `SharedPreferences.commit()`.
- **Release Builds (`AppCheckHelper.kt:45-64`):** Uses `context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)` to install `RecaptchaAppCheckProviderFactory`.
  - **Finding (`P3`):** `getIdentifier(...)` triggers Android Lint `DiscouragedApi` and causes `UnusedResources` on `R.string.recaptcha_site_key`. If `isShrinkResources = true` were enabled in release builds, `recaptcha_site_key` could be stripped, breaking Release App Check! Additionally, Play Integrity (`PlayIntegrityAppCheckProviderFactory`) is generally preferred over reCAPTCHA Enterprise for native Android Play-distributed builds, or reCAPTCHA must be explicitly enabled/matched in Firebase Console App Check for `gen-lang-client-0747091576`.
- **AI Logic (`LifeAiAssistant.kt`):**
  - Uses `Firebase.ai.generativeModel(...)` with no hardcoded API key (`BuildConfig.GEMINI_API_KEY` not used anywhere).
  - Primary model `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s timeout) fails over on `RequestTimeoutException`, `QuotaExceededException`, or transient HTTP `429/503/504` `ServerException` to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`, 35s timeout). Non-transient `400/401/403` or `"app check"` errors propagate immediately (good!).
  - **Note (`BLOCKED` runtime check):** Live Firebase AI Logic response streaming requires App Check token acceptance by Firebase backend + valid model availability for project `gen-lang-client-0747091576` on a real device/network.

---

## 4. Firestore Rules, Schema Blueprint & Cloud Sync Parity Audit

| Aspect | Status | Findings |
|---|---|---|
| **Default-Deny Net (`firestore.rules:5-7`)** | **SECURE** | `match /{document=**} { allow read, write: if false; }` |
| **User Isolation (`isOwner(userId)`)** | **SECURE** | Every path checks `request.auth != null && request.auth.uid == userId` |
| **Field Allowlisting & Type Checks** | **STRONG** | `tasks`, `routines`, `preferences` validate `hasAll`, `hasOnly`, enum values, string lengths, integer bounds, immutable `userId`/`createdAt`, and `serverTimestamp()` bounds |
| **Kotlin DTO Alignment (`Models.kt` vs `CloudSyncRepository.kt`)** | **CLEAN** | `@DocumentId` used cleanly; `"id"` key omitted from `set()`/`update()` payloads (matching `firestore.test.js` ghost-field test) |
| **Database Target (`CloudSyncRepository.kt:25`)** | **MATCHES** | `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))` matches `firebase.json` named database |
| **Schema Coverage Gap (`P2`)** | **INCOMPLETE PARITY** | Room v2 added `habits`, `notes`, `important_events`, and `preferences.ttsSpeed`/`ttsPitch`/`alwaysListeningEnabled`, **none** of which exist in `firebase-blueprint.json`, `firestore.rules`, or `CloudSyncRepository.kt` |
| **Rules Unit Tests (`firestore.test.js`)** | **NOT EXECUTED** | Covers Tasks unauthenticated deny, owner create/update/ghost-id reject, and cross-user deny (missing tests for `routines` and `preferences` rules!). Could not run because Firebase Firestore emulator was not started in read-only audit |
