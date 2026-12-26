# LIFE AI — ARIA: Battery & Resource Optimization Report (Phase 07)

**Important Notice:** Continuous background microphone monitoring **always consumes battery**. LIFE AI does **not** claim zero battery usage.

## 1. Implemented Optimizations

1. **Local PCM Energy Gate (VAD) Before Speech Recognition:**
   - Reads 16 kHz Mono PCM16 frames locally and checks average absolute amplitude before touching `SpeechRecognizer`.
   - Avoids keeping `SpeechRecognizer` active continuously, cutting CPU spikes, radio wakeups, and thermal load.
2. **Configurable Sensitivity Slider (`0.1f..1.0f`):**
   - Lower sensitivity raises the amplitude threshold (up to `2,240`), reducing unnecessary verifier triggers in noisy rooms.
3. **Throttled UI Telemetry:**
   - `WakeWordController.updateRms(...)` is throttled to at most once every `180 ms` to avoid flooding Jetpack Compose recompositions.
4. **Activation Cooldown (`6,000 ms`):**
   - `WakeWordMatcher.isCooldownActive` prevents tight re-trigger loops and overlapping `SpeechRecognizer` / TTS sessions.
5. **Bounded Sleep Loops & Proper Release:**
   - Uses coroutine `delay(250L)` while paused for an active voice turn, `delay(4_200L)` bounded wait for phrase verification, and always stops/releases `AudioRecord` in `finally` and shuts down `VoiceAssistantManager` in `onDestroy()`.
6. **Zero Permanent WakeLock / Zero Continuous Upload:**
   - `AriaVoiceService` does not hold a permanent `PARTIAL_WAKE_LOCK` and never uploads background audio streams over LTE/Wi-Fi.

## 2. Samsung Galaxy A54 (One UI) Guidance

To balance reliability and battery protection without asking users to disable device-wide protections:
- Only keep **Background Listening** enabled when you actively need hands-free `"আরিয়া!"` access; otherwise use **Stop Listening** in the notification shade or **Quick Settings Tile**.
- If One UI aggressively suspends LIFE AI while minimized, you may optionally set **Settings > Apps > LIFE AI — ARIA > Battery > Unrestricted** for this app only (other system protections remain enabled).

## 3. Unmeasured Hardware Metrics

No physical Samsung Galaxy A54 is attached to this build container. Actual hourly mAh drain, idle CPU %, RAM RSS, and thermal profile must be measured on device using **Android Studio Profiler** or **Battery Historian / One UI Battery Stats** over a 1–4 hour test window.
