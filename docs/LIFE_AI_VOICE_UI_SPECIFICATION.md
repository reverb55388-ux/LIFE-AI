# LIFE AI — ARIA: Voice UI Specification (Phase 06)

**File:** `app/src/main/java/com/example/ui/screens/VoiceAssistantScreen.kt`  
**Localization:** `app/src/main/java/com/example/ui/screens/VoiceStrings.kt` (`bn`, `en`, `ar` + RTL)  
**Theme:** Adapts automatically to both dark navy / electric blue / cyan-emerald and light Material 3 themes using `MaterialTheme.colorScheme` and existing brand tokens (`LifeBlueDeep`, `LifeBluePrimary`, `LifeCyanAccent`, `LifeEmerald`, `LifeViolet`, `LifeAmber`, `LifeCoral`).

## 1. Visual Hierarchy & Components

1. **Top Header Bar**
   - Back button (`voice_back_button`) — cancels active voice session and returns.
   - Localized title & subtitle (`"ARIA ভয়েস অ্যাসিস্ট্যান্ট"`, `"ARIA Voice Assistant"`, `"مساعد ARIA الصوتي"`).
   - Settings tune button (`voice_settings_button`) — opens Voice Settings modal sheet.
2. **Honest State Badge (`voice_state_badge`)**
   - Displays exact `VoiceEngineState`: Ready / Listening... / Processing... / Speaking... / Error / Unavailable with matching accent dot and border.
3. **ARIA Avatar Listening Hub (`AriaVoiceAvatarHub`)**
   - Center emblem uses existing asset `R.drawable.life_ai_icon_1798184428551` inside a circular border.
   - Outer halo and ring react strictly to smoothed real `rmsLevel` in `LISTENING`, spin arc in `PROCESSING`, gentle output pulse in `SPEAKING`, and remain static in `IDLE` / `ERROR` / `UNAVAILABLE`.
4. **Honest Waveform Visualizer (`VoiceWaveformVisualizer`)**
   - 28-bar rounded Canvas visualizer.
   - Renders real `rmsHistory` bars during `LISTENING`.
   - Renders output indicator wave during `SPEAKING` and calm processing wave during `PROCESSING`.
   - Renders a flat baseline during `IDLE`, `ERROR`, and `UNAVAILABLE` (no fake mic animation).
5. **Status & Guidance Cards**
   - STT unavailable banner (`voice_stt_unavailable_banner`) when `sttServiceAvailable == false`.
   - Runtime `RECORD_AUDIO` permission card (`voice_permission_card`) with `Allow Mic` (`voice_grant_mic_button`) and `App Settings` (shown after denial).
   - Error banner (`voice_error_banner`) with `Retry` (`voice_retry_button`) strictly when `errorRetryable == true`.
6. **Conversation Cards**
   - Live Transcript card (`voice_transcript_card`) displaying partial speech while listening, then final transcript.
   - ARIA Reply card (`voice_reply_card`) displaying the latest response with Stop (`voice_stop_tts_button`) during `SPEAKING` or Replay (`voice_replay_button`) otherwise.
7. **Multilingual Selector Chips**
   - `FilterChip` for `bn`, `en`, `ar` (`voice_lang_bn`, `voice_lang_en`, `voice_lang_ar`) with colored status dot reflecting real `TtsLanguageStatus` (green = `INSTALLED`, amber = `MISSING_DATA` / `NOT_SUPPORTED`, neutral = `UNKNOWN`).
8. **Privacy & Phase 06 Boundary Footer**
   - Explicitly states: no audio is stored on device, and Phase 06 is user-initiated only (always-on wake-word is Phase 07).
9. **Bottom Primary Controls & Text Fallback**
   - Left: Settings (`voice_bottom_settings`).
   - Center: `76.dp` Mic / Stop orb (`voice_primary_mic_button`), disabled while `PROCESSING`.
   - Right: Cancel (`voice_cancel_button`) while active, or View Chat (`voice_open_chat_button`) when idle/error/unavailable.
   - Text fallback bar (`voice_text_fallback_input`, `voice_text_fallback_send`) supporting IME padding.
10. **Voice Settings Modal Bottom Sheet**
    - `Android TTS Settings` shortcut.
    - TTS output toggle (`voice_tts_toggle`).
    - Foreground-only continuous turn loop toggle (`voice_continuous_toggle`) with clear disclaimer.
    - Voice gender filter chips (`Female` / `Male`).
    - Honest device-installed voices list (up to 8 entries) or missing-pack notice.
    - Speed slider (`0.6f..1.5f`) and Pitch slider (`0.7f..1.4f`).
    - `Test Voice` button (`voice_sheet_test_button`).

## 2. Accessibility & Edge-to-Edge Compliance

- Uses `WindowInsets.safeDrawing` and `imePadding()` for edge-to-edge layout safety.
- All primary buttons and `IconButton` controls preserve at least `48.dp` touch targets (`voice_primary_mic_button` is `76.dp`).
- Meaningful `contentDescription` set on interactive icons, avatar image, and primary orb semantics.
- All primary controls carry descriptive `snake_case` `testTag` modifiers for UI automation.
- Supports RTL mirroring naturally when Arabic (`ar`) is active.
