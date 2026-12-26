# LIFE AI — ARIA: Wake Word Privacy & User Control Report (Phase 07)

## 1. Core Privacy Rules Enforced in Code

- **Strict Opt-In Defaults:** Both `wakeWordEnabled` and `backgroundListeningEnabled` default to `false` in `WakeWordPreferences.kt`.
- **No Covert Recording:** Listening starts solely through explicit user interaction and displays an ongoing, visible Android foreground notification (`"LIFE AI — ARIA"`) plus Android's system green microphone privacy indicator.
- **Zero Audio File Storage:** `AriaVoiceService` reads PCM16 buffers purely in transient RAM (`ShortArray`) to calculate average amplitude and discards them immediately. No `.wav`, `.pcm`, `.mp3`, or audio blobs are written to disk, Room, or Firebase.
- **No Audio Analytics or Telemetry:** No microphone metadata, noise logs, or voice fingerprints are collected or uploaded.
- **No Continuous Cloud Audio Streaming:** Local PCM energy VAD runs completely on-device. `SpeechRecognizer` is invoked only on short bursts after loud speech frames cross the user's sensitivity threshold.
- **Immediate Revocation Stop:** If `RECORD_AUDIO` is revoked in Android Settings, both `AriaVoiceService`'s loop and `LifeAiViewModel.refreshWakeWordStatus()` immediately stop the service, set `backgroundListeningEnabled = false`, and transition to `PERMISSION_REQUIRED`.
- **Instant User Controls:**
  - `Wake Word` ON/OFF switch (`wake_word_switch`)
  - `Background Listening` ON/OFF switch (`background_listening_switch`)
  - `Sensitivity` slider (`wake_sensitivity_slider`)
  - `Stop Listening` button inside Settings (`wake_stop_button`), Voice screen banner (`voice_wake_banner_stop`), and persistent notification shade (`ACTION_STOP`).

## 2. Residual Privacy Note

When the local VAD gate triggers short-window verification via Android `SpeechRecognizer`, whether that recognition audio stays on-device or touches Google's speech servers depends on the user's installed Android Speech Services language pack (`bn-BD`, `en-US`, `ar-SA`). Users who require strict 100% air-gapped verification should install offline speech packs or await a bundled offline `sherpa-onnx` KWS model.
