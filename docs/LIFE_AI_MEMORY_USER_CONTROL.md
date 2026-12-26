# LIFE AI — ARIA: User Control & Multilingual Commands (Phase 09)

## 1. Memory Dashboard Entry Points
Users can open the Personal Memory Dashboard from three places:
- **Dashboard Quick Action**: `"Memory"` pill (`testTag = "quick_memory"`)
- **Settings Screen**: Section 4C Personal Memory Quick Control card (`settings_memory_switch`, `settings_open_memory_button`)
- **AI Assistant Sheet**: Psychology icon button in the assistant header

## 2. Dashboard Capabilities (`MemoryDashboardScreen.kt`)
- **Master ON/OFF Switch**: Immediately enables or disables memory retrieval across Chat and Voice.
- **Cloud Disclosure Banner**: Explains that only relevant memory snippets are included in cloud prompts when memory is ON.
- **Security & Backup Status Card**: Displays active encryption scheme (`Android Keystore (AES-256-GCM)` or honest fallback), encrypted record ratio, total memory count, last backup timestamp/count, and **Export / Import** actions.
- **Search & Category Filters**: Live search across titles, content, and categories; horizontal filter chips for all 11 built-in categories plus user-created custom categories and a `+ Category` action.
- **Full CRUD & Bulk Management**:
  - Add new memory (`MemoryEditorDialog`) with live `MemoryPrivacyGuard` feedback, category selector, importance level (`LOW`/`NORMAL`/`HIGH`/`CRITICAL`), and explicit sensitive-data consent checkbox when flagged.
  - Edit existing memory (preserves original `id` and `createdAtMs`).
  - Single delete with confirmation (`ConfirmMemoryDeleteDialog`).
  - Multi-select bulk mode with confirmed bulk delete.
- **Localized UI (`MemoryStrings.kt`)**: Complete copy in Bengali (`bn`), English (`en`), and Arabic (`ar`).
- **Back Navigation**: Integrated with `BackHandler` in `MainActivity.kt`.

## 3. Natural-Language Memory Commands (`MemoryCommandParser.kt`)
Commands work identically across **Chat** and **Voice** via `AriaCommandBrain` -> `AriaLocalAction.MemoryAction`:

| Action | Example English | Example Bengali | Example Arabic | Behavior |
| :--- | :--- | :--- | :--- | :--- |
| Save | `"ARIA, remember that I prefer Bengali."` | `"আমার পছন্দগুলো মনে রাখো।"` | `"تذكر تفضيلاتي."` | Creates inline `PendingMemorySuggestion` card (never silently saves). |
| Recall | `"What did I say before?"` | `"আমি আগে কী বলেছিলাম?"` | Recall phrasing | Searches saved memories and reports matching facts or honestly states none found. |
| Update | `"Update this preference..."` | `"এই তথ্যটি পরিবর্তন করো।"` | Update phrasing | Shows `PendingMemoryUpdate` confirmation card. |
| Forget | `"Forget this memory"` | `"এই তথ্যটি ভুলে যাও।"` | Forget phrasing | Shows `PendingMemoryDeletion` confirmation card. |
| Show Saved | `"Show my saved preferences."` | `"আমার সংরক্ষিত তথ্য দেখাও।"` | `"اعرض تفضيلاتي"` | Opens Memory Dashboard filtered to the requested category. |
| Toggle ON/OFF | `"Turn off personal memory."` | `"মেমোরি বন্ধ করো"` | `"فعّل الذاكرة"` | Immediately flips `memoryEnabled` in Room preferences. |

## 4. Duplicate & Sensitive Approval Flow
In `AiAssistantSheet.kt`:
- If a save proposal matches an existing memory's SHA-256 hash, the approval card displays the existing title and lets the user decide whether to overwrite it.
- If `MemoryPrivacyGuard` flags sensitive personal details (health, government ID, address/contact, financial), the save button remains gated until the user ticks the explicit sensitive-data consent checkbox.
- Hard-blocked secrets (passwords, OTPs, API keys, private keys, Luhn payment cards, banking PINs) are rejected before persistence.
