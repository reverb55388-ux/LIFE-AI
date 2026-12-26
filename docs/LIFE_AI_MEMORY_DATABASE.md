# LIFE AI — ARIA: Memory Database Schema & Migration (Phase 09)

## 1. Single Database Strategy
Phase 09 extends the existing Room database **`life_ai_offline.db`** (`com.example.data.LifeAiDatabase`) instead of introducing a second database.

- **Previous version**: `2`
- **Current version**: `3`
- **Migration path**: `MIGRATION_1_2`, `MIGRATION_2_3` (non-destructive, additive only)
- **Existing tables preserved**: `tasks`, `routines`, `habits`, `notes`, `important_events`, `preferences`, `sync_queue`, `chat_messages`
- **New tables added**: `memories`, `memory_categories`
- **Cloud sync behavior**: Memory records stay device-local in Room. When `LifeAiRepository` merges remote Firestore preferences, local `memoryEnabled`, `lastMemoryBackupAtMs`, and `lastMemoryBackupCount` fields are preserved.

## 2. Table: `memories`
| Column | SQL Type | Nullable | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `TEXT` | NO | Primary Key |
| `title` | `TEXT` | NO | Memory title (encrypted when Keystore active) |
| `content` | `TEXT` | NO | Memory body (encrypted `enc:v1:<iv>:<ct>` when Keystore active) |
| `category` | `TEXT` | NO | Built-in or custom category ID (**indexed**: `index_memories_category`) |
| `importance` | `INTEGER` | NO | `1=LOW`, `2=NORMAL`, `3=HIGH`, `4=CRITICAL` |
| `source` | `TEXT` | NO | `USER_MANUAL`, `CHAT_COMMAND`, `VOICE_COMMAND`, `SUGGESTION_APPROVED`, `IMPORT` |
| `languageCode` | `TEXT` | NO | `bn`, `en`, or `ar` |
| `contentHash` | `TEXT` | NO | Normalized SHA-256 hex of `title|content` (**indexed**: `index_memories_contentHash`) for duplicate detection without plaintext scans |
| `isEncrypted` | `INTEGER` | NO | `1` when AES-256-GCM ciphertext is stored, `0` otherwise |
| `createdAtMs` | `INTEGER` | NO | Original creation timestamp (preserved on edit) |
| `updatedAtMs` | `INTEGER` | NO | Last modification timestamp |
| `lastAccessedAtMs` | `INTEGER` | NO | Last retrieval timestamp (`0` if never retrieved) |
| `accessCount` | `INTEGER` | NO | Incremented via `markAccessed` when injected into context |

## 3. Table: `memory_categories`
| Column | SQL Type | Nullable | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `TEXT` | NO | Primary Key |
| `name` | `TEXT` | NO | User-defined display name |
| `isCustom` | `INTEGER` | NO | `1` for user-created categories |
| `createdAtMs` | `INTEGER` | NO | Creation timestamp |

## 4. Columns Added to `preferences`
`MIGRATION_2_3` checks `PRAGMA table_info(preferences)` before altering the table, making the migration safe and idempotent:
- `memoryEnabled INTEGER NOT NULL DEFAULT 1`
- `lastMemoryBackupAtMs INTEGER NOT NULL DEFAULT 0`
- `lastMemoryBackupCount INTEGER NOT NULL DEFAULT 0`

## 5. DAO Operations (`MemoryDao.kt`)
- Reactive queries: `observeMemories()`, `observeCategories()`
- One-shot reads: `getAllMemoriesOnce()`, `getMemoryById(id)`, `findByContentHash(hash)`, `getAllCategoriesOnce()`
- Writes: `upsertMemory(entity)`, `deleteMemoryById(id)`, `deleteMemoriesByIds(ids)`, `markAccessed(ids, accessedAtMs)`, `upsertCategory(category)`, `deleteCategoryById(id)`

## 6. Verification
- Verified in `PersonalMemoryTest`:
  - Raw SQLite inspection confirms `isEncrypted = true` and `content` starts with `enc:v1:` when AES-256-GCM cipher is active.
  - Persistence verified across full Room DB close and reopen (`memory_persist_*.db`).
  - `MIGRATION_2_3` verified from a synthetic v2 SQLite schema containing `notes` and `preferences`, confirming existing rows survive and new memory tables/columns are operational.
- `ExampleRobolectricTest` updated to supply both `MIGRATION_1_2` and `MIGRATION_2_3` when opening the migrated database at v3.
