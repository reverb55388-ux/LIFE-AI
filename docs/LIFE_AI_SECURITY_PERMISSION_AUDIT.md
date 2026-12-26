# LIFE AI — SECURITY, PRIVACY & PERMISSIONS AUDIT (PHASE 02)

- **Audit Date:** 2026-12-25
- **Audited Files:** `app/src/main/AndroidManifest.xml`, `firestore.rules`, `app/google-services.json`, `.env.example`, `AppCheckHelper.kt`, `GoogleAuthHelper.kt`, `AriaVoiceService.kt`, `BootReceiver.kt`, `AlarmReceiver.kt`, `ContactsHelper.kt`, `MessagingHandoffHelper.kt`, `SettingsScreen.kt`

---

## 1. Secrets, API Keys & Credential Security

| Check | Result | Findings |
|---|---|---|
| **Hardcoded Secrets Scan (`grep` for `AIza`, `sk-`, `ghp_`, API tokens)** | **CLEAN (0 in Kotlin)** | Zero API keys or tokens in Kotlin sources; `.env.example` contains comments only |
| **Gemini API Key Handling** | **SECURE** | Uses **Firebase AI Logic (`Firebase.ai`)** with App Check (`DebugAppCheckProviderFactory` in debug; `RecaptchaAppCheckProviderFactory` in release). No `GEMINI_API_KEY` embedded in `BuildConfig` |
| **App Check Resource Lookup (`AppCheckHelper.kt:46`)** | **LOW/MEDIUM RISK (`ISS-011`)** | Uses `resources.getIdentifier("recaptcha_site_key", ...)`; safe today with `isMinifyEnabled = false`, but vulnerable to `isShrinkResources = true` stripping `recaptcha_site_key` if enabled later |
| **Signing Keys & Git Hygiene** | **CHECKED** | `my-upload-key.jks` is not committed locally; `debug.keystore` / `debug.keystore.base64` remain untouched; release keystore read from CI env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) |
| **Sensitive Logging (`FirestoreErrorHandler.kt:42-58`)** | **CAUTION (LOW)** | Logs `currentUser?.uid` and `currentUser?.email` via `Log.e("FirestoreError", ...)` on Firestore failures. Does not log tokens/passwords, though stripping PII (`email`) from release logs or gating detailed logs behind `BuildConfig.DEBUG` is cleaner for Play privacy |

---

## 2. Manifest Permissions & Google Play Policy Compliance

### Declared Permissions (`AndroidManifest.xml:5-23` + Merged AARs)

| Permission | Protection Level | Usage & Play Policy Assessment |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Normal | Required for Firebase Auth, Firestore sync, WorkManager, Firebase AI Logic |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Requested cleanly via `ActivityResultContracts.RequestPermission()` (`MainActivity.kt:201`, `SettingsScreen.kt:477`) |
| `SCHEDULE_EXACT_ALARM` | Special App Access (API 31+) | **Play Policy Compliant:** App core function is alarms/call-style task reminders; graceful fallback to `setAndAllowWhileIdle` if denied (`AlarmScheduler.kt:197-200`) |
| `USE_FULL_SCREEN_INTENT` | Special App Access (API 34+) | **Play Policy Compliant:** `NotificationCompat.CATEGORY_CALL` / `CATEGORY_ALARM` in `AlarmReceiver.kt:139-160` for `CALL_STYLE` reminders; explicit Settings grant flow (`SettingsScreen.kt:465-471`) |
| `VIBRATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | Normal | Call-style alarm vibration & post-reboot alarm recovery (`BootReceiver.kt`) |
| `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE` | Runtime + FGS Type | Requested via Compose runtime launcher; `AriaVoiceService` is **opt-in**, starts from user switch interaction (`SettingsScreen.kt:387`), stops if `RECORD_AUDIO` missing (`AriaVoiceService.kt:65-73`), and handles `SecurityException` |
| `READ_CONTACTS` | Runtime (Optional) | Strictly optional lookup for user-confirmed WhatsApp/Messenger/IMO handoff (`ContactsHelper.kt`, `AiAssistantSheet.kt:333`) |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` *(Merged via AAR)* | Normal | Merged automatically from `androidx.credentials`; no unconsented biometric prompts invoked |
| **Broad Storage (`READ_MEDIA_*` / `MANAGE_EXTERNAL_STORAGE`)** | **NOT DECLARED** | Backup/Restore uses zero-permission **SAF** (`CreateDocument` / `OpenDocument`), compliant with Google Play Photo/Storage policies |
| **Accessibility Service / SMS / Call Log / Background Location** | **NOT DECLARED** | Zero high-risk restricted permissions; messaging handoff safely delegates to target app via `ACTION_VIEW` (`wa.me`) or `ACTION_SEND` so the user explicitly taps Send |

---

## 3. Component Export & IPC Security Audit

| Component (`AndroidManifest.xml`) | `exported` | Security Assessment |
|---|---|---|
| `MainActivity` | `true` | Standard Launcher + `ACTION_ASSIST` entry; no untrusted URI intent data executed without validation |
| `CallReminderActivity` | `false` | Internal-only (`AlarmReceiver` / in-app preview); safe |
| `AriaVoiceService` | `false` | Internal-only foreground mic service; checks `RECORD_AUDIO` before `startForeground` |
| `AriaTileService` | `true` | Protected by `android.permission.BIND_QUICK_SETTINGS_TILE` (system-enforced) |
| `AlarmReceiver` | `false` | Internal-only `PendingIntent` receiver; handles `goAsync()` safely |
| `BootReceiver` | `true` | Has system broadcast intent-filter (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`) AND runtime action allowlist check (`BootReceiver.kt:14-20`). **Hardening note:** Adding `android:permission="android.permission.RECEIVE_BOOT_COMPLETED"` or restricting non-system spoofing reduces spurious wakeups |

---

## 4. Backup & Data Protection Audit

- `android:allowBackup="true"` with default template `res/xml/backup_rules.xml` & `res/xml/data_extraction_rules.xml` (`<!-- TODO -->` comment present).
- **Risk Note:** Google Auto Backup backs up `SharedPreferences` and `life_ai_offline.db` by default. While convenient for single-user continuity, `appcheck.debug.store` SharedPreferences in debug builds shouldn't break anything, and production sensitive prefs (if Biometric Lock PIN/keys are added later in Phase 03) **must** be explicitly excluded via `backup_rules.xml` / `data_extraction_rules.xml`.
- **Cloud Security (`firestore.rules`):** Zero-trust owner-only isolation (`isOwner(userId)`), strict field allowlisting (`hasAll`/`hasOnly`), input bounds validation, immutable `userId`/`createdAt`. No open wildcards (`allow read, write: if true`) anywhere.
