# STONIC AI — COMPLETE FEATURE AUDIT (PHASE 01)

- **Audit Date:** 2026-12-25
- **Target Project:** LIFE AI — Personal AI Assistant **ARIA** (Native Android, Kotlin + Jetpack Compose, Target Device: Samsung Galaxy A54 / Android 10–17)
- **Primary Reference Audited:** Official STONIC AI Website (`https://stonicai.com`, Software Version `3.1.30`, Generation 3, Windows 10/11 64-bit)
- **User-Supplied Visual Brief:** `/public/assets/aistudio/file_00000000a1909210a78534ef8ba2ea93_99ce6f54.png`
- **Code Modification Status:** Read-only audit phase. Zero Android Kotlin/XML/Gradle/Firebase files modified.

---

## 1. Reference Access & Inspection Scope

### 1.1 Accessible Public Pages Inspected (27 Endpoints)
1. `https://stonicai.com/` (Homepage: Hero, *Inside Stonic*, *The Character*, *Push-to-talk*, *Your World*, *Stonic Remote*, *Reviews*, *Pricing*, *Founder*, *FAQ*, Footer navigation)
2. `https://stonicai.com/sitemap.xml` (Full site URL index)
3. `https://stonicai.com/robots.txt` (Crawler policy + disallowed/private portal routes)
4. `https://stonicai.com/features/voice-control` (*Voice Control* capability page)
5. `https://stonicai.com/features/desktop-automation` (*Everyday Help* capability page)
6. `https://stonicai.com/features/offline-private` (*Privacy & Control* architecture breakdown)
7. `https://stonicai.com/ai-character-for-pc` (*The Stonic Experience* & 6-part Living AI anatomy)
8. `https://stonicai.com/anime-ai-desktop-assistant` (Character persona & look positioning)
9. `https://stonicai.com/ai-assistant-urdu-hindi` (English + Roman Urdu/Hindi multilingual behavior)
10. `https://stonicai.com/cloud` (*Stonic Cloud* Basic/Power plans vs BYO API key architecture)
11. `https://stonicai.com/pricing` ($79 Lifetime 3-PC licence, Month-1 Cloud inclusion, daily free Cloud allowance)
12. `https://stonicai.com/download` (Installer `Stonic-AI-Setup-3.1.30.exe`, 429 MB, company code signing, mobile APK warning)
13. `https://stonicai.com/releases` (Official build repository v3.1.26 – v3.1.30)
14. `https://stonicai.com/changelog` (Detailed release notes: v3.1.16 – v3.1.30 including retired features)
15. `https://stonicai.com/guide` (Setup Guide, system requirements, first voice commands, troubleshooting)
16. `https://stonicai.com/privacy` (Effective 7 Dec 2026 — sections 1–18 covering Cloud gateway, Awareness, Memory, Camera, Face Lock, Remote calls/push, Visual memories, Service providers)
17. `https://stonicai.com/terms` (Effective 28 Jul 2026, updated 8 Dec 2026 — Licence & Intended Use)
18. `https://stonicai.com/refund` (Refund rules across Polar vs direct payment channels)
19. `https://stonicai.com/delivery` (Digital entitlement activation on Google account email)
20. `https://stonicai.com/use-cases` (Gamers, Creators, Developers, Streamers)
21. `https://stonicai.com/compare` (Product category comparisons)
22. `https://stonicai.com/about` (Product philosophy & founder story)
23. `https://stonicai.com/contact` (Email & WhatsApp manual verification/support workflows)
24. `https://stonicai.com/blog/stonic-ai-for-android-and-iphone` (Official mobile parity statement & *Stonic Remote* limits)
25. `https://stonicai.com/blog/ai-that-can-see-your-screen` (Screen Awareness behavior vs competitors)
26. `https://stonicai.com/blog/ai-that-remembers-you` (Local persistent memory design)
27. `https://stonicai.com/blog/stonic-ai-vs-openclaw-which-ai-agent-is-right-for-you` (Agent scope boundary vs developer agents)

### 1.2 Inaccessible / Restricted Sections Recorded (Do Not Bypass)
- **`/stonic-hq`**, **`/desktop-login`**, **`/checkout`**, **`/vault`**: Explicitly listed under `Disallow:` in `robots.txt` and serve only a 6,520-byte unauthenticated React shell requiring login/checkout authorization.
- **Installed Desktop Executable (`Stonic-AI-Setup-3.1.30.exe`, 429 MB, Windows x64)**: Requires a licensed Windows 10/11 PC and Google account activation. Internal sub-menus inside Settings beyond what is documented on `/changelog`, `/guide`, and `/privacy` cannot be observed directly without user-supplied screenshots.

---

## 2. Category Checklist Reconciliation

| Checklist Category | Present in STONIC AI? | Evidence Summary |
|---|---|---|
| AI Chat | Yes (`STN-01` – `STN-04`) | Persistent ongoing character chat (`v3.1.28`), history/search (`v3.1.26/28`), `Think deeper` (`v3.1.28`), website Anthropic support bot (`Privacy §3.5`) |
| Voice Assistant | Yes (`STN-05` – `STN-07`) | Dual `New` / `Classic` voices (`v3.1.17`), Push-to-Talk (`v3.1.22`), Floating bar/notch (`v3.1.19/21`), noise/turn-taking (`v3.1.17/28`) |
| Wake Word | Partial (`STN-08`) | Direct address `"Hey Stonic"` or custom character name (`v3.1.16`), `Stay quiet` room conversation mode (`v3.1.19`) |
| AI Calling | Yes (`STN-09` – `STN-10`) | *Stonic Remote* mobile-to-PC voice calling over encrypted relay (`v3.1.17`), works with PC mic muted (`v3.1.29`), phone-to-PC silent messaging (`v3.1.30`) |
| Speech Recognition | Yes (`STN-11` – `STN-12`) | Speaker recognition (`Voice Recognition`, `v3.1.29`), 78-language auto/manual speech recognition (`v3.1.27`), Roman Urdu/Hindi mix (`/features/voice-control`) |
| Text-to-Speech | Yes (`STN-13`) | Character-specific Male/Female spoken voice (`/` homepage & `/changelog`) |
| Personal Memory | Yes (`STN-14` – `STN-16`) | Local memory DB + edit/delete/pause/export (`Privacy §6.6`), Visual memories (`v3.1.25`), quiet chat folding (`v3.1.30`) |
| AI Agents | Partial (`STN-17` – `STN-19`) | `Skills` manager + voice skill creation (`v3.1.21`), multi-step PC tasks with `Stop`/`Esc` (`v3.1.21/29`); **`Agent Town` retired in `v3.1.21`** |
| Agent Orchestration | **No (Explicitly Non-Goal)** | `/faq` & `/features/desktop-automation` explicitly reject multi-agent business orchestration (`n8n`/bulk unattended jobs) |
| Android Device Control | **No (Windows-Only)** | STONIC AI confirms zero Android APK exists; OS actions map to Windows apps (`STN-20` – `STN-22`) |
| Task Management | Partial (`STN-23`) | Spoken reminders & `Schedule` dashboard with daily repeating tasks while app open (`v3.1.29`) |
| Calendar | **No** | No multi-day/week/month Calendar grid documented on STONIC AI (LIFE AI `CalendarScreen` exceeds STONIC baseline) |
| Reminder | Yes (`STN-23`) | Voice `"remind me..."` + spoken alerts on time via `Schedule` (`v3.1.29`) |
| Automation | Partial (`STN-24` – `STN-25`) | `Awareness` proactive screen/webcam observation (`Privacy §6.5`), confirmation before risky OS steps (`v3.1.20`); no unattended batch workflows |
| File Management | Yes (`STN-26`) | Single-request folder creation, file search, large-file lookup locally (`/features/desktop-automation`) |
| Document Analysis | Yes (`STN-27`) | Attach/paste images, PDFs, Word docs; phone-to-PC uploads up to 50 MB (`v3.1.30`, Claude brain required on remote) |
| Web Research | Yes (`STN-28`) | `Your World` daily 3 memory-driven web picks + `Around You` weather + 3D Earth globe (`v3.1.21/22`) |
| Communication | Yes (`STN-29`) | Quick WhatsApp message dictation/send by voice (`/features/voice-control`, `/guide`) |
| Integrations | Yes (`STN-30`) | `Stonic Cloud` gateway vs BYO AI API keys (`v3.1.21/26`), Cloudflare relay, Polar billing (`Privacy §9`) |
| User Personalization | Yes (`STN-31`) | Persona presets + custom name (`v3.1.16`), 3 female hairstyles (`v3.1.22`), floating bar, `Living wallpaper` (`v3.1.19`) |
| Notifications | Yes (`STN-32`) | Web push notifications from Awareness to paired mobile browser (`v3.1.25`, `Privacy §6.9`) |
| Security | Yes (`STN-33` – `STN-34`) | Local `Face Lock` (`Privacy §6.8`), digitally signed updates (`v3.1.29`), server clock anti-tamper (`v3.1.22`) |
| Privacy | Yes (`STN-34`) | Local files/memory/faceprint, no voice audio stored, incognito/password-manager exclusion, Awareness/Camera switches (`Privacy §6`) |
| Settings | Yes (`STN-35`) | Organized `Voice & Audio`, `AI Engine`, `Chat`, `Memory`, `Stonic Remote`, `Tutorials`, `Explore` tour, quota meter (`v3.1.26–29`) |
| Billing & Support | Yes (`STN-36`) | $79 Lifetime (3 PCs) + $19/$49 Cloud + daily free tier + WhatsApp/Email human support (`/pricing`, `/cloud`, `/contact`) |
| Auth Portals (Blocked) | `ACCESS BLOCKED` (`STN-37`) | `/stonic-hq`, `/desktop-login`, `/checkout`, `/vault` + live desktop `.exe` screens |

---

## 3. Master Feature Inventory (All 14 Required Attributes per Feature)

### Category: AI Chat

#### `STN-01` — Ongoing Persistent Character Chat (`One chat, always`)
1. **Feature ID:** `STN-01`
2. **Exact feature name:** Ongoing Persistent Character Chat (`One chat, always`)
3. **Reference page or menu:** `/changelog` (`v3.1.28`), `/releases`
4. **Observed behavior:** Each character maintains one continuous conversation across `New` and `Classic` voice modes and across app restarts.
5. **Required inputs:** Spoken or typed user turn + selected character context.
6. **Expected outputs:** Contextual response continuing prior conversation seamlessly; automatic summarization of very long threads.
7. **User interaction:** Talk or type inside main chat card or Floating bar; close and reopen app without losing thread.
8. **External service dependency:** Stonic Cloud gateway (`Google`-hosted) or user's own AI provider API key (Anthropic/Google/OpenAI class).
9. **Permission requirements:** Windows mic optional for voice; Android equivalent uses `INTERNET`.
10. **Android implementation approach:** Persist messages locally in Room `chat_messages` (`ChatMessageEntity`) and inject recent turns into `Firebase.ai.generativeModel(...).startChat(history)` (`LifeAiViewModel` + `LifeAiAssistant`).
11. **Technical limitations:** Model context windows require rolling summary compaction for multi-week logs.
12. **Test cases:** Send turn -> kill/recreate app -> verify persisted history reloads into next Gemini chat turn.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.28`), `stonicai.com/releases`.
14. **Implementation priority:** **P0 (Core — Already Scaffolded in LIFE AI)**

#### `STN-02` — Chat History Archive, Search (`Find old talks`), `New chat` & `Clear chat`
1. **Feature ID:** `STN-02`
2. **Exact feature name:** Chat History Archive, `Find old talks`, `New chat`, and `Clear chat, for good`
3. **Reference page or menu:** `/changelog` (`v3.1.26`, `v3.1.28`), `History` tab, `Settings → Chat`
4. **Observed behavior:** Past conversations sit under `History`; one-click `New chat` starts a fresh thread; character can search discussions from weeks ago; `Settings → Chat` permanently deletes chat history without erasing saved long-term memories.
5. **Required inputs:** Query phrase for past chat lookup, or user tap on `History` / `New chat` / `Clear chat`.
6. **Expected outputs:** Matching prior excerpts, archived session list, or empty active chat preserving saved memories.
7. **User interaction:** Navigate `History`, tap `New chat`, ask *"What did we discuss last week?"*, or clear chat in Settings.
8. **External service dependency:** AI model for semantic recall over retrieved local excerpts.
9. **Permission requirements:** None (local app storage).
10. **Android implementation approach:** Add `sessionId` / `sessionTitle` to `ChatMessageEntity` + Room `LIKE`/FTS4 search query (`searchChatHistory`) + separate `MemoryFactEntity` table unaffected by `clearChat()`.
11. **Technical limitations:** Full-history semantic recall on huge logs requires local keyword/FTS pre-filtering before passing snippets to Gemini.
12. **Test cases:** Insert multi-session chats -> search past keyword -> clear active chat -> assert memories intact.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.26`, `v3.1.28`).
14. **Implementation priority:** **P1**

#### `STN-03` — Deep Reasoning Toggle (`Think deeper`)
1. **Feature ID:** `STN-03`
2. **Exact feature name:** `Think deeper` Mode & Live Status Indicator (`thinking` / `working` / `writing`)
3. **Reference page or menu:** `/changelog` (`v3.1.28`) — New voice chat box
4. **Observed behavior:** Toggle lets users switch between fast replies (off) and deeper reasoning on complex questions (on), displaying granular phase status (`thinking`, `working`, `writing`).
5. **Required inputs:** Boolean toggle state + user prompt.
6. **Expected outputs:** Deeper response using higher reasoning budget plus visible phase badge.
7. **User interaction:** Toggle `Think deeper` in chat sheet before sending prompt.
8. **External service dependency:** AI model supporting configurable thinking budget.
9. **Permission requirements:** `INTERNET`.
10. **Android implementation approach:** Toggle `ThinkingLevel.LOW` (default fast `gemini-4-hydrogen`) vs `ThinkingLevel.MEDIUM`/`HIGH` (deep mode) in `LifeAiAssistant` and expose `AiChatState.Thinking` / `Streaming`.
11. **Technical limitations:** Higher thinking levels increase latency and token quota consumption.
12. **Test cases:** Toggle Deep mode on/off -> verify model config selects expected `ThinkingLevel` and renders status text.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.28`).
14. **Implementation priority:** **P2**

#### `STN-04` — Website Product Support Assistant
1. **Feature ID:** `STN-04`
2. **Exact feature name:** Website AI Support Assistant
3. **Reference page or menu:** `/privacy` (§3.5)
4. **Observed behavior:** Interactive web widget on `stonicai.com` answering product/licensing FAQs from published pages via Anthropic models; stores copy + hashed IP for abuse prevention and routes order queries to human support.
5. **Required inputs:** Visitor product question.
6. **Expected outputs:** Grounded answer about STONIC AI pages.
7. **User interaction:** Web chat on marketing site (does not apply as an in-app desktop assistant feature; replaced inside Android by `AiAssistantSheet` help).
8. **External service dependency:** Anthropic API (website server).
9. **Permission requirements:** Web browser HTTPS.
10. **Android implementation approach:** In-app `Explore` / Help Q&A inside ARIA using bundled app manual + `LifeAiAssistant`.
11. **Technical limitations:** External server log policy specific to `stonicai.com`.
12. **Test cases:** N/A for Android app runtime; verified as a website feature.
13. **Audit evidence:** `stonicai.com/privacy` (§3.5).
14. **Implementation priority:** **P3 (Reference Only)**

---

### Category: Voice Assistant

#### `STN-05` — Dual Voice Modes (`New` Stonic Voice vs `Classic`)
1. **Feature ID:** `STN-05`
2. **Exact feature name:** `New | Classic` Dual Voice Engine Switch & 40-Minute Live Session
3. **Reference page or menu:** `/changelog` (`v3.1.17`), `/features/voice-control`
4. **Observed behavior:** Users switch between `New` (low-latency conversational voice supporting screen/camera context, persists open until 40 quiet minutes) and `Classic` (command/legacy pipeline).
5. **Required inputs:** Voice audio stream, selected mode (`NEW` vs `CLASSIC`).
6. **Expected outputs:** Natural spoken reply + streaming transcript; session remains active without 10-minute cutoff.
7. **User interaction:** Toggle `New | Classic` on voice card; speak naturally without rigid phrasing.
8. **External service dependency:** Real-time speech/LLM voice provider (`gemini-4-hydrogen` / live audio or OS `SpeechRecognizer` + `TextToSpeech`).
9. **Permission requirements:** `RECORD_AUDIO`, `INTERNET`, `FOREGROUND_SERVICE_MICROPHONE` (when running in background).
10. **Android implementation approach:** Dual-mode selector in `SettingsScreen` / `AiAssistantSheet`: **Offline/Free-First Mode** (`SpeechRecognizer` + `AriaCommandBrain` + Android `TextToSpeech`) and **Live Conversational AI Mode** (continuous Voice turn loop + `LifeAiAssistant` streaming TTS).
11. **Technical limitations:** Full-duplex Gemini Live WebRTC streaming requires continuous network; Samsung battery optimizer may suspend background streams after screen-off unless foreground service + notification stays visible.
12. **Test cases:** Toggle mode -> speak natural Bengali/English sentence -> verify continuous turn cycle and idle timeout cleanup.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.17`), `/features/voice-control`.
14. **Implementation priority:** **P0**

#### `STN-06` — Push-to-Talk Global Shortcut & Floating Desktop Bar / Notch
1. **Feature ID:** `STN-06`
2. **Exact feature name:** Push-to-Talk Keybinding (`~`/`Ctrl+Space`) & Floating Bar / Screen Notch
3. **Reference page or menu:** `/` homepage, `/changelog` (`v3.1.19`, `v3.1.21`, `v3.1.22`, `v3.1.27`)
4. **Observed behavior:** Hold a hotkey across any Windows app to speak without background noise bleed; minimize main window into a draggable top notch/floating bar (`Talk`, `Mute`, `Stop`, `New|Classic`) that hides during full-screen games/calls.
5. **Required inputs:** Hold-to-talk trigger or tap on floating controls.
6. **Expected outputs:** Captures speech strictly during hold and returns immediate spoken reply while keeping active app open.
7. **User interaction:** Press-and-hold on-screen mic or external trigger; drag floating control.
8. **External service dependency:** Local audio capture + cloud STT/LLM when online.
9. **Permission requirements:** Android **restricts** global keyboard hooks outside an IME and gates floating windows behind `SYSTEM_ALERT_WINDOW` (special settings toggle, discouraged for Play Store UX unless essential).
10. **Android implementation approach:** Native mobile equivalents: (a) Press-and-hold **Mic FAB / Orb** inside ARIA, (b) **Quick Settings Tile** (`AriaTileService`), (c) **Android Default Assistant intent (`ACTION_ASSIST`)** via Power/Corner swipe, (d) **Persistent Foreground Notification action** (`AriaVoiceService`), and (e) **App Shortcuts** (`shortcuts.xml`). Avoid `SYSTEM_ALERT_WINDOW` unless explicitly enabled as optional power-user overlay.
11. **Technical limitations:** True system-wide arbitrary hotkey hold while another app is foregrounded is blocked by Android security model outside system assistant role (`VoiceInteractionService`).
12. **Test cases:** Trigger `AriaTileService` from shade, `ACTION_ASSIST`, and hold-to-talk button inside `AiAssistantSheet`.
13. **Audit evidence:** `stonicai.com/` homepage, `stonicai.com/changelog` (`v3.1.19`, `v3.1.21`, `v3.1.22`).
14. **Implementation priority:** **P1 (Native Android Substitution Defined)**

#### `STN-07` — Natural Turn-Taking, Noise Filtering & `Stay quiet` Room Mode
1. **Feature ID:** `STN-07`
2. **Exact feature name:** Background-Noise Turn Guard & `Stay quiet` Toggle
3. **Reference page or menu:** `/changelog` (`v3.1.17`, `v3.1.19`, `v3.1.28`), `/features/voice-control`
4. **Observed behavior:** Ignores coughs/room chatter during replies; waits briefly when user pauses mid-sentence; `Stay quiet` setting lets assistant stay silent when user talks to someone else in the room.
5. **Required inputs:** Ambient mic stream + `Stay quiet` setting toggle.
6. **Expected outputs:** Uninterrupted TTS output against non-speech noise; silence when `Stay quiet` detects non-addressed speech.
7. **User interaction:** Enable/disable `Stay quiet` under Voice settings; talk with natural pauses.
8. **External service dependency:** Audio VAD + LLM/STT endpointing.
9. **Permission requirements:** `RECORD_AUDIO`.
10. **Android implementation approach:** Tune `AriaVoiceService` RMS/zero-crossing VAD + `SpeechRecognizer` `EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS` + AcousticEchoCanceler (`android.media.audiofx.AcousticEchoCanceler`) + `Stay quiet` preference toggle requiring `"ARIA"` prefix before responding.
11. **Technical limitations:** Exact Windows proprietary audio pipeline of STONIC AI cannot be inspected without `.exe` reverse engineering (out of scope).
12. **Test cases:** Play ambient noise during ARIA TTS playback -> confirm TTS is not aborted prematurely; toggle `Stay quiet` -> verify unprefixed speech is ignored.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.19`, `v3.1.28`), `/features/voice-control`.
14. **Implementation priority:** **P2**

---

### Category: Wake Word

#### `STN-08` — Direct Name Wake Calling (`Hey Stonic` / Custom Name)
1. **Feature ID:** `STN-08`
2. **Exact feature name:** Custom Name Voice Wake & Smart Silence
3. **Reference page or menu:** `/changelog` (`v3.1.16`), `/guide`, `/features/voice-control`
4. **Observed behavior:** Saying `"Hey Stonic"` or the user's chosen character name activates conversation; avoids false hotword loops on media.
5. **Required inputs:** Continuous mic audio + configured character wake name.
6. **Expected outputs:** Immediate greeting (`"জি, বলুন। আমি শুনছি।"` / `"Yes, I'm listening"`), opens active listening session.
7. **User interaction:** Speak wake name aloud while service/app is active.
8. **External service dependency:** Local VAD + speech phrase check.
9. **Permission requirements:** `RECORD_AUDIO`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS`.
10. **Android implementation approach:** `AriaVoiceService` foreground mic service monitors amplitude (`AudioRecord` VAD) and triggers `SpeechRecognizer` wake-word verification (`"aria"`, `"আরিয়া"`, `"آريا"` + custom wake alias) — already implemented in `AriaVoiceService.kt`.
11. **Technical limitations:** **Android 14+ (API 34+)** prohibits auto-starting `FOREGROUND_SERVICE_MICROPHONE` silently on `BOOT_COMPLETED`; requires explicit user start tap. Hardware DSP always-on zero-battery wake word (like Pixel/Samsung Bixby) is unavailable to third-party Play apps. Samsung Sleeping Apps may throttle background service unless user exempts battery optimization.
12. **Test cases:** Grant mic permission -> start `AriaVoiceService` -> say `"ARIA"` -> verify foreground notification & `MainActivity` wake launch.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.16`), `/guide`, user brief image.
14. **Implementation priority:** **P0 (Platform-Constrained Foreground Implementation Exists)**

---

### Category: AI Calling

#### `STN-09` — `Stonic Remote` Phone-to-PC Live Voice Call
1. **Feature ID:** `STN-09`
2. **Exact feature name:** `Stonic Remote` Mobile Voice Call via QR Pairing & Encrypted Relay
3. **Reference page or menu:** `/` homepage, `/changelog` (`v3.1.17`, `v3.1.25`, `v3.1.29`), `/privacy` (§6.9), `/blog/stonic-ai-for-android-and-iphone`
4. **Observed behavior:** Scan QR in PC `Settings → Stonic Remote`; call your PC character from phone earbuds over encrypted P2P/Cloudflare relay (requires active Stonic Cloud plan, PC powered on with Stonic open, phone call screen kept open; still hears user if PC mic is muted). Can also snap/send a phone camera photo mid-call.
5. **Required inputs:** QR pairing token, active call audio, optional camera photo.
6. **Expected outputs:** Two-way live voice conversation with the AI character.
7. **User interaction:** Tap Call on phone, speak via earbuds while keeping screen open.
8. **External service dependency:** Stonic Cloud subscription + Cloudflare encrypted WebRTC relay + running Windows PC host.
9. **Permission requirements:** `RECORD_AUDIO`, `CAMERA` (optional mid-call photo), `INTERNET`, `USE_FULL_SCREEN_INTENT` (for Android native incoming call UX).
10. **Android implementation approach:** Because LIFE AI runs **natively on Android** (eliminating any Windows PC dependency), replace PC-tethered *Stonic Remote* with **two superior native Android capabilities**: (1) Scheduled/proactive **Full-Screen Incoming AI Call Reminders** (`CallReminderActivity` with `Answer` -> ARIA speaks due task -> live voice reply `Done/Snooze/Reschedule`), and (2) **On-Demand Hands-Free "Call ARIA" Live Voice Screen** inside Android without needing a PC or paid Cloudflare relay.
11. **Technical limitations:** Direct pairing to an external Windows Stonic PC instance is not needed/incompatible unless user specifically requests bridging to a desktop host later.
12. **Test cases:** Trigger `CallReminderActivity` on locked & unlocked Galaxy A54 -> tap Answer -> verify ARIA TTS briefing + voice command parsing (`AriaCommandBrainTest`).
13. **Audit evidence:** `stonicai.com/` homepage, `/privacy` (§6.9), `/changelog` (`v3.1.17`, `v3.1.29`).
14. **Implementation priority:** **P0 (Native On-Device Equivalent Built; Desktop Relay Omitted Intentionally)**

#### `STN-10` — `Stonic Remote` Quiet Phone Texting & Remote Character Switching
1. **Feature ID:** `STN-10`
2. **Exact feature name:** `Stonic Remote` Silent Phone Message, Character Switch & Avatar Toggle
3. **Reference page or menu:** `/changelog` (`v3.1.17`, `v3.1.30`), `/releases` (`v3.1.30`)
4. **Observed behavior:** Tap `Message` on phone to text character quietly (replies render on phone while PC stays silent; history saved locally); remotely switch character or toggle avatar.
5. **Required inputs:** Typed text or character/avatar switch tap.
6. **Expected outputs:** Quiet text reply without triggering loudspeaker TTS.
7. **User interaction:** Chat silently from `AiAssistantSheet` or toggle voice output off cleanly.
8. **External service dependency:** Cloud AI model (`LifeAiAssistant`) + local offline `AriaCommandBrain`.
9. **Permission requirements:** `INTERNET`.
10. **Android implementation approach:** Already supported via `AiAssistantSheet` text input + `SettingsScreen` TTS mute toggle + future per-session silent/voice quick toggle in chat sheet header.
11. **Technical limitations:** None on native mobile.
12. **Test cases:** Mute voice output / tap silent mode -> send chat prompt -> verify reply displays with zero TTS audio.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.30`).
14. **Implementation priority:** **P1**

---

### Category: Speech Recognition

#### `STN-11` — Owner Speaker Voice Recognition (`Knows who is talking`)
1. **Feature ID:** `STN-11`
2. **Exact feature name:** Speaker Voice Enrollment & Owner Verification (`Settings → Voice Recognition`)
3. **Reference page or menu:** `/changelog` (`v3.1.29`), `/releases` (`v3.1.29`)
4. **Observed behavior:** User teaches their voice once in `Settings → Voice Recognition`; in `New` voice, assistant distinguishes owner from family/guests and protects private memories/data from unrecognized speakers.
5. **Required inputs:** Enrollment voice samples + live microphone speech audio.
6. **Expected outputs:** Owner verified boolean -> allow private memory access; guest -> restrict private data.
7. **User interaction:** Record enrollment phrases in Settings once.
8. **External service dependency:** On-device speaker verification model (undocumented internal Windows implementation).
9. **Permission requirements:** `RECORD_AUDIO`, `USE_BIOMETRIC` (Android fallback).
10. **Android implementation approach:** Android `SpeechRecognizer` does **not** expose speaker-ID embeddings natively. Two compliant options: (a) On-device lightweight speaker-embedding inference (TFLite ECAPA-TDNN/MFCC cosine verification over PCM captured by `AudioRecord`), or (b) `BiometricPrompt` lock before sensitive memory/actions when triggered remotely/by voice.
11. **Technical limitations:** Proprietary STONIC AI `.exe` speaker-ID model architecture is not inspectable; raw Android `SpeechRecognizer` hides PCM audio streams on most OEMs, requiring `AudioRecord` dual-capture or explicit verification.
12. **Test cases:** Enroll owner voice -> test guest voice -> verify private memory access requires biometric unlock fallback.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.29`).
14. **Implementation priority:** **P2 (Partial — Fallback via BiometricPrompt / Custom TFLite)**

#### `STN-12` — 78-Language Speech Input & Reply + Bilingual Roman Script Support
1. **Feature ID:** `STN-12`
2. **Exact feature name:** 78-Language Speech & Reply Selection (`Settings → Language`, Auto or Manual + Roman Urdu/Hindi Mix)
3. **Reference page or menu:** `/changelog` (`v3.1.27`), `/features/voice-control`, `/ai-assistant-urdu-hindi`
4. **Observed behavior:** UI menus stay clear while users speak and receive replies in Auto-detect or 78 selectable languages, including code-switched Roman Urdu/Hindi + English.
5. **Required inputs:** Language selector (`Auto` or BCP-47 code) + spoken/typed multilingual input.
6. **Expected outputs:** Accurate transcription and natural reply in the matching language/mix.
7. **User interaction:** Pick language in Settings (currently Bengali, English, Arabic in LIFE AI) or Auto.
8. **External service dependency:** Device SpeechRecognizer language packs + Gemini multilingual understanding (`gemini-4-hydrogen`).
9. **Permission requirements:** `RECORD_AUDIO`, `INTERNET`.
10. **Android implementation approach:** Expand `VoiceAssistantManager` `EXTRA_LANGUAGE` support beyond `bn-BD`/`en-US`/`ar-SA` with dynamic BCP-47 picker (`Auto` / top world languages backed by `TextToSpeech.isLanguageAvailable`) while preserving full localized Bengali/English/Arabic UI (`LifeAiStrings.kt`).
11. **Technical limitations:** Offline `SpeechRecognizer` & `TextToSpeech` depend on which language packs are downloaded on the user's Samsung Galaxy A54 (`Google Speech Services` / Samsung TTS).
12. **Test cases:** Select language -> check `isLanguageVoiceInstalled()` -> speak mixed English + Bengali/Urdu/Arabic -> verify reply language matches.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.27`), `/features/voice-control`.
14. **Implementation priority:** **P1**

---

### Category: Text-to-Speech

#### `STN-13` — Character-Specific Natural Spoken Voice (Male / Female)
1. **Feature ID:** `STN-13`
2. **Exact feature name:** Character Male / Female Voice Output & Speed/Pitch Tuning
3. **Reference page or menu:** `/` homepage (*Call your character: Male or female*), `/features/voice-control`
4. **Observed behavior:** Assistant speaks every response in a consistent Male or Female voice character rather than robotic flat output.
5. **Required inputs:** Response text, language code, gender (`MALE`/`FEMALE`), pitch, speed.
6. **Expected outputs:** Clear spoken audio via speaker/Bluetooth earbuds.
7. **User interaction:** Pick Female/Male ARIA voice, adjust speed/pitch sliders, tap Preview.
8. **External service dependency:** None required offline (OS `TextToSpeech`); optional cloud Gemini Audio/TTS if upgraded later.
9. **Permission requirements:** None (`AudioAttributes.USAGE_ASSISTANT` / `USAGE_ALARM` on call reminder).
10. **Android implementation approach:** Implemented in `VoiceAssistantManager.kt` using native Android `TextToSpeech` voice selection (`Voice.features` + name heuristic filtering for Male/Female + speed `0.6–1.5f` + pitch `0.7–1.4f`).
11. **Technical limitations:** Availability of distinct Male and Female offline voices depends on installed Google TTS / Samsung TTS voice data on device.
12. **Test cases:** Switch Male/Female + Bengali/English/Arabic -> tap Preview -> verify pitch/voice selection applies cleanly.
13. **Audit evidence:** `stonicai.com/` homepage, `/features/voice-control`.
14. **Implementation priority:** **P0 (Already Implemented in LIFE AI)**

---

### Category: Personal Memory

#### `STN-14` — Local Long-Term Conversation Memory (`Memory` Panel, Edit/Forget/Pause/Export)
1. **Feature ID:** `STN-14`
2. **Exact feature name:** Local Persistent Memory Database & User Control (`Memory` Page)
3. **Reference page or menu:** `/` homepage, `/privacy` (§6.6), `/changelog` (`v3.1.28`), `/blog/ai-that-remembers-you`
4. **Observed behavior:** Assistant automatically extracts and remembers user facts (name, plans, preferences) in a local database with local backups; dedicated `Memory` panel allows viewing, editing, telling it to forget specific items, pausing auto-learning, pausing memory recall, and exporting data.
5. **Required inputs:** Conversation turns + user CRUD edits (`Edit`, `Forget`, `Pause Auto-Learn`, `Pause Memory`, `Export`).
6. **Expected outputs:** Top relevant memories injected into AI prompts; transparent editable list on device.
7. **User interaction:** Say *"Remember my sister's birthday is Friday"* or manage entries inside `Memory` screen.
8. **External service dependency:** AI model extracts memory facts from text (opt-out via `Pause Auto-Learn`); storage stays strictly local (plus encrypted user-signed-in backup in LIFE AI if sync enabled).
9. **Permission requirements:** None (Room DB; SAF `CreateDocument` for export).
10. **Android implementation approach:** Add `MemoryFactEntity` Room table (`id`, `factText`, `category`, `pinned`, `source`, `updatedAtMs`, `deleted`) + `memoryEnabled`/`autoLearnMemory` flags in `PreferencesEntity`, inject top facts into `LifeAiAssistant.streamReply()` context, and add `Memory` UI section inside Toolkit/Settings + include in `BackupManager` v3 JSON.
11. **Technical limitations:** Requires strict token cap on injected facts (~15–25 top memories) to preserve Gemini latency/cost efficiency.
12. **Test cases:** Save/auto-extract memory -> verify inclusion in AI prompt context -> edit & delete item -> toggle Pause -> verify no memories written or sent.
13. **Audit evidence:** `stonicai.com/privacy` (§6.6), `stonicai.com/changelog` (`v3.1.28`), `/guide`.
14. **Implementation priority:** **P0**

#### `STN-15` — Visual Memories & EXIF-Stripped Local Photo Album
1. **Feature ID:** `STN-15`
2. **Exact feature name:** Visual Memories (`Visual memories` in `Memory` Panel)
3. **Reference page or menu:** `/changelog` (`v3.1.29`), `/privacy` (§6.10)
4. **Observed behavior:** Users save photos (picked or captured on consent) with text captions (who is in it, context, feeling); thumbnails are compressed locally with EXIF location/camera metadata stripped, and images are only sent to the AI model when explicitly referenced.
5. **Required inputs:** Selected photo + caption/note + user confirmation.
6. **Expected outputs:** Local compressed gallery item indexed in `Memory` panel (`Visual memories`).
7. **User interaction:** Attach photo -> confirm *"Save to visual memory"* -> view/edit/delete in Memory panel.
8. **External service dependency:** Gemini multimodal vision only when user asks about the photo.
9. **Permission requirements:** **Zero storage permission** using Android Photo Picker (`ActivityResultContracts.PickVisualMedia`); optional `CAMERA` only if user taps in-app Snap Photo.
10. **Android implementation approach:** Store compressed EXIF-stripped JPEG files in `context.filesDir/visual_memories/` (using `BitmapFactory` re-encode which naturally drops EXIF GPS/camera tags) + `VisualMemoryEntity` in Room linking caption + relative file path.
11. **Technical limitations:** Cloud Firestore sync of raw binary images requires Firebase Storage or stays device-local (matching STONIC AI's local storage model).
12. **Test cases:** Pick image via Photo Picker -> strip EXIF & save compressed copy -> verify GPS EXIF absent -> delete removes file and Room row.
13. **Audit evidence:** `stonicai.com/privacy` (§6.10), `stonicai.com/changelog` (`v3.1.29`).
14. **Implementation priority:** **P2**

#### `STN-16` — Quiet Background Chat Folding & Summarization
1. **Feature ID:** `STN-16`
2. **Exact feature name:** Quiet Long-Chat Summarization Card
3. **Reference page or menu:** `/changelog` (`v3.1.30`), `/releases` (`v3.1.30`)
4. **Observed behavior:** When a long conversation reaches compaction threshold, assistant folds older turns silently with a small ~30s working card without interrupting TTS.
5. **Required inputs:** Conversation message count/character threshold exceeded.
6. **Expected outputs:** Rolling summary string stored locally; active context trimmed cleanly.
7. **User interaction:** Automatic non-blocking status chip in chat sheet.
8. **External service dependency:** `LifeAiAssistant` (`gemini-3.5-flash-lite` lightweight summarization call).
9. **Permission requirements:** `INTERNET`.
10. **Android implementation approach:** When `chatMessages.size > 24`, run background `viewModelScope` coroutine summarizing oldest 16 turns into `chatSummary` column and displaying subtle `CompactProgressPill`.
11. **Technical limitations:** Needs internet for AI summarization; offline fallback truncates to last 12 turns cleanly without crash.
12. **Test cases:** Insert 30 chat turns -> verify compaction summarizes oldest turns and reduces prompt history size without interrupting active UI.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.30`), `stonicai.com/releases` (`v3.1.30`).
14. **Implementation priority:** **P2**

---

### Category: AI Agents & Agent Orchestration

#### `STN-17` — Character `Skills` Manager & Voice-Added Skills
1. **Feature ID:** `STN-17`
2. **Exact feature name:** Searchable `Skills` Catalog, Per-Skill Switches & Voice Skill Saving
3. **Reference page or menu:** `/changelog` (`v3.1.21`), `/` homepage (*Four circuits: Skills*)
4. **Observed behavior:** Users browse and search `Skills`, enable or disable individual skills across both voice engines, and say *"Save a new skill..."* to register custom behavioral shortcuts.
5. **Required inputs:** Search query, skill toggle state, or voice skill instruction.
6. **Expected outputs:** Enabled skill directives appended cleanly to AI system prompt / local command router.
7. **User interaction:** Search/toggle skills in `Skills` screen or ask ARIA to remember a skill.
8. **External service dependency:** Local Room persistence; AI prompt augmentation when online.
9. **Permission requirements:** None (optional permissions per specific skill such as Contacts or Mic).
10. **Android implementation approach:** Build `SkillEntity` Room table (`id`, `name`, `triggerHint`, `instruction`, `enabled`, `isBuiltIn`) pre-seeded with safe built-in Android skills (Prayer Routine Helper, WhatsApp Drafter, Focus Coach, File Q&A, Health Rescheduler) + user-created prompt skills.
11. **Technical limitations:** Custom skills execute prompt/routine workflows inside Android's sandbox (no arbitrary OS shell script execution).
12. **Test cases:** Toggle skill off -> verify system prompt omits disabled skill; create skill by voice -> verify persisted in Room.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.21`), `stonicai.com/`.
14. **Implementation priority:** **P1**

#### `STN-18` — Long Task Execution Progress Card & User Cancel (`Stop` / `Esc`)
1. **Feature ID:** `STN-18`
2. **Exact feature name:** `Working on your PC` Live Timer Card & Immediate Abort (`Stop` / `Esc`)
3. **Reference page or menu:** `/changelog` (`v3.1.21`, `v3.1.29`)
4. **Observed behavior:** Displays live elapsed timer and `Stop` button during multi-step tasks; immediately cancels work without infinite retry loops on error.
5. **Required inputs:** Multi-step action job + user `Stop` / Back tap.
6. **Expected outputs:** Coroutine job cancelled cleanly, resource released, clear status message.
7. **User interaction:** Tap `Stop` inside chat/action card or press system Back.
8. **External service dependency:** None for cancellation.
9. **Permission requirements:** None.
10. **Android implementation approach:** Track active `Job` (`activeAgentJob`) inside `LifeAiViewModel` with elapsed timer `StateFlow<Int>`, rendering a cancelable `Stop` button on `AiChatState.Loading`/`Streaming` and `SmartPlanState.Loading` (`job?.cancel()`).
11. **Technical limitations:** Coroutines must call `ensureActive()` / propagate `CancellationException`.
12. **Test cases:** Start long AI request -> tap Stop -> verify `Job.isCancelled` and UI returns cleanly to `Idle`.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.21`, `v3.1.29`).
14. **Implementation priority:** **P1**

#### `STN-19` — Retired Subsystems: `Agent Town` & `Stonic Player`
1. **Feature ID:** `STN-19`
2. **Exact feature name:** `Agent Town` & Built-in `Stonic Player` (**Removed in v3.1.21**)
3. **Reference page or menu:** `/changelog` (`v3.1.16`, `v3.1.21`)
4. **Observed behavior:** Explicitly documented as **Removed** in v3.1.21 (`"Agent Town has been retired"` and `"Removed Stonic Player"` — media now opens in external browser).
5. **Required inputs:** N/A (deprecated).
6. **Expected outputs:** Do not implement `Agent Town` or a bespoke media player clone.
7. **User interaction:** Music/video requests open user's installed media/YouTube app directly.
8. **External service dependency:** None.
9. **Permission requirements:** None.
10. **Android implementation approach:** Exclude `Agent Town`; delegate media playback cleanly via Android `Intent.ACTION_VIEW` / `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH`.
11. **Technical limitations:** None.
12. **Test cases:** Audit verification only — confirm not scheduled for Phase 02 build.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.21`).
14. **Implementation priority:** **Retired (Do Not Build)**

---

### Category: Android / OS Device Control

#### `STN-20` — Voice App Launch, Switch & Close (`Open Spotify`, `Close Chrome`)
1. **Feature ID:** `STN-20`
2. **Exact feature name:** Everyday OS App Launch & Window Control
3. **Reference page or menu:** `/features/desktop-automation`, `/features/voice-control`
4. **Observed behavior:** Opens, switches to, or closes installed Windows desktop applications on voice command.
5. **Required inputs:** Spoken app name + verb (`open`, `launch`, `close`).
6. **Expected outputs:** Target app launches into foreground.
7. **User interaction:** Say *"Open YouTube"* or *"Open WhatsApp"*.
8. **External service dependency:** None (on-device).
9. **Permission requirements:** Android `<queries>` intent filter (`ACTION_MAIN` + `CATEGORY_LAUNCHER`) in `AndroidManifest.xml` (no runtime permission, avoids broad `QUERY_ALL_PACKAGES` Play Policy scrutiny where possible by querying `CATEGORY_LAUNCHER` resolve infos or named common intents).
10. **Android implementation approach:** Match spoken app name against `PackageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)` and call `startActivity(launchIntent)`.
11. **Technical limitations:** **OS Security Restriction:** Android strictly forbids third-party apps from killing or closing other installed apps (`killBackgroundProcesses` is ineffective/restricted and Accessibility auto-closing triggers Play Policy Accessibility violations). Document honestly: **Launch supported; force-closing third-party apps unsupported by Android policy.**
12. **Test cases:** Resolve launcher intent by app label on device -> launch target app; verify *"Close [app]"* explains OS restriction clearly instead of faking success.
13. **Audit evidence:** `stonicai.com/features/desktop-automation`, `/features/voice-control`.
14. **Implementation priority:** **P1 (Launch Supported / Close Restricted)**

#### `STN-21` — Voice Media Search & Playback Control (`Play lo-fi on YouTube`)
1. **Feature ID:** `STN-21`
2. **Exact feature name:** Music & YouTube Playback / Pause / Skip
3. **Reference page or menu:** `/features/desktop-automation`, `/changelog` (`v3.1.21`), `/ai-character-for-pc`
4. **Observed behavior:** Opens song or YouTube query in browser/app and supports spoken play/pause/skip commands.
5. **Required inputs:** Media title/genre or playback transport verb (`pause`, `next`, `play`).
6. **Expected outputs:** Opens YouTube/Spotify/music app via Android search intent or controls active audio playback.
7. **User interaction:** Say *"Play lo-fi music"* or *"Pause music"*.
8. **External service dependency:** Installed media player / YouTube app.
9. **Permission requirements:** `<queries>` for `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` & YouTube/Spotify; `AudioManager.dispatchMediaKeyEvent` for pause/next (no special permission for basic media key dispatch on active audio session).
10. **Android implementation approach:** Dispatch `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` (with fallback `https://www.youtube.com/results?search_query=...`) and send `KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE` / `KEYCODE_MEDIA_NEXT` via `AudioManager`.
11. **Technical limitations:** Exact browser-tab pause relies on Android's active `AudioManager` media session.
12. **Test cases:** Issue *"Play Quran recitation"* -> verify `INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` / YouTube URI intent builds cleanly.
13. **Audit evidence:** `stonicai.com/features/desktop-automation`, `/changelog` (`v3.1.21`).
14. **Implementation priority:** **P1**

#### `STN-22` — Device / System Health Voice Check (Battery, RAM, Storage)
1. **Feature ID:** `STN-22`
2. **Exact feature name:** Spoken System Diagnostics (`How is my PC doing?` -> `How is my phone doing?`)
3. **Reference page or menu:** `/features/desktop-automation`, `/guide`, `/ai-character-for-pc`
4. **Observed behavior:** Reports live battery, RAM usage, free disk storage, and potential bottlenecks out loud.
5. **Required inputs:** Spoken status question.
6. **Expected outputs:** Accurate real-time hardware telemetry summary read aloud + displayed in chat.
7. **User interaction:** Ask *"How is my battery and storage?"*
8. **External service dependency:** None (100% offline Android OS APIs).
9. **Permission requirements:** None (`BatteryManager`, `ActivityManager.getMemoryInfo()`, `StatFs` on `Environment.getDataDirectory()` need zero runtime permissions).
10. **Android implementation approach:** Add `DeviceHealthHelper` using `BatteryManager` (percent, charging, temp), `ActivityManager.MemoryInfo` (availMem / totalMem), and `StatFs` (free GB / total GB) inside `AriaCommandBrain` so responses are 100% real device telemetry (never mocked).
11. **Technical limitations:** Android 7+ restricts reading per-app CPU telemetry (`/proc/stat`) for third-party apps; battery, RAM, and storage work cleanly without special permissions.
12. **Test cases:** Robolectric/unit test formatting with `MemoryInfo` + `BatteryManager` intent extras.
13. **Audit evidence:** `stonicai.com/features/desktop-automation`, `/guide`.
14. **Implementation priority:** **P1**

---

### Category: Task Management, Calendar & Reminders

#### `STN-23` — Spoken Reminders, `Schedule` Dashboard & Daily Recurring Tasks
1. **Feature ID:** `STN-23`
2. **Exact feature name:** Voice `"Remind me..."`, Dashboard `Schedule` & Daily Repeating Alerts
3. **Reference page or menu:** `/changelog` (`v3.1.29`), `/releases` (`v3.1.29`)
4. **Observed behavior:** Speak `"remind me..."`, view upcoming obligations on Dashboard `Schedule`, keep daily repeating items active until stopped, and hear assistant speak on time (on Windows, requires Stonic open with New voice enabled).
5. **Required inputs:** Title, date/time, optional daily recurrence.
6. **Expected outputs:** Persisted scheduled reminder + exact spoken/call-style alarm trigger.
7. **User interaction:** Create by voice or Tasks/Routine editor; answer/snooze/dismiss alarm.
8. **External service dependency:** None (offline SQLite + `AlarmManager`).
9. **Permission requirements:** `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`.
10. **Android implementation approach:** **Already Exceeded in LIFE AI:** `AlarmScheduler`, `AlarmReceiver`, `BootReceiver`, `CallReminderActivity`, `Room` (`TaskEntity` + `RoutineEntity`), plus upgrade natural-language date/time parsing in `AriaCommandBrain` (`"remind me at 7 PM to ..."`). Note: STONIC AI has **no dedicated Calendar Month/Week Grid**, which LIFE AI already provides in `CalendarScreen`.
11. **Technical limitations:** Samsung One UI Sleeping Apps / exact alarm user revocation in Android 14+ (`ACTION_REQUEST_SCHEDULE_EXACT_ALARM` guidance required in Settings).
12. **Test cases:** Parse spoken time -> save task -> schedule exact alarm -> verify `CallReminderActivity` launch intent & reboot recovery.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.29`).
14. **Implementation priority:** **P0 (Core Already Built; Enhance NL Time Extraction)**

---

### Category: Automation & Awareness

#### `STN-24` — Proactive `Awareness` (Foreground App Polling, Periodic Screen/Camera Checks)
1. **Feature ID:** `STN-24`
2. **Exact feature name:** Background `Awareness` & Moment-Aware Proactive Speech
3. **Reference page or menu:** `/privacy` (§6.5, §6.7), `/blog/ai-that-can-see-your-screen`, `/features/offline-private`
4. **Observed behavior:** Polls active desktop window title/idle state ~1x/min, periodically captures screenshot & up to 3 webcam stills (suppressing incognito/password managers & active calls), asks gateway whether to initiate conversation.
5. **Required inputs:** Active window state + periodic screenshot/camera + on-by-default toggle in title bar.
6. **Expected outputs:** Proactive spoken comment or mobile push notification when relevant.
7. **User interaction:** Switch `Awareness` & `Camera` on/off anytime.
8. **External service dependency:** Stonic gateway (`Google`) + vision AI model.
9. **Permission requirements:** **Android Platform Blockers:** Continuous background screen capture (`MediaProjection`) requires an explicit per-session OS consent dialog every start on Android 10–15 and shows a prominent system recording icon; silent background camera capture is blocked/flagged by Android 12+ Privacy Dashboard green dot & Play Policy; reading other apps' active windows requires `PACKAGE_USAGE_STATS` (Play-restricted sensitive permission).
10. **Android implementation approach:** **Privacy-First Native Adaptation (Do NOT implement silent background screen/camera spying):**
    - Replace background screen spying with **Schedule/Habit/Context Awareness** (upcoming tasks, time of day, battery/offline state, focus timer transitions) firing opt-in local notifications or spoken check-ins.
    - Replace silent screen capture with **Explicit User-Triggered "Analyze Screen / Photo"** via Share Sheet (`ACTION_SEND`), Photo Picker (`PickVisualMedia`), or user-initiated single-session `MediaProjection` if specifically requested.
11. **Technical limitations:** Silent 24/7 background screen scraping & hidden webcam snapshots violate Android OS security architecture and Google Play User Data policies.
12. **Test cases:** Verify proactive task check-in works strictly from local schedule without hidden screen/camera access; verify Photo Picker / Share intent analyzes user-selected screen captures cleanly.
13. **Audit evidence:** `stonicai.com/privacy` (§6.5, §6.7), `/features/offline-private`.
14. **Implementation priority:** **P1 (Redefined Within Android Privacy & Play Policy Rules)**

#### `STN-25` — Confirmation Gate Before Risky Actions
1. **Feature ID:** `STN-25`
2. **Exact feature name:** Explicit Pre-Execution Confirmation (`Waiting for your OK`)
3. **Reference page or menu:** `/features/desktop-automation`, `/changelog` (`v3.1.20`)
4. **Observed behavior:** Before deleting files, making destructive changes, or clicking Send on external apps, assistant pauses and asks the user to confirm `"Yes"` or cancel.
5. **Required inputs:** Risky action proposal + explicit user voice/tap approval.
6. **Expected outputs:** Executes only once approved; aborts cleanly on denial without infinite prompt loops (`v3.1.20` fix).
7. **User interaction:** Tap Confirm/Cancel dialog or say `"Yes"` / `"Cancel"`.
8. **External service dependency:** None.
9. **Permission requirements:** None.
10. **Android implementation approach:** Extend LIFE AI's existing `HealthAdjustmentProposal` & `MessageDraft` preview dialogs (`MainActivity.kt`) as a universal `PendingActionConfirmation` pattern for deletions, bulk edits, or external app handoffs.
11. **Technical limitations:** None.
12. **Test cases:** Trigger message draft or health shift -> confirm dialog appears -> verify zero side effects before tap.
13. **Audit evidence:** `stonicai.com/features/desktop-automation`, `/changelog` (`v3.1.20`).
14. **Implementation priority:** **P0 (Pattern Active in LIFE AI)**

---

### Category: File Management & Document Analysis

#### `STN-26` — File Search, Folder Creation & Large-File Discovery
1. **Feature ID:** `STN-26`
2. **Exact feature name:** Single-Ask Local File Finder & Folder Helper
3. **Reference page or menu:** `/features/desktop-automation`, `/features/offline-private`
4. **Observed behavior:** Finds saved files, identifies large downloads, creates a folder, or opens a local item on request without uploading unrelated files.
5. **Required inputs:** File search term, extension/size filter, or folder name.
6. **Expected outputs:** Matching file list with tap-to-open or created folder inside user-approved directory.
7. **User interaction:** Ask *"Find my PDF from Downloads"* or browse in `My Files`.
8. **External service dependency:** None (on-device).
9. **Permission requirements:** Android 10+ **Scoped Storage**: `MANAGE_EXTERNAL_STORAGE` (All Files Access) is prohibited by Google Play for non-dedicated file-manager assistants. Use **Storage Access Framework (`Intent.ACTION_OPEN_DOCUMENT_TREE` + `DocumentFile`)** on user-picked folders (e.g., `Downloads` / `Documents`) + **`MediaStore` Downloads/Media query** + **`ActivityResultContracts.OpenDocument`**.
10. **Android implementation approach:** Add `My Files` hub matching user visual brief (`/public/assets/aistudio/...`) backed by SAF tree URI persisted via `takePersistableUriPermission` + `MediaStore.Downloads` (API 29+) for instant offline search, folder creation (`DocumentFile.createDirectory`), and large-file sorting.
11. **Technical limitations:** Cannot scan arbitrary private directories of other apps or `/Android/data`; requires user to pick root folder once via Android system folder picker.
12. **Test cases:** Persist SAF tree URI -> list/filter files by size/name -> create folder inside granted tree cleanly.
13. **Audit evidence:** `stonicai.com/features/desktop-automation`, `/features/offline-private`, user brief image (*My Files / File Assistant*).
14. **Implementation priority:** **P1 (Android Scoped-Storage Compliant)**

#### `STN-27` — Multimodal Photo & Document Analysis (Up to 50 MB / Paperclip)
1. **Feature ID:** `STN-27`
2. **Exact feature name:** Paperclip File/Photo Attachment & Remote 50 MB Upload Analysis
3. **Reference page or menu:** `/changelog` (`v3.1.20`, `v3.1.30`), `/features/offline-private`, `/privacy` (§6.1)
4. **Observed behavior:** Attach or paste pictures, PDFs, or Word documents (up to 50 MB from Stonic Remote or PC paperclip) for spoken/text analysis (`v3.1.20` fixed PDF crash; `v3.1.30` requires Claude brain on remote).
5. **Required inputs:** Image, PDF, or text/DOCX file URI + user question.
6. **Expected outputs:** Extracted answers/summaries citing only user-shared content without server retention.
7. **User interaction:** Tap attachment icon in `AiAssistantSheet` (`Photo` or `Document`), ask question.
8. **External service dependency:** Multimodal Gemini API (`gemini-4-hydrogen` supports images/PDF inline up to ~20 MB; larger PDFs chunked locally via `PdfRenderer` / text extraction).
9. **Permission requirements:** Zero-permission `ActivityResultContracts.PickVisualMedia` for images + `ActivityResultContracts.OpenDocument` for PDF/DOCX/TXT.
10. **Android implementation approach:** Use `ContentResolver.openInputStream` -> inline `Part` (`inlineData` < 20 MB) or `PdfRenderer` page bitmap/text chunking for >20 MB PDFs sent to `Firebase.ai.generativeModel("gemini-4-hydrogen")`.
11. **Technical limitations:** Firebase AI inline payload cap is 20 MB; 20–50 MB files require local `PdfRenderer` page compression or DOCX XML text extraction prior to sending.
12. **Test cases:** Attach PDF/JPG -> verify MIME detection, size guard, and `Content` generation without requesting `READ_EXTERNAL_STORAGE`.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.20`, `v3.1.30`), `/privacy` (§6.1).
14. **Implementation priority:** **P1**

---

### Category: Web Research

#### `STN-28` — `Your World` Daily Memory-Driven Web Briefings + `Around You` Weather
1. **Feature ID:** `STN-28`
2. **Exact feature name:** `Your World` (3 Daily Personalized Web Picks + Summary) & `Around You` Weather
3. **Reference page or menu:** `/` homepage (*Your World*), `/changelog` (`v3.1.21`, `v3.1.22`)
4. **Observed behavior:** Once per day, uses saved memories + timezone/city (never raw IP geolocation) to fetch 3 personalized web updates + local weather alongside a 3D globe; tapping a pick opens a chat about it.
5. **Required inputs:** Local memory topics + timezone/chosen city.
6. **Expected outputs:** 3 concise cards + 1 action summary + current weather snapshot.
7. **User interaction:** View daily briefing cards on Explore/Dashboard -> tap *"Ask ARIA about this"*.
8. **External service dependency:** Web search / Gemini Grounding (Google Search tool in Firebase AI / Gemini or free Open-Meteo weather API by city/timezone, zero GPS needed).
9. **Permission requirements:** `INTERNET` (Zero `ACCESS_FINE_LOCATION` needed if city/timezone-derived!).
10. **Android implementation approach:** Add `Explore` tab (already depicted in user brief `Home | Explore | Mic | History | Profile`) displaying daily cached `Your World` briefing (stored in Room for offline access) + timezone/city Open-Meteo weather card + tap-to-discuss in `AiAssistantSheet`.
11. **Technical limitations:** Firebase AI Google Search grounding requires supported model/config verification during Phase 02; offline shows last cached daily brief cleanly.
12. **Test cases:** Generate daily brief once per 24h -> cache locally -> tap card -> seed chat prompt in `AiAssistantSheet`.
13. **Audit evidence:** `stonicai.com/` homepage, `stonicai.com/changelog` (`v3.1.21`, `v3.1.22`).
14. **Implementation priority:** **P2**

---

### Category: Communication

#### `STN-29` — Quick Voice Messaging (`Send a WhatsApp message to Ali`)
1. **Feature ID:** `STN-29`
2. **Exact feature name:** Spoken Messaging Dictation & Handoff
3. **Reference page or menu:** `/features/voice-control`, `/features/desktop-automation`, `/guide`
4. **Observed behavior:** Dictate recipient and short message while staying in current workflow; confirms before sending (`v3.1.20`).
5. **Required inputs:** App (`WhatsApp`, `Messenger`, `IMO`), recipient name, message text.
6. **Expected outputs:** Pre-filled confirmed draft handed off cleanly to target Android messenger app.
7. **User interaction:** Speak command -> inspect Contact + Message preview dialog -> tap **Open WhatsApp** (or cancel).
8. **External service dependency:** Installed messaging app (`com.whatsapp`, `com.whatsapp.w4b`, `com.facebook.orca`, `com.imo.android.imoim`).
9. **Permission requirements:** Optional `READ_CONTACTS` (graceful fallback to manual phone number / chooser if denied) + `<queries>` entries in manifest.
10. **Android implementation approach:** **Already Implemented** in `AriaCommandBrain.parseMessagingCommand()`, `ContactsHelper.kt`, `MessagingHandoffHelper.kt`, and confirmation sheet in `MainActivity.kt`.
11. **Technical limitations:** Android forbids third-party apps from silently auto-clicking "Send" inside WhatsApp/Messenger without Accessibility abuse; user performs the final send tap in the target app.
12. **Test cases:** `messaging command extracts WhatsApp recipient and message` passes in `AriaUnitTest`.
13. **Audit evidence:** `stonicai.com/guide`, `/features/voice-control`, `/changelog` (`v3.1.20`).
14. **Implementation priority:** **P0 (Already Built in LIFE AI)**

---

### Category: Integrations

#### `STN-30` — Dual AI Engine Selector (`Stonic Cloud` vs Custom API Keys & Provider Error Cards)
1. **Feature ID:** `STN-30`
2. **Exact feature name:** `Settings → AI Engine` Provider Switch & Quota/Error Diagnostics
3. **Reference page or menu:** `/changelog` (`v3.1.21`, `v3.1.26`), `/cloud`, `/privacy` (§6.2, §9)
4. **Observed behavior:** Clear switch between managed Cloud gateway (`Stonic Cloud`) and user's own AI provider API keys (`BYO Key`, encrypted/kept locally, sent per request via gateway); surfaces explicit cards for rate-limit, geo-block, or quota exhaustion.
5. **Required inputs:** Engine selection + optional user key + prompt.
6. **Expected outputs:** Routed inference + clear actionable error card on 429/403/timeout.
7. **User interaction:** Inspect AI status/mode in Settings.
8. **External service dependency:** **On LIFE AI Android:** Firebase AI Logic (`Firebase.ai` + Play Integrity / App Check — requires **zero API keys** from users). Optionally expose local offline-only vs Cloud AI toggle cleanly without demanding developer API keys.
9. **Permission requirements:** `INTERNET`.
10. **Android implementation approach:** Preserve zero-key **Firebase AI Logic** (`LifeAiAssistant.kt`) with App Check (`AppCheckHelper.kt`) as the primary zero-friction AI engine, plus an **Offline Local-Only Mode** switch in Settings so privacy-focused users can block all outbound AI calls cleanly. Do not add end-user API key entry unless explicitly requested.
11. **Technical limitations:** Live Gemini replies require network; local `AriaCommandBrain` keeps core task/routine/voice/health flows functional 100% offline.
12. **Test cases:** Simulate network/timeout exception -> verify explicit fallback card and offline command guidance (`LifeAiViewModel`).
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.21`, `v3.1.26`), `/cloud`.
14. **Implementation priority:** **P1**

---

### Category: User Personalization

#### `STN-31` — Character Persona, Custom Naming, Visual Looks & Living Theme
1. **Feature ID:** `STN-31`
2. **Exact feature name:** Customizable Persona (`Assistant / Mentor / Best Friend / Custom`), Custom Name, Looks & Living Scene
3. **Reference page or menu:** `/` homepage, `/changelog` (`v3.1.16`, `v3.1.19`, `v3.1.22`)
4. **Observed behavior:** Choose archetype or custom instructions, name character (updates voice wake word automatically), pick avatar hairstyles (`Characters → Look`), fold side panels, and toggle `Living wallpaper` deep-space desktop background.
5. **Required inputs:** Character archetype, custom name, theme/avatar style.
6. **Expected outputs:** AI adopts persona tone + custom name in prompts & greeting; animated visual avatar reacts while listening/speaking.
7. **User interaction:** Customize ARIA persona/tone, theme (`System / Light / Dark`), and animated voice orb.
8. **External service dependency:** System instruction injection into `LifeAiAssistant`.
9. **Permission requirements:** None (unless user ever sets Android system Live Wallpaper via `WallpaperManager`, unnecessary for core app).
10. **Android implementation approach:** Add `ariaPersonaMode` (`ASSISTANT`, `MENTOR`, `COMPANION`, `CUSTOM`), custom assistant name (default `ARIA`), and custom persona bio inside `PreferencesEntity` -> injected into `LifeAiAssistant.systemInstructionFor()`, paired with reactive Jetpack Compose Voice Orb (`Canvas` waveform/glow matching user brief infographic).
11. **Technical limitations:** Desktop 3D Windows live-wallpaper replacement does not translate to standard Android launcher home screens without a separate `WallpaperService`; in-app live animated dark/cyan ARIA interface delivers the mobile equivalent cleanly.
12. **Test cases:** Change persona to `Mentor` -> inspect generated `systemInstructionFor()` prompt contains persona directive.
13. **Audit evidence:** `stonicai.com/` homepage, `/changelog` (`v3.1.16`, `v3.1.19`, `v3.1.22`).
14. **Implementation priority:** **P1**

---

### Category: Notifications

#### `STN-32` — Cross-Device / Proactive Push Notifications
1. **Feature ID:** `STN-32`
2. **Exact feature name:** Proactive Alerts & Phone Notification Delivery
3. **Reference page or menu:** `/privacy` (§6.9)
4. **Observed behavior:** When enabled on mobile, gateway pushes short awareness alerts via browser Web Push (`Google/Apple/Mozilla/Microsoft`).
5. **Required inputs:** Notification opt-in + reminder/schedule/proactive trigger.
6. **Expected outputs:** Native alert on lock screen / notification shade.
7. **User interaction:** Receive, tap to open ARIA, or snooze/complete directly.
8. **External service dependency:** None needed for local task/routine alarms (`AlarmManager` + `WorkManager`); FCM optional only if cross-device push is added later.
9. **Permission requirements:** `POST_NOTIFICATIONS` (runtime permission on Android 13+ / API 33+).
10. **Android implementation approach:** Already built using native Android `NotificationCompat` channels (call alarms, standard reminders, background voice service) + `WorkManager` (`SyncWorker`).
11. **Technical limitations:** Android 13+ requires explicit runtime `POST_NOTIFICATIONS` permission grant.
12. **Test cases:** Schedule reminder -> verify notification channel creation and tap `PendingIntent` routing.
13. **Audit evidence:** `stonicai.com/privacy` (§6.9).
14. **Implementation priority:** **P0 (Already Built Locally)**

---

### Category: Security

#### `STN-33` — Local `Face Lock` & Passcode Privacy Gate
1. **Feature ID:** `STN-33`
2. **Exact feature name:** Optional On-Device Biometric / Face Lock & Encrypted Passcode
3. **Reference page or menu:** `/privacy` (§6.8), `/features/offline-private`
4. **Observed behavior:** Opt-in lock computes a local face print and hashed passcode strictly on-device (zero cloud transmission) before opening the app.
5. **Required inputs:** Enable toggle + biometric / passcode verification.
6. **Expected outputs:** App locked on launch until biometric/device credential succeeds.
7. **User interaction:** Toggle `App Lock` in Settings/Privacy -> verify fingerprint/face/PIN on launch.
8. **External service dependency:** None (on-device hardware keystore).
9. **Permission requirements:** `USE_BIOMETRIC` (normal permission, **already declared in `AndroidManifest.xml`**!). No raw `CAMERA` permission needed when delegating cleanly to Android `BiometricManager` / `BiometricPrompt`!
10. **Android implementation approach:** Wire **`androidx.biometric:biometric`** (`BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`) gated by `appLockEnabled` preference in `SettingsScreen` + `MainActivity` resume gate.
11. **Technical limitations:** Samsung Galaxy A54 uses secure optical Fingerprint + Android strong biometrics; Android `BIOMETRIC_STRONG` covers hardware fingerprint (and strong face unlock where supported), which is safer and zero-camera-permission compared to rolling custom insecure face recognition.
12. **Test cases:** Toggle `appLockEnabled` -> verify `BiometricManager.canAuthenticate()` check and lock overlay gating prior to displaying private tasks/memories.
13. **Audit evidence:** `stonicai.com/privacy` (§6.8), `/features/offline-private`.
14. **Implementation priority:** **P1**

---

### Category: Privacy

#### `STN-34` — Granular Privacy Controls, Incognito/Password-Manager Exclusion & Signed Integrity
1. **Feature ID:** `STN-34`
2. **Exact feature name:** Privacy Control Center, No-Audio-Storage Guarantee & Sensitive Window Exclusion
3. **Reference page or menu:** `/features/offline-private`, `/privacy` (§6.2, §6.5, §6.7), `/changelog` (`v3.1.29`)
4. **Observed behavior:** Audio recordings are never stored; data never trains AI models; private browsing and password manager windows are excluded; per-feature toggles turn off Camera/Awareness/Memory cleanly; app binaries verify digital publisher signatures.
5. **Required inputs:** User privacy toggle states; signed APK delivery.
6. **Expected outputs:** Instant shutdown of mic/camera/memory/cloud telemetry per toggle; transparent "What stays on device vs What goes to AI" summary card.
7. **User interaction:** Review Privacy & Security card (`Privacy & Control`), toggle switches anytime.
8. **External service dependency:** None for local storage & exclusions.
9. **Permission requirements:** Least-privilege Android permissions only.
10. **Android implementation approach:** Build a dedicated **Privacy & Security Dashboard** (already featured in user brief graphic) surfacing live status of: `Always-Ready Mic` toggle, `Cloud Sync` toggle, `Offline-Only AI Lock` toggle, `Memory Auto-Learn` toggle, `App Biometric Lock`, and one-tap **Wipe All Local Data** / **Export JSON Backup**. Note: Android's native `FLAG_SECURE` / system privacy prevents screenshots of banking/password-manager apps automatically.
11. **Technical limitations:** None.
12. **Test cases:** Toggle Privacy switches off -> verify `AriaVoiceService` stops and cloud/AI flags block external calls.
13. **Audit evidence:** `stonicai.com/features/offline-private`, `/privacy` (§6), user brief image.
14. **Implementation priority:** **P0**

---

### Category: Settings

#### `STN-35` — Categorized Settings Hub, `Explore` Guided Tour & Usage Status Cards
1. **Feature ID:** `STN-35`
2. **Exact feature name:** Organized Settings Sections (`Voice & Audio`, `AI Engine`, `Chat`, `Memory`, `Remote`, `Tutorials`), `Explore` Tour & Live Usage Balance
3. **Reference page or menu:** `/changelog` (`v3.1.19`, `v3.1.21`, `v3.1.22`, `v3.1.26`, `v3.1.29`), `/cloud`
4. **Observed behavior:** Categorizes preferences clearly; provides interactive 2–3 minute spoken `Explore` walkthrough on first launch (replayable anytime); displays current usage quota and clear server-maintenance / reconnection notices (`v3.1.27`).
5. **Required inputs:** User preference updates + `Explore` trigger.
6. **Expected outputs:** Interactive onboarding tour + structured Settings cards + clear offline/server status banners.
7. **User interaction:** Tap `Explore` or adjust settings in Profile/Settings tab.
8. **External service dependency:** None for tour & settings storage.
9. **Permission requirements:** None.
10. **Android implementation approach:** Organize `SettingsScreen.kt` (or `Profile` tab) into clean collapsible/grouped sections (`Voice & Audio`, `AI & Memory`, `Privacy & Security`, `Backup & Sync`, `Device Reliability / Samsung Battery Guide`, `Explore ARIA Tour`), and add a first-run interactive `ExploreAriaDialog` replayable from header/Explore tab.
11. **Technical limitations:** Live quota balance is not needed on Firebase AI Logic unless rate-limited (surface graceful `QuotaExceededException` status card).
12. **Test cases:** Replay `Explore` tour -> step through all pages -> verify settings persistence across restarts.
13. **Audit evidence:** `stonicai.com/changelog` (`v3.1.19`, `v3.1.22`, `v3.1.26`, `v3.1.29`), user brief graphic.
14. **Implementation priority:** **P1**

---

### Category: Billing, Licensing & Support (Reference Business Model)

#### `STN-36` — Stonic Licensing (`$79` Lifetime / `$19–$49` Cloud) & Support Channels
1. **Feature ID:** `STN-36`
2. **Exact feature name:** Commercial Licence Tiers, Multi-Payment Checkout & WhatsApp/Email Support
3. **Reference page or menu:** `/pricing`, `/cloud`, `/contact`, `/terms`, `/refund`, `/delivery`
4. **Observed behavior:** Desktop app download is free, activated via Google email after $79 Lifetime purchase (up to 3 Windows PCs + Month 1 Cloud + daily free fallback allowance), or optional $19 Basic / $49 Power monthly Cloud plans via Polar (cards) or manual verification (JazzCash, USDT, Binance Pay, Redot Pay, Bank Transfer). Includes WhatsApp community & email support (`support@stonicai.com`).
5. **Required inputs:** Google account email + payment.
6. **Expected outputs:** Account-bound licence entitlement.
7. **User interaction:** N/A for commercial purchase (LIFE AI is **Free-First & Open-Access** on user's Android device & Firebase backend).
8. **External service dependency:** Polar, Supabase, Netlify, Resend, WhatsApp (`stonicai.com` backend).
9. **Permission requirements:** None.
10. **Android implementation approach:** Preserve **100% Free-First / Offline-First** LIFE AI architecture (zero paywall unless user ever requests Google Play Billing). Retain Help / Troubleshooting guide inside Settings.
11. **Technical limitations:** Play Store apps selling digital subscriptions must use Google Play Billing rather than external card/crypto checkouts (`Play Policy`).
12. **Test cases:** Verify zero unrequested paywalls or unauthorized billing code in LIFE AI.
13. **Audit evidence:** `stonicai.com/pricing`, `/cloud`, `/contact`, `/terms`.
14. **Implementation priority:** **Reference Only (Not Required for Free-First LIFE AI)**

---

### Category: Authenticated / Inaccessible Sections

#### `STN-37` — Disallowed Web Portals & Uninspected Desktop Runtime UI
1. **Feature ID:** `STN-37`
2. **Exact feature name:** `/stonic-hq`, `/desktop-login`, `/checkout`, `/vault`, and Live `.exe` Desktop Sub-Menus
3. **Reference page or menu:** `robots.txt` (`Disallow:`), `download` (`Stonic-AI-Setup-3.1.30.exe`)
4. **Observed behavior:** All 4 routes return unauthenticated SPA shells without public feature content; desktop binary cannot be executed without Windows PC & active paid licence.
5. **Required inputs:** Authenticated STONIC AI customer session + Windows 10/11 host.
6. **Expected outputs:** User-authorized screenshots if deeper visual fidelity to those internal screens is desired.
7. **User interaction:** Restricted behind authentication.
8. **External service dependency:** Supabase Auth & Windows desktop runtime.
9. **Permission requirements:** N/A.
10. **Android implementation approach:** Do not guess hidden internal screens; request optional screenshots from user only if they want parity with any internal `/stonic-hq` or `.exe` screen not covered in `/changelog` and `/privacy`.
11. **Technical limitations:** Access blocked without authorization (honestly reported per audit protocol).
12. **Test cases:** Verified HTTP 200 thin 6,520-byte SPA shell (`robots.txt` disallow confirmed).
13. **Audit evidence:** `https://stonicai.com/robots.txt`, HTTP check on `/stonic-hq`, `/desktop-login`, `/checkout`, `/vault`.
14. **Implementation priority:** **ACCESS BLOCKED (Request User Screenshots if Needed)**
