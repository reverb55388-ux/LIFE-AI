# LIFE AI — ARIA: Phase 07 Readiness Report

**Phase 06 Status:** Complete & verified locally (unit/Robolectric tests, Lint, Debug APK)  
**Phase 07 Status:** **NOT STARTED** (awaiting explicit user approval)

## 1. Phase 06 Boundary Confirmation

The following Phase 07 capabilities were intentionally **excluded** from Phase 06:
- Always-on background wake-word detection (`"আরিয়া!"` / `"ARIA"`).
- Continuous background microphone capture outside active user-initiated sessions.
- Offline neural wake-word model bundling (e.g., Porcupine / Vosk / custom TFLite).
- Automated starting of `AriaVoiceService` as a persistent hotword daemon.

## 2. What Phase 06 Prepared for Phase 07

- Clean, tested `VoiceEngineState` machine and `VoiceSessionUiState` contract in `VoiceEngineModels.kt`.
- Session-isolated `VoiceAssistantManager` safe for handoff once a wake-word triggers `ACTION_OPEN_ARIA`.
- Honest multilingual STT/TTS availability detection (`bn`, `en`, `ar`) and localized error handling (`VoiceEngineUtils.mapSpeechError`).
- Lifecycle-safe `VoiceAssistantScreen` and `LifeAiViewModel` voice pipeline wired into `AriaCommandBrain`, `LifeAiAssistant`, and Room `chat_messages`.
- `MainActivity` already handles `AriaVoiceService.ACTION_OPEN_ARIA` and `Intent.ACTION_ASSIST`.

## 3. Recommended Pre-Phase-07 Action Items

1. **Physical Device Validation (Samsung Galaxy A54):**
   - Install `app/build/outputs/apk/debug/app-debug.apk` and test Bengali, English, and Arabic STT + TTS end-to-end.
   - Verify Google Speech Services and Android TTS voice packs installed on the device.
2. **Tighten Foreground Guard for `continuousTurnEnabled`:**
   - Add an explicit `voiceScreenForeground: Boolean` flag in `LifeAiViewModel` (set on `ON_RESUME` / cleared on `ON_PAUSE`) so `SPEAKING -> autoResumeAfterDone` cannot trigger a new listening session if the user navigates away while ARIA is still speaking.
3. **Architecture Decisions Required Before Phase 07:**
   - Choose wake-word engine strategy (free/offline keyword spotter such as Vosk/TFLite vs. licensed SDK like Porcupine) and confirm license/APK size constraints.
   - Confirm battery/OEM handling policy for Samsung One UI background execution and prominent foreground-service notification UX.
   - Confirm whether `AriaVoiceService` should remain strictly opt-in behind a dedicated user toggle and privacy notice.
   - Ensure Google Play policy compliance for `FOREGROUND_SERVICE_MICROPHONE` (user-initiated, visible ongoing notification, instant mute/stop control).
4. **CI Verification:**
   - Push the latest changes from AI Studio to `amarchandinaesaba-cmyk/LIFE-AI` and verify `.github/workflows/android-apk.yml` completes green with the `GOOGLE_SERVICES_JSON` secret configured.
