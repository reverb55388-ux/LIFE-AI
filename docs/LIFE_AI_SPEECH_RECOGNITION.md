# LIFE AI — ARIA: Speech Recognition Specification (Phase 06)

## 1. Implementation Overview

Speech-to-Text (STT) uses Android's native `android.speech.SpeechRecognizer` inside `VoiceAssistantManager.kt` (`startVoiceSession`). No external paid STT SDK or custom audio recording pipeline is introduced.

### Manifest Visibility (`AndroidManifest.xml`)
Android 11+ package visibility for speech services is declared via:
```xml
<queries>
    <intent>
        <action android:name="android.speech.RecognitionService" />
    </intent>
</queries>
```

### Recognizer Intent Configuration
```kotlin
Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.bcp47)
    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
}
```

## 2. Multilingual Support

| Language | Enum | BCP-47 Tag | Localized UI & Error Support |
| --- | --- | --- | --- |
| Bengali | `AppLanguage.BENGALI` | `bn-BD` (from `AppLanguage.bcp47`) | Full |
| English | `AppLanguage.ENGLISH` | `en-US` (from `AppLanguage.bcp47`) | Full |
| Arabic | `AppLanguage.ARABIC` | `ar-SA` (from `AppLanguage.bcp47`) | Full (RTL UI supported) |

Actual recognition accuracy and offline availability depend entirely on the speech recognition engine and language packs installed on the user's device (e.g., Google Speech Services on Samsung Galaxy A54).

## 3. Real Audio Energy (RMS) Normalization

`VoiceEngineUtils.normalizeRmsDb(rmsdB: Float)` maps `onRmsChanged` values strictly into `[0f, 1f]`:
- `NaN`, `+Infinity`, `-Infinity` -> `0f`
- `<= -2f dB` (ambient silence) -> `0f`
- `4f dB` -> `0.5f`
- `>= 10f dB` (loud speech) -> `1f`

The 28-sample sliding window `rmsHistory` in `VoiceSessionUiState` is updated **only** while `engineState == VoiceEngineState.LISTENING` and reset to zeros when listening ends, errors, or is cancelled.

## 4. Partial & Final Transcripts

- `onPartialResults`: Extracts the top non-blank recognition hypothesis and updates `partialTranscript` live without submitting to the AI engine.
- `onResults`: Extracts the top hypothesis, destroys the recognizer instance cleanly, resets `rmsLevel` / `rmsHistory`, and invokes `onFinalResult`. Blank results are mapped to `SpeechRecognizer.ERROR_NO_MATCH`.
- Duplicate guard: `VoiceEngineUtils.shouldIgnoreDuplicateTranscript` suppresses identical transcripts received within `1,500 ms` of the previous accepted submission.

## 5. Error Mapping (`VoiceEngineUtils.mapSpeechError`)

Every error code returns a `SpeechErrorInfo(code, message, isUnavailable, isRetryable)` localized in `bn`, `en`, and `ar`:

| Error Code | `isUnavailable` | `isRetryable` | User Guidance |
| --- | --- | --- | --- |
| `ERROR_INSUFFICIENT_PERMISSIONS` | `false` | `false` | Explains `RECORD_AUDIO` access is required |
| `ERROR_NETWORK`, `ERROR_NETWORK_TIMEOUT` | `false` | `true` | Prompts checking connectivity or using text input |
| `ERROR_AUDIO` | `false` | `true` | Suggests checking if another app holds the mic |
| `ERROR_NO_MATCH` | `false` | `true` | Asks user to speak clearly and retry |
| `ERROR_SPEECH_TIMEOUT` | `false` | `true` | Tells user no speech was detected in time |
| `ERROR_RECOGNIZER_BUSY` | `false` | `true` | Advises retrying after a moment |
| `ERROR_LANGUAGE_NOT_SUPPORTED`, `ERROR_LANGUAGE_UNAVAILABLE` | `true` | `false` | Honestly reports missing/unsupported device pack and mentions Android Speech settings |
| `ERROR_SERVER` | `false` | `true` | Temporary server error; retry |
| Any other code | `false` | `true` | Displays code honestly and allows retry |

## 6. Device Unavailable & Fallback

When `SpeechRecognizer.isRecognitionAvailable(context)` returns `false`:
- `engineState` transitions to `VoiceEngineState.UNAVAILABLE`.
- A warning banner (`voice_stt_unavailable_banner`) is displayed.
- The text fallback field (`voice_text_fallback_input`) remains active so the user can keep interacting with ARIA.

## 7. Control Actions

- `stopListeningAndSubmit()` calls `speechRecognizer?.stopListening()` to finalize capture.
- `cancelVoiceSession()` resets `activeSessionId = 0L`, calls `cancel()`, destroys the recognizer, stops any active TTS, and resets state to `IDLE` (or `UNAVAILABLE`).
