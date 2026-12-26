# LIFE AI — ANDROID PERMISSION REQUIREMENTS & POLICY AUDIT (PHASE 01)

- **Target Manifest:** `app/src/main/AndroidManifest.xml` (`com.aistudio.lifeai.kxrqvn`, `minSdk 24`, `targetSdk 37`)
- **Compliance Baseline:** Android 10–17 Security Model, Google Play Developer Program Policy, Samsung One UI / Galaxy A54 Runtime Rules

---

## 1. Declared Permissions Audit (Current `AndroidManifest.xml`)

| Permission / Declaration | Type | Purpose in LIFE AI — ARIA | Runtime Flow & Denial Handling | Play Policy & Samsung Notes |
|---|---|---|---|---|
| `android.permission.INTERNET` | Normal | Firebase AI Logic (`Firebase.ai`), Cloud Sync, Weather API (`Around You`) | Auto-granted at install | Required for cloud AI; offline `AriaCommandBrain` & Room DB continue working if offline |
| `android.permission.ACCESS_NETWORK_STATE` | Normal | WorkManager (`NetworkType.CONNECTED`) & offline fallback detection | Auto-granted at install | Prevents unnecessary sync/AI failures |
| `android.permission.POST_NOTIFICATIONS` | Dangerous (API 33+) | Task notifications, Call reminder notifications, Foreground voice service status | Request via `RequestPermission()` during setup/reminder enable; degrade gracefully to in-app UI banner | Required on Android 13+ (Galaxy A54) for any notification or full-screen alarm |
| `android.permission.SCHEDULE_EXACT_ALARM` | Special Access (API 31–34+) | Exact trigger timing for `AlarmScheduler` tasks & daily routines | Check `AlarmManager.canScheduleExactAlarms()`; guide user to Settings (`ACTION_REQUEST_SCHEDULE_EXACT_ALARM`) or fall back cleanly to inexact WorkManager/Alarm | Allowed for dedicated reminder/alarm/calendar apps (`AlarmManager` policy compliant) |
| `android.permission.USE_FULL_SCREEN_INTENT` | Normal / Special (API 34+) | Full-screen `CallReminderActivity` on locked screen | Check `NotificationManager.canUseFullScreenIntent()`; fall back to high-priority heads-up notification with Answer/Snooze actions | Calling/alarm apps receive FSI privilege cleanly; provide Settings guide on Android 14+ |
| `android.permission.VIBRATE` | Normal | Ringing vibration during incoming ARIA call reminder | Auto-granted | Works with audio ringtone |
| `android.permission.WAKE_LOCK` | Normal | Keeps CPU awake briefly inside `AlarmReceiver` / `CallReminderActivity` | Auto-granted | Strictly bounded timeout inside receiver/activity |
| `android.permission.RECEIVE_BOOT_COMPLETED` | Normal | `BootReceiver` restores scheduled Room alarms on reboot/time change | Auto-granted | Never auto-starts `AriaVoiceService` (microphone FGS prohibited from boot on API 34+) |
| `android.permission.RECORD_AUDIO` | Dangerous (Runtime) | Push-to-talk speech recognition, call voice reply, optional `AriaVoiceService` VAD | Requested via `RequestPermission()` on mic tap; fall back cleanly to text chat | Triggers Android 12+ green microphone status dot transparently |
| `android.permission.FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MICROPHONE` | Normal + FGS Type | User-started `AriaVoiceService` always-ready listening | Started **only** from visible user interaction (`Settings` / `Dashboard` / Tile) with ongoing notification & `Pause` button | Complies with Android 14+ FGS type enforcement |
| `android.permission.READ_CONTACTS` | Dangerous (Optional) | Name lookup for user-confirmed WhatsApp/Messenger/IMO drafts (`ContactsHelper`) | Requested **only** if user taps Contacts Lookup or confirms draft; degrades cleanly to manual recipient entry | Read locally only; never uploaded to server |
| `android.permission.USE_BIOMETRIC` (+ legacy `USE_FINGERPRINT`) | Normal | Hardware-backed `BiometricPrompt` App Lock (`STN-33`, `STN-11` fallback) | Checked via `BiometricManager.canAuthenticate()` when user enables App Lock | Zero camera/faceprint storage risk |
| `<queries>` (`WhatsApp`, `Messenger`, `IMO`, `RecognitionService`, `TTS_SERVICE`) | Package Visibility | Scoped intent checks for messaging handoff & voice engines (Android 11+) | Zero runtime dialog | Least-privilege replacement for `QUERY_ALL_PACKAGES` |
| `BIND_QUICK_SETTINGS_TILE` (`AriaTileService`) | System Bind | 1-tap `ARIA` Quick Settings Tile in shade & lock screen | User adds tile manually to Quick Settings panel | Replaces desktop global keyboard shortcuts cleanly |

---

## 2. Phase 02 Feature Additions — Strict Permission Rules

### A. Zero-Permission OS Pickers (Do NOT Add Broad Storage Permissions)
- **Visual Memories (`STN-15`) & Photo/Document Analysis (`STN-27`):**
  - Use **`ActivityResultContracts.PickVisualMedia`** (Android Photo Picker) for photos -> **Requires ZERO permissions** (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` **PROHIBITED** by Play Policy).
  - Use **`ActivityResultContracts.OpenDocument`** & **`ActivityResultContracts.OpenDocumentTree`** (`My Files`, `STN-26`) -> **Requires ZERO broad storage permissions** (`MANAGE_EXTERNAL_STORAGE` **PROHIBITED** for AI assistants).
  - Persist user-selected folder access safely via `contentResolver.takePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION or FLAG_GRANT_WRITE_URI_PERMISSION)`.

### B. Optional Future `CAMERA` Permission (Only If User Explicitly Requests In-App Camera Snap)
- Currently `CAMERA` is **not** declared in `AndroidManifest.xml` (respecting least-privilege).
- For `Visual memories` (`STN-15`), `PickVisualMedia` handles gallery photos with zero permissions.
- If Phase 02 adds an explicit user-initiated *"Take Photo for ARIA"* button inside `AiAssistantSheet` or `Visual memories`, we may add `<uses-permission android:name="android.permission.CAMERA" />` + `<uses-feature android:name="android.hardware.camera" android:required="false" />` gated strictly behind runtime `RequestPermission()` on tap — **never** used silently in the background (`STN-24`).

### C. Launcher App Lookup (`STN-20`) Without `QUERY_ALL_PACKAGES`
- Google Play restricts `QUERY_ALL_PACKAGES`. Instead, query `<intent><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent>` inside `<queries>` (allows resolving user-installed launchable apps via `PackageManager.queryIntentActivities` on Android 11+ **without** broad package-inventory permission) plus `<intent><action android:name="android.media.action.MEDIA_PLAY_FROM_SEARCH" /></intent>` (`STN-21`).

### D. Strictly Prohibited Permissions (Never Add)
- `MANAGE_EXTERNAL_STORAGE`, `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `QUERY_ALL_PACKAGES`
- `AccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`) for automated tapping/closing apps or silent WhatsApp sending
- `SYSTEM_ALERT_WINDOW` (unless explicitly requested by user as an optional floating bubble toggle)
- `ACCESS_FINE_LOCATION` / `ACCESS_BACKGROUND_LOCATION` (`Around You` weather uses timezone/city name — zero GPS needed)
- `MediaProjection` silent background screen capture without per-session user consent (`STN-24`)

---

## 3. Samsung Galaxy A54 (One UI) Pre-Flight Checklist
1. **Sleeping Apps Mitigation:** Direct users in Settings -> *Device Reliability* to set LIFE AI Battery to **Unrestricted** (`Settings → Apps → LIFE AI → Battery → Unrestricted`) so exact alarms and `AriaVoiceService` are not throttled overnight.
2. **Alarms & Reminders Permission (Android 14+):** Verify `AlarmManager.canScheduleExactAlarms()` and link cleanly if disabled.
3. **Full-Screen Call Alerts (Android 14+):** Verify `NotificationManager.canUseFullScreenIntent()` and link to `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` if revoked.
4. **Google & Samsung Speech Packs:** Check `TextToSpeech.isLanguageAvailable()` and provide one-tap link to install offline Bengali/English/Arabic voice data in TTS Settings.
