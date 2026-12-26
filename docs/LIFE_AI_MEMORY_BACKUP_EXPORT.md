# LIFE AI — ARIA: Memory Backup, Export & Import (Phase 09)

## 1. Zero-Permission File Access
Export and import use Android Storage Access Framework (SAF) launchers in `MainActivity.kt`:
- **Export**: `ActivityResultContracts.CreateDocument("application/json")` (default filename: `life_ai_memories.json`)
- **Import**: `ActivityResultContracts.OpenDocument` filtered to JSON documents

No broad storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_*`, `MANAGE_EXTERNAL_STORAGE`) are declared in `AndroidManifest.xml` or present in the APK.

## 2. Export Format (`MemoryBackupCodec.kt`)
```json
{
  "app": "LIFE_AI_MEMORY",
  "schemaVersion": 1,
  "exportedAtMs": 1735200000000,
  "customCategories": [
    { "id": "custom_study", "name": "Study" }
  ],
  "memories": [
    {
      "id": "mem_...",
      "title": "Language",
      "content": "I prefer Bengali",
      "categoryId": "preferences",
      "importance": 2,
      "source": "USER_MANUAL",
      "languageCode": "bn",
      "createdAtMs": 1735200000000,
      "updatedAtMs": 1735200000000
    }
  ]
}
```
- **Intentional Readability Note**: Exported JSON contains decrypted user memory text so users can inspect, back up, and move their own data across devices. Users should store exported files in a trusted location.
- Exporting updates `lastMemoryBackupAtMs` and `lastMemoryBackupCount` in `preferences`, reflected in the Memory Dashboard status card.

## 3. Safe Import Pipeline (`previewImport` -> `MemoryImportPreviewDialog` -> `applyImport`)
1. **Format Check**: Rejects any file whose `"app"` field is not `"LIFE_AI_MEMORY"`.
2. **Length & Validity Checks**: Trims and caps `title` (`120`), `content` (`2,000`), category `id` (`64`), and category `name` (`60`). Empty/non-object entries increment `invalidCount`.
3. **Privacy Screening**: Every candidate entry is scanned by `MemoryPrivacyGuard.inspect(...)`. Hard-blocked secrets (passwords, OTPs, API keys, cards, banking PINs) are excluded and counted in `blockedSensitiveCount`.
4. **Duplicate Detection**: Compares incoming SHA-256 `contentHash` and `id` against both existing DB rows and earlier items in the same import file.
5. **User Confirmation**: `MemoryImportPreviewDialog` shows totals for new records, duplicates, blocked sensitive entries, and invalid entries. The user explicitly chooses **Skip Duplicates** or **Replace Duplicates**—imports never silently overwrite existing memories.
6. **Encryption on Write**: Accepted records are re-encrypted at rest by `MemoryRepository` before insertion into `life_ai_offline.db` with `source = IMPORT`.

## 4. Verification
Verified in `PersonalMemoryTest`:
- Round-trip export/import detects 1 duplicate and 0 new records against the same database.
- `applyImport(replaceDuplicates = false)` imports `0` records when only duplicates exist.
- Tampered JSON containing a password entry imports `1` valid record and blocks `1` (`blockedSensitiveCount == 1`).
- Invalid format (`{"app":"WRONG"}`) returns failure cleanly.
