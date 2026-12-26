# LIFE AI — ARIA: Phase 08 Readiness Report

**Phase 07 Status:** Complete & verified locally (33/33 unit/Robolectric tests, 0 Lint errors, Debug APK built & verified)  
**Phase 08 Status:** **NOT STARTED** (awaiting explicit user approval)

## 1. Phase 07 Deliverables Verified

- Real wake-word detection architecture for `"আরিয়া!"` with Bengali/English/Arabic variants and false-positive filtering (`WakeWordModels.kt`, `WakeWordPreferences.kt`).
- Compliant foreground microphone service (`AriaVoiceService.kt`) with persistent notification, `Stop Listening` action, Android 14+ boot safety (`BootReceiver.kt`), and live Quick Settings tile (`AriaTileService.kt`).
- Seamless pause/resume handoff into Phase 06 `VoiceAssistantScreen` and `LifeAiViewModel` (`voiceScreenForeground` guard included).
- Dedicated `WakeWordControlCard` (Settings) and `WakeWordStatusBanner` (Voice Screen) reporting all 8 real `WakeWordState` values honestly.
- 10 new automated Phase 07 tests (`WakeWordEngineTest.kt`) + all 8 Phase 07 documentation files in `docs/`.

## 2. Recommended Next Checks Before Starting Phase 08

1. **Physical Samsung Galaxy A54 Testing:** Validate foreground/minimized/screen-off wake detection, One UI battery stats, Bengali `"আরিয়া!"` pronunciation accuracy, false wake rate, and permission revocation recovery.
2. **Optional KWS Model Upgrade Decision:** Confirm whether to stay on the zero-size local VAD + `SpeechRecognizer` verifier or bundle a quantized Apache 2.0 `sherpa-onnx` Bengali Zipformer KWS model (~15–45 MB APK increase).
3. **Minor Lint Cleanup:** Switch 4 `SharedPreferences.edit()` calls in `WakeWordPreferences.kt` and 3 `Uri.parse` calls in `SettingsScreen.kt` to Android KTX helpers when convenient.
4. **GitHub Actions Push:** Push from AI Studio to `amarchandinaesaba-cmyk/LIFE-AI` with `GOOGLE_SERVICES_JSON` configured in GitHub Secrets so remote CI runs and uploads the artifact.
