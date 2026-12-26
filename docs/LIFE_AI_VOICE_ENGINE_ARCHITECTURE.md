# LIFE AI — ARIA: Voice Engine Architecture (Phase 06)

**Status:** Implemented & locally verified (JVM/Robolectric tests, Lint, Debug APK)  
**Target Device:** Samsung Galaxy A54 (and compatible Android API 24–37 devices)  
**Application ID:** `com.aistudio.lifeai.kxrqvn` (`namespace = "com.example"`)  
**Scope Boundary:** User-initiated foreground voice assistant only. Always-on background wake-word (`"আরিয়া!"`) is **not** implemented in Phase 06 and belongs to Phase 07.

## 1. End-to-End Voice Pipeline

```text
User taps Mic Orb (VoiceAssistantScreen)
  └─► Runtime RECORD_AUDIO permission check
        └─► LifeAiViewModel.startVoiceConversation()
              ├─► Guards: permission granted, !isRequestInFlight, SpeechRecognizer available
              ├─► VoiceAssistantManager.stopSpeaking()
              └─► VoiceAssistantManager.startVoiceSession(...)
                    ├─► Android SpeechRecognizer (sessionId-isolated)
                    ├─► onRmsChanged -> VoiceEngineUtils.normalizeRmsDb -> real rmsHistory waveform
                    ├─► onPartialResults -> live transcript card
                    └─► onResults -> duplicate cooldown check (1,500 ms)
                          └─► LifeAiViewModel.sendAiMessage(prompt, fromVoice = true)
                                ├─► Persists user message in Room (chat_messages)
                                ├─► AriaCommandBrain.processUserInput (offline-first intents)
                                └─► LifeAiAssistant.streamReply (Gemini / cloud fallback when not local)
                                      └─► Persists assistant reply in Room (chat_messages)
                                            └─► VoiceAssistantManager.speakWithCallbacks(...)
                                                  ├─► Android TextToSpeech (installed locale voice)
                                                  ├─► UtteranceProgressListener -> SPEAKING / IDLE / ERROR
                                                  └─► Optional foreground-only turn loop if enabled
```

## 2. Core Components

| File | Responsibility |
| --- | --- |
| `app/src/main/java/com/example/reminder/VoiceEngineModels.kt` | Defines `VoiceEngineState`, `TtsLanguageStatus`, `TtsVoiceOption`, `VoiceLanguageAvailability`, `SpeechErrorInfo`, `VoiceSessionUiState`, and pure utility functions in `VoiceEngineUtils`. |
| `app/src/main/java/com/example/reminder/VoiceAssistantManager.kt` | Encapsulates Android `SpeechRecognizer` and `TextToSpeech` with `AtomicLong` session ID isolation, `AtomicBoolean` single-result delivery, bounded TTS init queue, honest voice/language queries, and backward-compatible legacy APIs used by `AriaVoiceService` and `CallReminderActivity`. |
| `app/src/main/java/com/example/ui/LifeAiViewModel.kt` | Exposes `voiceState: StateFlow<VoiceSessionUiState>`, coordinates permissions, STT sessions, duplicate transcript suppression, shared AI routing (`sendAiMessage`), TTS playback callbacks, language switches (clearing stale `selectedVoiceName`), and cleanup in `onCleared()`. |
| `app/src/main/java/com/example/ui/screens/VoiceAssistantScreen.kt` | Dedicated Jetpack Compose voice experience with dark/light/RTL support, state badge, RMS-reactive avatar orb, live waveform, transcript/reply cards, language chips with honest TTS availability indicators, text fallback, and Voice Settings modal bottom sheet. |
| `app/src/main/java/com/example/ui/screens/VoiceStrings.kt` | Localized copy (`bn`, `en`, `ar`) for all Phase 06 voice UI labels, errors, permission rationales, privacy notices, and Phase 06 boundary notices. |

## 3. State Machine (`VoiceEngineState`)

- `IDLE`: Ready; mic inactive; waveform stays flat.
- `LISTENING`: Real Android `SpeechRecognizer` session active; waveform reflects live normalized `onRmsChanged` values; partial transcripts update in real time.
- `PROCESSING`: Final utterance submitted to `AriaCommandBrain` / `LifeAiAssistant`; primary orb disabled to prevent overlapping turns.
- `SPEAKING`: Real `TextToSpeech` `UtteranceProgressListener.onStart` fired; user can stop playback immediately.
- `ERROR`: Localized error with `errorRetryable` flag controlling whether the Retry action appears.
- `UNAVAILABLE`: Speech recognition service or required language pack is unavailable on the device; text fallback remains usable.

## 4. Concurrency & Safety Guards

- **Session isolation:** Each `startVoiceSession` increments `sessionCounter` and tracks `activeSessionId`; stale callbacks from cancelled or replaced sessions are ignored.
- **Single-result delivery:** `resultDelivered = AtomicBoolean(false)` prevents duplicate `onResults` / `onError` emission per session.
- **Duplicate transcript suppression:** `VoiceEngineUtils.shouldIgnoreDuplicateTranscript` blocks blank inputs and identical transcripts arriving within a `1,500 ms` cooldown window.
- **Lifecycle safety:** `VoiceAssistantScreen` uses `rememberUpdatedState(voiceState.engineState)` inside its `LifecycleEventObserver` so `ON_PAUSE` always cancels active listening rather than reading a stale state. `LifeAiViewModel.onCleared()` cancels `activeAiRequestJob` and shuts down `VoiceAssistantManager`.
- **Legacy compatibility:** Existing callers (`AriaVoiceService`, `CallReminderActivity`) continue using preserved `speak`, `startListening`, `stopListening`, `shutdown`, and `isLanguageVoiceInstalled` signatures.

## 5. Entry Points

- `DashboardScreen`: `ARIA Voice` quick action pill (`testTag = "quick_voice_assistant"`, `Icons.Rounded.Mic`).
- `AiAssistantSheet`: Header microphone shortcut (`testTag = "ai_open_voice_screen_button"`).
- `MainActivity`: Handles `AriaVoiceService.ACTION_OPEN_ARIA` and `Intent.ACTION_ASSIST` intents by opening `VoiceAssistantScreen`, and routes `BackHandler` to cancel any active session before closing the screen.

## 6. Known Limitations

- Foreground-only `continuousTurnEnabled` checks `RECORD_AUDIO` and `isRequestInFlight` after TTS finishes; if a user leaves the screen **while** `SPEAKING` (not `LISTENING`), TTS playback may finish in the background and should be additionally gated by a foreground flag before enabling continuous mode broadly.
- Live hardware behavior on Samsung Galaxy A54 (acoustic echo cancellation, Google Speech Services packs, Samsung/Google TTS voices) cannot be verified in this headless container.
