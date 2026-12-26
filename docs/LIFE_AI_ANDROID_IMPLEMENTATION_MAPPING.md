# LIFE AI — ANDROID IMPLEMENTATION MAPPING (PHASE 01)

- **Target Application:** LIFE AI — ARIA (`com.aistudio.lifeai.kxrqvn`, `minSdk 24` / Android 7.0 through `targetSdk 37`)
- **Primary Validation Target:** Samsung Galaxy A54 (Android 13–15+ / One UI) and compatible Samsung, Xiaomi, Infinix, Oppo, Vivo devices
- **Scope:** Feature-by-feature parity design (`A`–`J`) and Mobile-First Android platform analysis (read-only design artifact; zero code edited in Phase 01)

---

## 1. Existing LIFE AI — ARIA Foundation (Verified on Disk)
Before mapping missing parity features for Phase 02, the audit verified that the existing Android app already implements a strong mobile-first core beyond STONIC AI's Windows baseline:
- **Offline Room Database + Non-Destructive Migration:** `LifeAiDatabase` (`v2`, `MIGRATION_1_2`) storing `tasks`, `routines`, `habits`, `notes`, `important_events`, `sync_queue`, `preferences`, `chat_messages`.
- **Cloud Backup & Auth:** `GoogleAuthHelper` (Jetpack `CredentialManager`), `CloudSyncRepository` (Firestore Last-Write-Wins), zero-trust `firestore.rules`.
- **AI Engine:** `LifeAiAssistant` (`Firebase.ai` with `gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover) + `AppCheckHelper` + offline `AriaCommandBrain`.
- **Voice & Call-Style Alarms:** `CallReminderActivity` (`showWhenLocked`, `turnScreenOn`, `Answer / Snooze / Dismiss`, spoken briefing + `SpeechRecognizer` reply loop), `AlarmScheduler` (`AlarmManager.setExactAndAllowWhileIdle`), `BootReceiver`, `AriaVoiceService`, `AriaTileService`, `VoiceAssistantManager` (Male/Female `TextToSpeech` + `SpeechRecognizer`).
- **UI Navigation & Multilingual Copy:** 5-tab Compose UI (`Dashboard`, `Tasks`, `Calendar`, `Reports`, `Settings`) + `AiAssistantSheet` + Bengali (`bn`), English (`en`), Arabic (`ar`) localization.

---

## 2. Detailed Feature-by-Feature Android Parity Mapping (Attributes A–J)

### Group 1: AI Chat, Memory & Skills (`STN-01`, `STN-02`, `STN-03`, `STN-14`, `STN-15`, `STN-16`, `STN-17`, `STN-18`)
- **A. Exact Equivalent Android Implementation:** Multi-session chat archive with `New chat` / `Clear chat` / search (`STN-02`); `Think deeper` toggle (`STN-03`); dedicated `Memory` & `Visual memories` manager (`STN-14`, `STN-15`); background chat compaction (`STN-16`); searchable `Skills` manager (`STN-17`); cancelable task timer card (`STN-18`).
- **B. Native Android Enhancement:** Keep `Memory` & `Chat` stored offline in **Room** (`v3` additive migration preserving all v1/v2 data) and include `MemoryFactEntity` + `SkillEntity` inside `BackupManager` v3 JSON export/import and optional user-signed-in Firestore sync.
- **C. Required Android APIs:** `androidx.room`, `kotlinx.coroutines`, `Firebase.ai`, `ActivityResultContracts.PickVisualMedia` (zero-permission photo selection), `BitmapFactory` (JPEG compression + EXIF strip), `BackHandler`.
- **D. Required User Permissions:** `INTERNET` (normal) for cloud AI inference; **zero storage permission** for Visual Memories (`PickVisualMedia` runs through Android's isolated system chooser).
- **E. Background Execution:** Compaction (`STN-16`) & memory extraction run inside `viewModelScope` (short user-initiated/chat-lifecycle coroutines). No persistent background daemon needed.
- **F. Offline Capability:** Full read/write/edit/delete/export of Chat History, Memory facts, Visual Memory album, and Skills works **100% offline**. AI-assisted summarization waits or falls back gracefully to deterministic local keyword matching when offline.
- **G. Online Service Dependency:** Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) via App Check when online.
- **H. Privacy & Security:** Never transmit raw EXIF GPS tags (strip on save); isolate cloud sync strictly under `users/{uid}/...` in `firestore.rules`; honor `memoryPaused` and `offlineOnly` toggles immediately.
- **I. Testing Procedure:** Add Robolectric migration test (`MIGRATION_2_3`), DAO CRUD unit tests for sessions/memories/skills, coroutine cancellation test (`STN-18`), and EXIF strip test on bitmap compression.
- **J. Known Limitations:** `VisualMemoryEntity` photos stay local on device (not uploaded to Firestore document limits); files >20 MB cannot be embedded inline directly without pre-compression/chunking.

### Group 2: Voice Assistant, Wake Word & AI Calling (`STN-05`, `STN-06`, `STN-07`, `STN-08`, `STN-09`, `STN-10`, `STN-11`, `STN-12`, `STN-13`)
- **A. Exact Equivalent Android Implementation:** Conversational Voice Hub screen (animated ARIA orb matching the Phase 01 visual brief: *ARIA / জি, বলুন। আমি শুনছি। / Voice Ready*), Dual Voice Mode (`New Live Conversation` vs `Classic Fast Command`), `Stay quiet` room guard, Hold-to-Talk Orb + Quick Settings Tile (`AriaTileService`) + `ACTION_ASSIST` + App Shortcuts, and Native Full-Screen Call-Style Reminders (`CallReminderActivity`).
- **B. Native Android Replacement for Desktop Hooks & Remote PC Relay:**
  - *Push-to-Talk hotkey (`STN-06`):* Replaced by hardware-friendly mobile entry points (**Quick Settings Tile** from lock screen/notification shade, **Digital Assistant role** long-press power/corner swipe, **Hold-to-Talk FAB**, **Notification action**). Avoid `SYSTEM_ALERT_WINDOW` floating bubbles by default to maintain clean UX and Play compliance.
  - *Stonic Remote PC Call (`STN-09`):* Instead of routing audio through Cloudflare to a Windows PC, LIFE AI runs directly on the user's Android phone — offering instant live hands-free voice calling and scheduled `CallReminderActivity` incoming calls anywhere, offline or online.
- **C. Required Android APIs:** `SpeechRecognizer`, `TextToSpeech`, `AudioRecord`, `AcousticEchoCanceler`, `TileService`, `NotificationCompat`, `Telecom`/`RingtoneManager` + `AudioAttributes.USAGE_ALARM`, optional `androidx.biometric:biometric` for owner verification fallback (`STN-11`).
- **D. Required User Permissions:** `RECORD_AUDIO` (runtime), `POST_NOTIFICATIONS` (runtime API 33+), `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE`, `USE_FULL_SCREEN_INTENT` (special access checked via `NotificationManager.canUseFullScreenIntent()` on Android 14+), `USE_BIOMETRIC`.
- **E. Background Execution:** Opt-in `AriaVoiceService` (`foregroundServiceType="microphone"`). Must ONLY be started from an explicit user interaction inside `MainActivity` or `AriaTileService` on Android 14+ (never auto-started silently on boot).
- **F. Offline Capability:** `AriaCommandBrain` voice parsing, Task/Routine/Alarm scheduling, `CallReminderActivity` TTS + local `SpeechRecognizer` (when device offline pack is installed) operate without internet.
- **G. Online Service Dependency:** Open-ended conversational speech + 78-language auto translation (`STN-12`) depend on `LifeAiAssistant` (`Firebase.ai`) and Google Speech Services when offline language models aren't downloaded.
- **H. Privacy & Security:** Never write raw PCM microphone audio to disk; display visible ongoing notification whenever `AriaVoiceService` captures mic audio; gate private memory disclosure behind `BiometricPrompt` if `Stay private` / lock is enabled (`STN-11`).
- **I. Testing Procedure:** Unit test EN/BN/AR + mixed-language `AriaCommandBrain` intent recognition; Robolectric test `AlarmScheduler` & `AriaVoiceService` permission/start guards; on-device manual matrix on Galaxy A54 (locked screen, Bluetooth earbuds, muted volume behavior).
- **J. Known Limitations:** Third-party Android apps cannot replicate always-on zero-power hardware DSP hotword engines (like "Hey Google" / Bixby); Android `SpeechRecognizer` doesn't expose raw speaker biometrics natively without custom TFLite audio inference.

### Group 3: OS Control, Device Health, Files & Document Analysis (`STN-20`, `STN-21`, `STN-22`, `STN-26`, `STN-27`)
- **A. Exact Equivalent Android Implementation:**
  - *App Launcher (`STN-20`):* Spoken `"Open Spotify / WhatsApp / YouTube"` resolved via `PackageManager` launcher query.
  - *Media Playback (`STN-21`):* Spoken `"Play [song]"` / `"Pause"` / `"Next"` via `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` and `AudioManager`.
  - *Device Health (`STN-22`):* Spoken `"How is my phone / battery / storage?"` backed by `BatteryManager`, `ActivityManager.MemoryInfo`, and `StatFs`.
  - *My Files (`STN-26`):* SAF Folder Access (`ACTION_OPEN_DOCUMENT_TREE`) + `MediaStore.Downloads` search + `DocumentFile` folder creation.
  - *Document Q&A (`STN-27`):* Photo Picker + SAF `OPEN_DOCUMENT` (PDF, DOCX, TXT, PNG/JPG) fed into `gemini-4-hydrogen` (using `PdfRenderer` / XML text extraction for large PDFs/DOCX).
- **B. Native Android Adaptation:** Strictly scoped-storage compliant (`My Files` UI shown in user brief infographic) instead of desktop raw drive traversal.
- **C. Required Android APIs:** `PackageManager`, `MediaStore`, `AudioManager`, `BatteryManager`, `ActivityManager`, `StatFs`, `DocumentsContract` / `DocumentFile`, `PdfRenderer`, `ActivityResultContracts.OpenDocument` / `OpenDocumentTree` / `PickVisualMedia`.
- **D. Required User Permissions:** Zero runtime storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `MANAGE_EXTERNAL_STORAGE` intentionally **omitted** per Play Policy). Manifest `<queries>` limited to launcher apps & media/messaging intents.
- **E. Background Execution:** None (runs synchronously or in foreground `viewModelScope` on user command).
- **F. Offline Capability:** App launch, media transport controls, device health diagnostics, and local SAF/MediaStore file browsing & folder creation work **100% offline**. AI document summarization requires internet.
- **G. Online Service Dependency:** Gemini multimodal inference for PDF/image/DOCX Q&A (`Firebase.ai`).
- **H. Privacy & Security:** Files stay on device; only the specific user-selected document or rendered page snippets are passed to Gemini when the user asks a question.
- **I. Testing Procedure:** Robolectric tests for `DeviceHealthHelper` telemetry & DOCX/PDF text chunk bounds; manual device verification of SAF URI persistence across app restarts.
- **J. Known Limitations:** Android **blocks** third-party apps from closing/force-stopping other apps (`Close Chrome` is not achievable safely on Android — ARIA clearly explains OS sandboxing); apps cannot index folders outside `MediaStore` unless the user grants a SAF directory once.

### Group 4: Reminders, Notifications, Exploration, Personalization & Security (`STN-23`, `STN-24`, `STN-25`, `STN-28`, `STN-29`, `STN-30`, `STN-31`, `STN-32`, `STN-33`, `STN-34`, `STN-35`)
- **A. Exact Equivalent Android Implementation:**
  - *Schedule & NL Reminders (`STN-23`):* Enhanced natural-language time parsing inside `AriaCommandBrain` creating `TaskEntity` + `AlarmScheduler` alarms + existing `CalendarScreen`.
  - *Privacy-Safe Proactive Nudges (`STN-24` replacement):* Opt-in local WorkManager/Alarm schedule & habit nudges instead of silent screen/webcam spying.
  - *Explore Hub & `Your World` (`STN-28`, `STN-35`):* 5th navigation item matching brief infographic (`Home | Explore | Mic | History | Profile`) hosting `Your World` 3 daily memory-based picks, `Around You` city/timezone weather (Open-Meteo), and replayable `Explore ARIA` guided tour.
  - *Security (`STN-33`, `STN-34`):* `BiometricPrompt` App Lock (`USE_BIOMETRIC`), granular Privacy switches (`Offline-Only Mode`, `Memory Auto-Learn`, `Always-Ready Mic`), and one-tap data export/wipe.
- **B. Native Android Advantage Over STONIC AI:** Native `AlarmManager` + `BootReceiver` + `CallReminderActivity` guarantees alarms and spoken briefings fire reliably even when the main app is closed or after device reboot (STONIC AI requires the desktop app to stay open for scheduled reminders).
- **C. Required Android APIs:** `AlarmManager`, `WorkManager`, `NotificationCompat`, `BiometricPrompt`, `ShortcutManagerCompat`, Jetpack Compose `Canvas`.
- **D. Required User Permissions:** `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `USE_BIOMETRIC`, `INTERNET`.
- **E. Background Execution:** `AlarmReceiver` (exact instant alarms) + `BootReceiver` (re-arms alarms on reboot/time-change) + `SyncWorker` (WorkManager constrained to `NetworkType.CONNECTED`).
- **F. Offline Capability:** Reminders, Calendar, Habits, Notes, Focus Timer, Biometric Lock, Backup/Restore work **100% offline**.
- **G. Online Service Dependency:** Daily `Your World` web digest & weather refresh require internet (stale cache shown cleanly offline).
- **H. Privacy & Security:** No GPS location requested for weather (uses user city or timezone country); `BiometricPrompt` hardware authentication stores zero passwords/faceprints inside app prefs.
- **I. Testing Procedure:** Robolectric tests for NL date parsing, reboot alarm rescheduling, and weather JSON parsing; manual Galaxy A54 lock-screen wake test.
- **J. Known Limitations:** Android 14+ requires users to grant `Alarms & Reminders` (`SCHEDULE_EXACT_ALARM`) and `Full-Screen Intent` (`USE_FULL_SCREEN_INTENT`) manually if revoked in system settings.

---

## 3. Mobile-First & Samsung Galaxy A54 Readiness Evaluation

| Mobile Condition | OS / OEM Behavior (Android 10–17 & Samsung One UI) | Required LIFE AI Architecture Mitigation |
|---|---|---|
| **Screen-Off & Doze Mode** | Android Doze defers background jobs/network and mutes normal notifications; Samsung One UI aggressively moves unused apps to *Sleeping Apps* / *Deep Sleeping Apps*. | Use `AlarmManager.setExactAndAllowWhileIdle()` for reminders/calls; keep `SyncWorker` battery-friendly via WorkManager; surface **Samsung Battery & Sleeping Apps Checklist** deep-linking to `ACTION_APPLICATION_DETAILS_SETTINGS` / battery settings. |
| **Background Operation** | Android 12+ restricts starting foreground services from background; Android 14+ requires explicit `foregroundServiceType="microphone"` and user-initiated launch. | Never start `AriaVoiceService` silently in `BootReceiver`; start only from visible tap (`Settings`/`Dashboard`/`AriaTileService`) with clear active notification + `Pause` action. |
| **Lock-Screen Interaction** | Lock screen blocks normal Activities; Android 14+ requires special `USE_FULL_SCREEN_INTENT` check for call-style UI when locked. | `CallReminderActivity` declares `showWhenLocked`, `turnScreenOn`, `showOnLockScreen`; graceful fallback to high-priority head-up Call notification with `Answer`/`Snooze`/`Dismiss` actions if FSI permission is revoked. |
| **Samsung Edge/One UI DND & Bixby** | Samsung DND silences non-alarm audio unless `USAGE_ALARM` is used; `ACTION_ASSIST` lets user pick ARIA over Bixby/Google Assistant. | Configure call alarm ringtone with `AudioAttributes.USAGE_ALARM`; register `ACTION_ASSIST` cleanly in `MainActivity`. |
| **Network Interruptions & Offline** | Mobile switching (Wi-Fi <-> 5G <-> Subway offline) breaks long streams and Firestore writes. | Room acts as Single Source of Truth; offline queue (`sync_queue`) persists mutations for `SyncWorker`; `AriaCommandBrain` keeps core voice tasks, schedule, health, and quick WhatsApp functional offline. |
| **Accessibility Restrictions** | Google Play strictly suspends apps using `AccessibilityService` to automate taps or auto-send WhatsApp messages. | **Zero** `AccessibilityService` usage. Use explicit Android Intents + user-confirmed previews. |
| **Multi-OEM Compatibility (Xiaomi MIUI, Oppo ColorOS, Vivo Funtouch, Infinix XOS)** | Aggressive OEM auto-start & background kill policies break scheduled alarms. | Combine `BootReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`) with a generic Settings **"Keep Reminders Reliable"** card linking to App Info & Notification/Alarm settings (`NotificationManager.canUseFullScreenIntent()`, `AlarmManager.canScheduleExactAlarms()`). |
