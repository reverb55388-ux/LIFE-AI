# LIFE AI — ARIA: Text-to-Speech Specification (Phase 06)

## 1. Engine & Initialization

Text-to-Speech (TTS) uses Android's native `android.speech.tts.TextToSpeech` managed by `VoiceAssistantManager.kt`.

### Manifest Visibility (`AndroidManifest.xml`)
```xml
<queries>
    <intent>
        <action android:name="android.intent.action.TTS_SERVICE" />
    </intent>
</queries>
```

### Safe Initialization & Bounded Queue
- `TextToSpeech(appContext)` initializes asynchronously and reports completion via `setOnTtsInitializedListener`, triggering `LifeAiViewModel.refreshVoiceCapabilities()`.
- Calls issued before TTS finishes initializing are placed in `pendingSpeakActions` (bounded to at most 2 pending actions so stale utterances never pile up).
- Calling `stopSpeaking()` or `shutdown()` clears `pendingSpeakActions` and invalidates `activeUtteranceId`.

## 2. Honest Language & Voice Availability

LIFE AI never promises or fabricates voices that are not installed on the device.

`VoiceEngineUtils.mapTtsAvailability(code)` maps Android's `isLanguageAvailable(locale)` directly:
- `>= TextToSpeech.LANG_AVAILABLE` -> `TtsLanguageStatus.INSTALLED`
- `TextToSpeech.LANG_MISSING_DATA` -> `TtsLanguageStatus.MISSING_DATA`
- `TextToSpeech.LANG_NOT_SUPPORTED` -> `TtsLanguageStatus.NOT_SUPPORTED`
- Other / uninitialized -> `TtsLanguageStatus.UNKNOWN`

`VoiceAssistantManager.getAvailableVoicesForLanguage(languageCode)`:
- Filters `engine.voices` strictly to matching `locale.language` so voices from another language are never silently substituted.
- Formats each entry with `VoiceEngineUtils.formatVoiceLabel`: `"<localeTag> • <Male|Female|System> (<Offline|Online>) [<shortCode>]"`.
- Sorts offline voices first, then highest `quality`.

## 3. Gender Preference & Selection Policy

`VoiceEngineUtils.selectBestVoiceOption(voices, preferredVoiceName, preferredGender)`:
1. Returns `null` if no device voices exist for the language.
2. Honors explicit user-selected `preferredVoiceName` if still present in the device list.
3. Otherwise selects the best offline-first, highest-quality voice whose `inferredGender` matches `preferredGender` (`MALE_HINTS` / `FEMALE_HINTS` token inspection).
4. Falls back to the best available offline-first voice for the same language.
5. Only when no specific `android.speech.tts.Voice` object is selected does `VoiceAssistantManager` apply a subtle pitch multiplier (`0.88f` male / `1.08f` female), clamped to `[0.5f, 2.0f]`.

When `updateLanguage()` runs in `LifeAiViewModel`, any previously selected `selectedVoiceName` is cleared so a voice from an old language is never requested for the new language.

## 4. Playback Controls & Limits

- **Utterance truncation:** Input text is trimmed and capped at `1,200` characters (`cleanText.take(1_200)`) before calling `engine.speak(..., QUEUE_FLUSH, null, utteranceId)`.
- **Callbacks:** `UtteranceProgressListener` compares `uid == activeUtteranceId` to ignore stale completion/error callbacks from interrupted utterances.
- **Speed & Pitch sliders:** Adjustable in the Voice Settings sheet (`0.6f..1.5f` speed, `0.7f..1.4f` pitch) and clamped to `[0.5f, 2.0f]` when passed to the engine.
- **Stop / Replay:** `VoiceAssistantScreen` offers Stop (`voice_stop_tts_button`) while speaking and Replay (`voice_replay_button`) when idle/finished.
- **System Settings Shortcut:** Voice Settings includes an `Android TTS Settings` button opening `com.android.settings.TTS_SETTINGS` (falling back to app details settings if unavailable).

## 5. Missing Data Handling

If `isLanguageAvailable` returns `LANG_MISSING_DATA` or `LANG_NOT_SUPPORTED`:
- No silent fallback to English is performed.
- A localized error message (`bn`, `en`, `ar`) explains that the device voice pack is missing and directs the user to Android TTS Settings.
