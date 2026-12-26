package com.example.memory

import java.util.Locale

/**
 * Retrieves only genuinely relevant Personal Memories for a given query/prompt
 * across Bengali, English, and Arabic.
 *
 * Strict guarantees:
 * - Returns EMPTY immediately when [memoryEnabled] is false.
 * - Never injects unrelated memories or fabricates facts.
 * - Strips accidental sensitive tokens before returning cloud prompt context.
 */
object MemoryRetriever {

    private const val MAX_CONTEXT_MEMORIES = 5
    private const val MIN_RELEVANCE_SCORE = 2

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "what", "are", "you", "your",
        "about", "from", "have", "has", "can", "will", "how", "why", "who", "when",
        "where", "did", "was", "were", "but", "not", "please", "aria", "tell", "say",
        "আমি", "আমার", "তুমি", "তোমার", "কি", "কী", "এবং", "একটি", "এই", "করে", "হয়", "আরিয়া",
        "أنا", "أنت", "في", "من", "على", "عن", "هل", "ماذا", "هذا", "هذه", "إلى", "آريا"
    )

    // Lightweight multilingual concept bridges for bn/en/ar matching without cloud embeddings.
    private val CONCEPT_GROUPS: List<Set<String>> = listOf(
        setOf("bengali", "bangla", "বাংলা", "بنغالية", "البنغالية"),
        setOf("english", "ইংরেজি", "إنجليزية", "الإنجليزية"),
        setOf("arabic", "আরবি", "عربية", "العربية"),
        setOf("language", "ভাষা", "لغة", "اللغة", "prefer", "preference", "পছন্দ", "تفضيل", "أفضل"),
        setOf("work", "office", "job", "project", "কাজ", "অফিস", "প্রজেক্ট", "عمل", "مشروع", "مكتب"),
        setOf("routine", "morning", "evening", "sleep", "wake", "fajr", "prayer", "রুটিন", "সকাল", "ঘুম", "নামাজ", "روتين", "صباح", "صلاة"),
        setOf("goal", "dream", "target", "learn", "study", "লক্ষ্য", "স্বপ্ন", "পড়া", "هدف", "أهداف", "تعلم"),
        setOf("birthday", "anniversary", "date", "deadline", "exam", "জন্মদিন", "তারিখ", "পরীক্ষা", "عيد", "تاريخ", "موعد"),
        setOf("call", "whatsapp", "email", "contact", "message", "কল", "হোয়াটসঅ্যাপ", "ইমেইল", "মেসেজ", "اتصال", "واتساب", "بريد"),
        setOf("theme", "dark", "light", "ডার্ক", "লাইট", "ثيم", "داكن")
    )

    fun tokenize(text: String): Set<String> {
        val cleaned = text.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
        return cleaned.split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
    }

    private fun expandTokens(tokens: Set<String>): Set<String> {
        val expanded = tokens.toMutableSet()
        for (token in tokens) {
            for (group in CONCEPT_GROUPS) {
                if (token in group || group.any { it.contains(token) && token.length >= 3 }) {
                    expanded.addAll(group)
                }
            }
        }
        return expanded
    }

    fun score(record: MemoryRecord, query: String): Int {
        val qLower = query.trim().lowercase(Locale.ROOT)
        if (qLower.isEmpty()) return 0

        val qTokens = tokenize(qLower)
        if (qTokens.isEmpty()) return 0
        val expandedQuery = expandTokens(qTokens)

        val titleLower = record.title.lowercase(Locale.ROOT)
        val contentLower = record.content.lowercase(Locale.ROOT)
        val haystack = "$titleLower $contentLower ${record.categoryId.replace('_', ' ')}"
        val docTokens = tokenize(haystack)
        val expandedDoc = expandTokens(docTokens)

        var score = 0

        // Exact phrase boost
        if (qLower.length >= 3 && (titleLower.contains(qLower) || contentLower.contains(qLower))) {
            score += 6
        }

        // Direct token matches
        val directOverlap = qTokens.intersect(docTokens)
        score += directOverlap.size * 3

        // Cross-lingual concept matches
        val conceptOverlap = expandedQuery.intersect(expandedDoc) - directOverlap
        if (conceptOverlap.isNotEmpty()) {
            score += minOf(conceptOverlap.size, 3) * 2
        }

        // Boost critical/high importance slightly ONLY when there is already a textual/concept match
        if (score >= MIN_RELEVANCE_SCORE) {
            score += when (record.importance) {
                MemoryImportance.CRITICAL -> 2
                MemoryImportance.HIGH -> 1
                else -> 0
            }
        }

        return score
    }

    fun search(
        memories: List<MemoryRecord>,
        query: String,
        categoryFilterId: String? = null
    ): List<MemoryRecord> {
        val scoped = if (categoryFilterId.isNullOrBlank()) {
            memories
        } else {
            memories.filter { it.categoryId == categoryFilterId }
        }
        val clean = query.trim()
        if (clean.isEmpty()) {
            return scoped.sortedWith(
                compareByDescending<MemoryRecord> { it.importance.level }
                    .thenByDescending { it.updatedAtMs }
            )
        }
        val lower = clean.lowercase(Locale.ROOT)
        return scoped
            .mapNotNull { rec ->
                val directMatch = rec.title.lowercase(Locale.ROOT).contains(lower) ||
                    rec.content.lowercase(Locale.ROOT).contains(lower) ||
                    rec.categoryId.lowercase(Locale.ROOT).contains(lower)
                val sc = score(rec, clean) + if (directMatch) 5 else 0
                if (directMatch || sc >= MIN_RELEVANCE_SCORE) rec to sc else null
            }
            .sortedWith(
                compareByDescending<Pair<MemoryRecord, Int>> { it.second }
                    .thenByDescending { it.first.updatedAtMs }
            )
            .map { it.first }
    }

    fun retrieveContext(
        memories: List<MemoryRecord>,
        userPrompt: String,
        memoryEnabled: Boolean,
        categoriesById: Map<String, String> = emptyMap(),
        maxItems: Int = MAX_CONTEXT_MEMORIES
    ): MemoryContextBundle {
        if (!memoryEnabled || memories.isEmpty() || userPrompt.isBlank()) {
            return MemoryContextBundle()
        }

        val ranked = memories
            .map { it to score(it, userPrompt) }
            .filter { it.second >= MIN_RELEVANCE_SCORE }
            .sortedWith(
                compareByDescending<Pair<MemoryRecord, Int>> { it.second }
                    .thenByDescending { it.first.importance.level }
                    .thenByDescending { it.first.updatedAtMs }
            )
            .take(maxItems)
            .map { it.first }

        if (ranked.isEmpty()) {
            return MemoryContextBundle()
        }

        val formatted = buildString {
            appendLine("Saved user-approved personal facts (use naturally only when helpful; do NOT invent missing facts or repeat them unnecessarily):")
            ranked.forEach { rec ->
                val catLabel = categoriesById[rec.categoryId]
                    ?: BuiltInMemoryCategory.byId(rec.categoryId)?.labelEn
                    ?: rec.categoryId
                val safeTitle = MemoryPrivacyGuard.sanitizeForCloudPrompt(rec.title)
                val safeContent = MemoryPrivacyGuard.sanitizeForCloudPrompt(rec.content)
                appendLine("- [Saved Fact | $catLabel] $safeTitle: $safeContent")
            }
            appendLine("If the user asks about a personal detail NOT listed above, honestly say you do not have that saved.")
        }.trim()

        return MemoryContextBundle(
            matchedRecords = ranked,
            promptContextSection = formatted,
            cloudDisclosureNeeded = true
        )
    }
}
