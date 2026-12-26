# LIFE AI — ARIA: Personal Memory System Architecture (Phase 09)

## 1. Overview
Phase 09 adds a persistent, encrypted, user-controlled Personal Memory System to **LIFE AI — ARIA** (`applicationId = com.aistudio.lifeai.kxrqvn`, `namespace = com.example`). Memories are stored inside the existing Room database (`life_ai_offline.db`, upgraded from schema `version = 2` to `version = 3`) rather than a second conflicting database.

Key architectural principles:
- **User-approved writes only** — conversations are never auto-saved. Save, update, and forget commands produce inline confirmation proposals.
- **Minimal context injection** — only the top relevant saved facts (max 5, meeting minimum relevance threshold) are appended to cloud AI prompts when `memoryEnabled == true`.
- **Encryption at rest** — `AndroidKeystoreMemoryCipher` uses Android Keystore AES-256-GCM when available, with honest status reporting when unavailable (e.g., JVM test sandboxes).
- **Multilingual (`bn`, `en`, `ar`)** — built-in categories, UI copy, command parsing, privacy rules, and cross-lingual retrieval support Bengali, English, and Arabic.
- **Zero extra storage permissions** — export and import use Android Storage Access Framework (`CreateDocument` / `OpenDocument`).

## 2. Module Layout
| Layer | File | Responsibility |
| :--- | :--- | :--- |
| Domain & Room Entities | `app/src/main/java/com/example/memory/MemoryModels.kt` | Enums (`MemoryImportance`, `MemorySource`, `BuiltInMemoryCategory`), Room entities (`MemoryEntity`, `MemoryCategoryEntity`), domain models, pending approval models, and `MemoryCommand` sealed interface. |
| Encryption & Hashing | `app/src/main/java/com/example/memory/MemoryCipher.kt` | `MemoryCipher`, `MemoryHasher` (SHA-256), `AesGcmMemoryCipher` (`enc:v1:<iv>:<ct>`), `AndroidKeystoreMemoryCipher` (alias `life_ai_memory_aes_v1`). |
| Privacy Guard | `app/src/main/java/com/example/memory/MemoryPrivacyGuard.kt` | Hard-blocks API keys, tokens, private keys, passwords, OTP/2FA/PIN/CVV, banking secrets, and Luhn-validated payment cards; flags health, government ID, contact/address, and financial entries for explicit consent; sanitizes outbound prompt text. |
| Command Parser | `app/src/main/java/com/example/memory/MemoryCommandParser.kt` | Parses `bn`/`en`/`ar` save, recall, update, forget, show-saved, and toggle-memory commands and infers categories. |
| Retrieval Engine | `app/src/main/java/com/example/memory/MemoryRetriever.kt` | Unicode tokenization, stop-word removal (`bn`/`en`/`ar`), 10 cross-lingual concept groups, relevance scoring, dashboard search, and minimal prompt-context formatting. |
| Backup Codec | `app/src/main/java/com/example/memory/MemoryBackupCodec.kt` | Validated JSON export (`LIFE_AI_MEMORY`, schema `1`) and dry-run `previewImport` with duplicate detection and secret filtering. |
| Data Access | `app/src/main/java/com/example/memory/MemoryDao.kt` | Reactive Flow and suspend CRUD queries for `memories` and `memory_categories`. |
| Repository | `app/src/main/java/com/example/memory/MemoryRepository.kt` | Orchestrates encryption/decryption, privacy checks, duplicate detection, custom categories, retrieval, access tracking, and export/import. |
| UI & Localization | `app/src/main/java/com/example/ui/screens/MemoryStrings.kt`, `MemoryDialogs.kt`, `MemoryDashboardScreen.kt` | Localized `bn`/`en`/`ar` strings, editor/category/delete/import-preview dialogs, and the Memory Dashboard screen. |

## 3. Integration With Existing Phases
- **`LifeAiDatabase.kt`**: Added `MemoryEntity`, `MemoryCategoryEntity`, `memoryDao()`, `version = 3`, and non-destructive `MIGRATION_2_3`.
- **`Models.kt` & `LifeAiRepository.kt`**: Added `memoryEnabled`, `lastMemoryBackupAtMs`, and `lastMemoryBackupCount` to `PreferencesEntity` and preserved local values during Firestore preference merges.
- **`AriaCommandBrain.kt`**: Added `AriaLocalAction.MemoryAction(command)` routed locally via `MemoryCommandParser.parse(...)` right after `CallCommandUtils.extractCallTarget`.
- **`LifeAiAssistant.kt`**: Added optional `memoryContext: String = ""` parameter to `streamReply(...)`, appended only when non-blank.
- **`LifeAiViewModel.kt`**: Holds memory `StateFlow`s, handles `AriaLocalAction.MemoryAction` for both Chat and Voice inputs, retrieves minimal memory context only when `prefs.memoryEnabled == true`, and exposes CRUD/backup/import actions.
- **`AiAssistantSheet.kt`**: Added header shortcut to Memory Dashboard plus inline confirmation cards for pending saves, updates, and deletions (including sensitive-data consent and duplicate overwrite controls).
- **`DashboardScreen.kt`, `SettingsScreen.kt`, `MainActivity.kt`**: Added quick-access entry points, master ON/OFF switch, `BackHandler` navigation, and SAF document launchers for `life_ai_memories.json`.

## 4. Built-in Categories (11)
1. `personal_profile` — Personal Profile / ব্যক্তিগত প্রোফাইল / الملف الشخصي
2. `preferences` — Preferences / পছন্দসমূহ / التفضيلات
3. `interests` — Interests / আগ্রহ / الاهتمامات
4. `important_projects` — Important Projects / গুরুত্বপূর্ণ প্রজেক্ট / المشاريع المهمة
5. `work_context` — Work Context / কাজের তথ্য / سياق العمل
6. `daily_routines` — Daily Routines / দৈনিক রুটিন / الروتين اليومي
7. `important_dates` — Important Dates / গুরুত্বপূর্ণ তারিখ / التواريخ المهمة
8. `communication_prefs` — Communication Preferences / যোগাযোগের পছন্দ / تفضيلات التواصل
9. `long_term_goals` — Long-term Goals / দীর্ঘমেয়াদি লক্ষ্য / الأهداف طويلة المدى
10. `conversation_summaries` — Conversation Summaries / আলাপের সারসংক্ষেপ / ملخصات المحادثات
11. `ongoing_tasks` — Ongoing Tasks / চলমান কাজ / المهام الجارية

Users can also create and delete custom categories stored in `memory_categories`.
