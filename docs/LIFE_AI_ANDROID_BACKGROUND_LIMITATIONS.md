# LIFE AI — ARIA: Android Background & Lock-Screen Limitations (Phase 07)

LIFE AI honestly documents what Android and Samsung One UI permit vs. restrict. Universal lock-screen or force-stopped wake-word operation is **not** promised.

## 1. Capability Matrix

| Scenario | Expected Behavior in Phase 07 | OS / OEM Constraint |
| --- | --- | --- |
| **App in foreground** | Works reliably when `RECORD_AUDIO` granted and service enabled. | `AriaVoiceService` pauses `AudioRecord` during Phase 06 active voice turns to prevent mic contention. |
| **App minimized (Recents)** | Continues running via `FOREGROUND_SERVICE_MICROPHONE` with ongoing notification. | Samsung One UI may sleep the app unless Battery is set to Unrestricted. |
| **Screen off (not force-stopped)** | Continues until Android Doze / OEM battery manager pauses CPU or audio capture. | No wake lock is permanently abused; actual reliability depends on battery mode on Galaxy A54. |
| **Device locked** | Notification and Quick Settings tile (`AriaTileService`) remain visible; wake reply plays via TTS if service is alive. | Android 10–15 often blocks automatic background activity launch over the lock screen; a high-priority fallback notification is posted so the user can tap once. |
| **Service interrupted / mic taken by call** | `AudioRecord` error or `SecurityException` triggers clean stop/error state (`ERROR` or `PERMISSION_REQUIRED`). | Never displays fake `LISTENING` status. |
| **App force-stopped / process terminated** | Stops completely. | Android blocks restarting force-stopped apps until the user explicitly opens them again. |
| **Device restarted (`BOOT_COMPLETED`)** | Does **not** silently start microphone service. Posts a tap-to-resume notification if user previously opted in. | Android 14+ (API 34+) prohibits starting `microphone` foreground services from `BOOT_COMPLETED`. |

## 2. Built-in Fallbacks When Background Listening Is Restricted

- **Persistent Notification (`Talk to ARIA` action):** Opens `VoiceAssistantScreen` directly.
- **Quick Settings Tile (`AriaTileService`):** 1-tap launch from the notification shade (including lock-screen shade on supported configurations).
- **Dashboard `ARIA Voice` Shortcut:** Immediate manual launch (`Icons.Rounded.Mic`).
- **Assistant Intent (`Intent.ACTION_ASSIST`):** Opens `VoiceAssistantScreen` directly.
- **Text Fallback Input:** Full interaction even if microphone permission is denied or speech service is unavailable.
