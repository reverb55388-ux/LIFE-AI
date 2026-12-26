# LIFE AI — ARIA: Background Foreground Service Guide (Phase 07)

**Service Class:** `com.example.reminder.AriaVoiceService`  
**Manifest Declaration:** `android:foregroundServiceType="microphone"`, `android:exported="false"`

## 1. Declared Manifest Permissions (`AndroidManifest.xml`)

Verified via `aapt2 dump permissions` on `app/build/outputs/apk/debug/app-debug.apk`:
- `android.permission.RECORD_AUDIO` (runtime)
- `android.permission.FOREGROUND_SERVICE` (install-time)
- `android.permission.FOREGROUND_SERVICE_MICROPHONE` (install-time)
- `android.permission.POST_NOTIFICATIONS` (runtime on Android 13+)
- `android.permission.RECEIVE_BOOT_COMPLETED` (install-time)
- `android.permission.INTERNET` (install-time)

## 2. Service Actions & Handoff Protocol

| Action | Behavior |
| --- | --- |
| Default start | Validates `RECORD_AUDIO` and opt-in toggles -> `STARTING` -> `startForeground(..., FOREGROUND_SERVICE_TYPE_MICROPHONE)` -> initializes `AudioRecord` -> `LISTENING`. |
| `ACTION_STOP` | Sets `backgroundListeningEnabled = false`, marks `WakeWordController.markStopped()`, removes foreground notification, stops service (`START_NOT_STICKY`). |
| `ACTION_PAUSE_FOR_TURN` | Stops `AudioRecord` temporarily while Phase 06 `VoiceAssistantScreen` captures the user's command or speaks the reply, preventing dual-microphone `ERROR_AUDIO` conflicts on Samsung Galaxy A54. |
| `ACTION_RESUME_AFTER_TURN` | Re-verifies `RECORD_AUDIO` and resumes local VAD monitoring if background listening remains enabled. |

## 3. Notifications

- **Persistent Foreground Channel (`life_ai_aria_voice_service`, `IMPORTANCE_LOW`):**
  - Shows honest live status (`"Listening for \"আরিয়া!\""`, `"ARIA active — handling your command..."`, or `"জি, বলুন। আমি শুনছি।"`).
  - Ongoing, `onlyAlertOnce = true`, `VISIBILITY_PUBLIC`.
  - Actions: **Talk to ARIA** (opens `VoiceAssistantScreen`) and **Stop Listening** (`ACTION_STOP`).
- **Wake Activation Fallback Channel (`life_ai_aria_wake_alert`, `IMPORTANCE_HIGH`):**
  - Posted when `"আরিয়া!"` matches so the user has an instant 1-tap shortcut even if Android 10–15 blocks background activity launch.

## 4. Error & Restriction Handling

- **Missing/Revoked `RECORD_AUDIO`:** Detected both in `onStartCommand` and on every VAD loop iteration, plus `SecurityException` catch. Calls `stopForPermissionRevoked()`, sets `backgroundListeningEnabled = false`, marks `PERMISSION_REQUIRED`, and stops cleanly.
- **`ForegroundServiceStartNotAllowedException` (Android 12+):** Caught explicitly; sets `ERROR` with honest explanation telling the user to open LIFE AI to start listening.
- **`AudioRecord` Initialization / Resume Failure:** Marks `ERROR`, removes foreground notification, and calls `stopSelf()` so the UI never shows a false `LISTENING` badge.
- **Process Death & Reboot:** `BootReceiver` does **not** attempt silent `startForegroundService(MICROPHONE)` from `BOOT_COMPLETED` (forbidden on Android 14+). Instead, if `backgroundListeningEnabled` was previously on, it resets `WakeWordController` to `DISABLED` and posts a low-noise tap-to-resume notification (`postRebootResumeNotice`).

## 5. Manual Verification Checklist (Samsung Galaxy A54)

1. Enable Wake Word + Background Listening in Settings -> confirm Android mic privacy indicator + persistent notification appear.
2. Tap **Stop Listening** in the notification shade -> confirm notification disappears, indicator turns off, and UI switches to `DISABLED`.
3. Revoke Microphone in App Settings while active -> confirm service stops immediately and UI displays `PERMISSION_REQUIRED`.
4. Reboot phone -> confirm app does not crash with `ForegroundServiceStartNotAllowedException` and displays the tap-to-resume notification.
