# LIFE AI — ARIA: Wake Word Architecture (Phase 07)

**Status:** Implemented & verified locally (unit/Robolectric tests, Lint, Debug APK)  
**Application ID:** `com.aistudio.lifeai.kxrqvn` (`namespace = "com.example"`)  
**Wake Phrase:** `"আরিয়া!"` (with Bengali/English/Arabic pronunciation variants)  
**Wake Response:** `"জি, বলুন। আমি শুনছি।"` (Bengali; localized equivalents for English/Arabic)  
**Primary Device Target:** Samsung Galaxy A54 (API 24–37)

## 1. End-to-End Architecture

```text
User enables Wake Word & Background Listening (SettingsScreen -> WakeWordControlCard)
  └─► RECORD_AUDIO permission check
        └─► LifeAiViewModel.setBackgroundListeningEnabled(true)
              ├─► Persists opt-in flags in WakeWordPreferences (SharedPreferences)
              ├─► Updates Room PreferencesEntity.alwaysListeningEnabled
              └─► AriaVoiceService.start(context)
                    ├─► WakeWordController.markStarting(...)
                    ├─► startForeground(NOTIFICATION_ID, ..., FOREGROUND_SERVICE_TYPE_MICROPHONE)
                    ├─► AudioRecord (16 kHz Mono PCM16, local-only energy VAD)
                    │     └─► 3 consecutive frames > computeVadThreshold(sensitivity)
                    │           └─► Stops AudioRecord temporarily (avoids mic conflict)
                    │                 └─► Short-window SpeechRecognizer phrase verification
                    │                       └─► WakeWordMatcher.matchesWakePhrase(phrase)
                    │                             ├─► Cooldown check (6,000 ms)
                    │                             ├─► WakeWordController.markWakeWordDetected(...)
                    │                             ├─► Persistent notification + fallback high-priority alert
                    │                             ├─► VoiceAssistantManager.speak("জি, বলুন। আমি শুনছি।")
                    │                             └─► Launches MainActivity (ACTION_OPEN_ARIA, EXTRA_WAKE_WORD_TRIGGERED)
                    │                                   └─► VoiceAssistantScreen + Phase 06 command capture
                    │                                         └─► AriaCommandBrain / LifeAiAssistant -> TTS
                    │                                               └─► AriaVoiceService.resumeAfterActiveTurn()
                    └─► Returns to LISTENING (only while foreground service + mic permission are active)
```

## 2. Core Modules

| File | Responsibility |
| --- | --- |
| `app/src/main/java/com/example/reminder/WakeWordModels.kt` | Defines the 8 honest `WakeWordState` values, `WakeWordEngineType`, `WakeWordUiState`, `WakeWordMatcher` (Unicode NFC normalization, Bengali/EN/AR variants, false-positive blacklist, sensitivity math, cooldown guard, `resolveHonestState`), and `WakeWordController` singleton `StateFlow`. |
| `app/src/main/java/com/example/reminder/WakeWordPreferences.kt` | Local-only SharedPreferences store for opt-in `wakeWordEnabled` (default `false`), `backgroundListeningEnabled` (default `false`), `sensitivity` (`0.1f..1.0f`, default `0.55f`), and `lastActivationMs`. |
| `app/src/main/java/com/example/reminder/AriaVoiceService.kt` | Android Foreground Service (`FOREGROUND_SERVICE_TYPE_MICROPHONE`) running local PCM VAD + on-demand phrase verifier with turn pause/resume handoff, permission-revocation monitoring, cooldown protection, and Android 12+/14+ start-restriction handling. |
| `app/src/main/java/com/example/reminder/AriaTileService.kt` | Quick Settings tile reflecting live `WakeWordController.state.value.state == LISTENING`. |
| `app/src/main/java/com/example/reminder/BootReceiver.kt` | Respects Android 14+ boot microphone FGS restrictions by posting a tap-to-resume notice instead of illegally starting the mic silently. |
| `app/src/main/java/com/example/ui/LifeAiViewModel.kt` | Exposes `wakeState`, adds `voiceScreenForeground` guard (fixing Phase 06 follow-up), handles `setWakeWordEnabled`, `setBackgroundListeningEnabled`, `setWakeWordSensitivity`, `handleWakeWordTrigger`, and permission revocation checks. |
| `app/src/main/java/com/example/ui/screens/WakeWordControlCard.kt` | `WakeWordControlCard` (Settings) and compact `WakeWordStatusBanner` (Voice Assistant Screen). |
| `app/src/main/java/com/example/ui/screens/WakeWordStrings.kt` | Localized `bn`/`en`/`ar` copy covering all 8 states, engine disclosure, privacy notice, and Samsung Galaxy A54 battery tip. |

## 3. Real UI States (`WakeWordState`)

1. `DISABLED` — Service stopped or user opted out.
2. `STARTING` — Service starting foreground notification & initializing `AudioRecord`.
3. `LISTENING` — `AudioRecord` actively initialized and running inside the foreground service with `RECORD_AUDIO` granted.
4. `WAKE_WORD_DETECTED` — `"আরিয়া!"` (or variant) matched and cooldown passed.
5. `PROCESSING` — Active Phase 06 AI command processing.
6. `SPEAKING` — Active Phase 06 TTS response playback.
7. `ERROR` — OS blocked start, `AudioRecord` failed, or speech service unavailable.
8. `PERMISSION_REQUIRED` — `RECORD_AUDIO` missing or revoked; service immediately stops.

`WakeWordMatcher.resolveHonestState(...)` enforces that `LISTENING` is **never** displayed unless `serviceRunning && micPermissionGranted && (wakeWordEnabled || backgroundListeningEnabled)`.
