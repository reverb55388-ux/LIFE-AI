# LIFE AI — ARIA: Voice Permission & Privacy Guide (Phase 06)

## 1. Permissions Used by Phase 06

From `app/src/main/AndroidManifest.xml` (verified via `aapt2 dump permissions` on the built debug APK):

| Permission | Type | Used By Phase 06? | Purpose |
| --- | --- | --- | --- |
| `android.permission.RECORD_AUDIO` | Runtime (dangerous) | Yes | User-initiated speech capture via Android `SpeechRecognizer` when tapping the Mic button. |
| `android.permission.INTERNET` | Install-time | Yes (indirect) | Cloud AI reply via Firebase AI Logic and online STT/TTS engines if the device uses them. |
| `android.permission.ACCESS_NETWORK_STATE` | Install-time | Indirect | Network status awareness. |
| `android.permission.FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | Install-time | Not started by Phase 06 Voice UI | Retained for pre-existing `AriaVoiceService` (optional quick-action / Phase 07 groundwork). |

No broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`) are requested.

## 2. Runtime `RECORD_AUDIO` Permission Flow

1. **Initial check:** On entering `VoiceAssistantScreen` and on every `ON_RESUME`, `ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)` verifies current grant state.
2. **Pre-prompt rationale card:** When permission is not yet granted and STT is available, `voice_permission_card` explains that the microphone is used only when the user taps the Mic button and no audio files are saved or recorded secretly.
3. **System prompt:** Tapping `Allow Mic` (`voice_grant_mic_button`) or the primary Mic orb triggers `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())`.
4. **On Grant:** Starts `onStartConversation()` immediately.
5. **On Denial:** Keeps the app fully usable via the text fallback input (`voice_text_fallback_input`) and surfaces an `App Settings` button (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`) so users can enable permission manually if permanently denied.
6. **Defense in depth:** `LifeAiViewModel.startVoiceConversation()` re-checks `RECORD_AUDIO` before invoking `VoiceAssistantManager.startVoiceSession(...)`, returning localized `ERROR_INSUFFICIENT_PERMISSIONS` if revoked.

## 3. Privacy Guarantees in Phase 06

- **No secret or background recording:** Listening starts strictly from user action (or optional foreground-only turn loop explicitly toggled by the user).
- **Zero audio persistence:** Phase 06 never writes PCM, WAV, MP3, or OGG recordings to internal storage, external storage, Room, or Firebase. Only recognized text transcripts are saved into Room `chat_messages`.
- **Automatic release on pause:** `VoiceAssistantScreen` registers a `LifecycleEventObserver` using `rememberUpdatedState(voiceState.engineState)`. On `ON_PAUSE`, if `engineState == LISTENING`, `onCancelSession()` immediately cancels and destroys the `SpeechRecognizer`.
- **Explicit cleanup on exit:** Navigating back cancels any active session. `LifeAiViewModel.onCleared()` cancels in-flight AI jobs and calls `voiceManager.shutdown()`.

## 4. User Testing Checklist (Samsung Galaxy A54)

1. Deny `RECORD_AUDIO` on first prompt -> confirm rationale card shows `App Settings`, app does not crash, and text input still works.
2. Grant `RECORD_AUDIO` from system prompt or Settings -> confirm Mic orb opens `LISTENING` with live RMS waveform.
3. Press Home / lock screen while `LISTENING` -> confirm Android privacy mic indicator turns off immediately.
4. Check Settings > Apps > LIFE AI — ARIA > Permissions > Microphone -> confirm no audio files appear in app storage.
