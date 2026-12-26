# LIFE AI — ARIA: Multilingual Memory Retrieval (Phase 09)

## 1. Retrieval Pipeline (`MemoryRetriever.kt`)
`MemoryRetriever` runs fully on-device without requiring cloud embeddings or uploading the full memory database to any server.

1. **Master Gate**: If `memoryEnabled == false`, `memories.isEmpty()`, or `userPrompt.isBlank()`, `retrieveContext(...)` returns an empty `MemoryContextBundle()` immediately.
2. **Unicode Tokenization**: Lowercases text using `Locale.ROOT`, strips punctuation (`[^\p{L}\p{N}\s]`), removes tokens shorter than 2 characters, and filters common stop-words in English, Bengali, and Arabic.
3. **Cross-Lingual Concept Expansion**: Expands tokens across 10 built-in concept bridge groups covering `bn`, `en`, and `ar` equivalents:
   - Bengali / Bangla / বাংলা / بنغالية
   - English / ইংরেজি / إنجليزية
   - Arabic / আরবি / عربية
   - Language / Preference / ভাষা / পছন্দ / لغة / تفضيل
   - Work / Office / Job / Project / কাজ / অফিস / প্রজেক্ট / عمل / مشروع
   - Routine / Morning / Sleep / Wake / Fajr / Prayer / রুটিন / সকাল / নামাজ / روتين / صلاة
   - Goal / Dream / Target / Learn / Study / লক্ষ্য / পড়া / هدف / تعلم
   - Birthday / Anniversary / Date / Deadline / Exam / জন্মদিন / তারিখ / পরীক্ষা / عيد / موعد
   - Call / WhatsApp / Email / Contact / Message / কল / ইমেইল / মেসেজ / اتصال / بريد
   - Theme / Dark / Light / ডার্ক / লাইট / ثيم / داكن

## 2. Relevance Scoring
- **Exact phrase match** (query length >= 3 in title or content): `+6`
- **Direct token overlap**: `+3` per matched token
- **Cross-lingual concept overlap**: `+2` per matched concept (capped at 3 concepts, `+6` max)
- **Importance boost** (applied *only* after the record already reaches `MIN_RELEVANCE_SCORE = 2`): `CRITICAL +2`, `HIGH +1`

### Limits & Anti-Fabrication Guardrails
- `MIN_RELEVANCE_SCORE = 2` (unrelated queries receive zero memories)
- `MAX_CONTEXT_MEMORIES = 5` (bounds prompt size and minimizes data exposure)
- Outbound snippet formatting sanitizes titles and contents via `MemoryPrivacyGuard.sanitizeForCloudPrompt(...)` and labels every entry as:
  `- [Saved Fact | <Category>] <Title>: <Content>`
- Appends an explicit grounding instruction:
  `If the user asks about a personal detail NOT listed above, honestly say you do not have that saved.`
- Sets `cloudDisclosureNeeded = true` whenever any memory snippet is prepared for a cloud AI request.

## 3. Dashboard Search
`MemoryRetriever.search(memories, query, categoryFilterId)`:
- Optionally scopes by category ID.
- When `query` is blank, sorts by `importance` descending then `updatedAtMs` descending.
- When `query` is non-blank, matches substring hits (`+5` boost) plus scored relevance hits (`>= MIN_RELEVANCE_SCORE`), ordered by score then `updatedAtMs`.

## 4. Access Tracking
When `MemoryRepository.retrieveContextForPrompt(...)` returns matched memories, it updates `lastAccessedAtMs` and increments `accessCount` via `MemoryDao.markAccessed(...)`.

## 5. Verification
`PersonalMemoryTest` verifies:
- `memoryEnabled = false` returns empty `MemoryContextBundle`.
- An English query (`"Which language do I prefer?"`) retrieves a Bengali-language preference memory while excluding an unrelated birthday memory.
- Unrelated query (`"Explain quantum computing briefly"`) returns empty context.
- `accessCount` increments from `0` to `1` on retrieval.
- Dashboard search filters accurately by category, keyword, and non-matching term.
