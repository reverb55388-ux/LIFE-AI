package com.example.memory

import java.util.Locale

/**
 * Parses natural-language Personal Memory commands in Bengali, English, and Arabic.
 * Never saves automatically — emits structured MemoryCommand intents that go through
 * explicit user approval in the ViewModel/UI.
 */
object MemoryCommandParser {

    fun parse(rawInput: String): MemoryCommand {
        val clean = rawInput.trim()
            .replace(
                Regex("""^(?:aria|hey aria|ok aria|আরিয়া|আরিয়া|হে আরিয়া|آريا|أريا)[,\s।:!-]+""", RegexOption.IGNORE_CASE),
                ""
            )
            .trim()
        if (clean.isEmpty()) return MemoryCommand.None
        val lower = clean.lowercase(Locale.ROOT)

        // 1. Master ON / OFF toggles
        if (isDisableCommand(lower)) return MemoryCommand.ToggleMemory(enabled = false)
        if (isEnableCommand(lower)) return MemoryCommand.ToggleMemory(enabled = true)

        // 2. Show saved memories / preferences
        if (isShowSavedCommand(lower)) {
            val catId = if (
                lower.contains("preference") || lower.contains("পছন্দ") || lower.contains("تفضيل")
            ) {
                BuiltInMemoryCategory.PREFERENCES.id
            } else null
            return MemoryCommand.ShowSaved(catId)
        }

        // 3. Forget / Delete request
        extractForgetTarget(clean)?.let { return MemoryCommand.ForgetRequest(it) }

        // 4. Update / Edit request
        extractUpdateRequest(clean)?.let { return it }

        // 5. Recall / "What did I say earlier?"
        extractRecallQuery(clean)?.let { return MemoryCommand.RecallQuery(it) }

        // 6. Explicit Save / Remember request
        extractSaveContent(clean)?.let { content ->
            return MemoryCommand.SaveRequest(
                content = content,
                suggestedCategoryId = inferCategoryId(content)
            )
        }

        return MemoryCommand.None
    }

    private fun isDisableCommand(lower: String): Boolean {
        val phrases = listOf(
            "turn off personal memory", "turn off memory", "disable personal memory", "disable memory",
            "stop remembering", "pause memory",
            "মেমোরি বন্ধ করো", "মেমোরি বন্ধ", "পার্সোনাল মেমোরি বন্ধ", "স্মৃতি বন্ধ করো",
            "أوقف الذاكرة", "إيقاف الذاكرة", "تعطيل الذاكرة"
        )
        return phrases.any { lower.contains(it) }
    }

    private fun isEnableCommand(lower: String): Boolean {
        val phrases = listOf(
            "turn on personal memory", "turn on memory", "enable personal memory", "enable memory",
            "resume memory",
            "মেমোরি চালু করো", "মেমোরি চালু", "পার্সোনাল মেমোরি চালু", "স্মৃতি চালু করো",
            "فعّل الذاكرة", "شغّل الذاكرة", "تفعيل الذاكرة"
        )
        return phrases.any { lower.contains(it) }
    }

    private fun isShowSavedCommand(lower: String): Boolean {
        val phrases = listOf(
            "show my saved preferences", "show my preferences", "show my saved memories",
            "show my memories", "list my memories", "what have you saved", "open memory",
            "আমার সংরক্ষিত তথ্য দেখাও", "সংরক্ষিত তথ্য দেখাও", "আমার পছন্দগুলো দেখাও",
            "আমার মেমোরি দেখাও", "কী কী মনে রেখেছ",
            "اعرض تفضيلاتي", "أرني تفضيلاتي", "اعرض ذكرياتي", "المعلومات المحفوظة"
        )
        return phrases.any { lower.contains(it) }
    }

    private fun extractSaveContent(clean: String): String? {
        val patterns = listOf(
            // English
            Regex("""(?i)^(?:please\s+)?(?:remember\s+that|remember|save\s+to\s+memory(?:\s*:|\s+that)?|keep\s+in\s+mind(?:\s+that)?)\s+(.+?)[.!?\s]*$"""),
            // Bengali: "আরিয়া, মনে রাখো ...", "আমার পছন্দগুলো মনে রাখো", "... মনে রাখো"
            Regex("""^(?:দয়া\s+করে\s+)?(?:মনে\s+রাখো|মনে\s+রাখবেন|মেমোরিতে\s+সেভ\s+করো|সংরক্ষণ\s+করো)(?:\s+যে)?[:\s,]+(.+?)[।!?\s]*$"""),
            Regex("""^(.+?)\s+(?:মনে\s+রাখো|মনে\s+রাখবেন|সংরক্ষণ\s+করো)[।!?\s]*$"""),
            // Arabic: "تذكر أن ...", "تذكر تفضيلاتي", "احفظ في الذاكرة ..."
            Regex("""^(?:من\s+فضلك\s+)?(?:تذكر|تذكّر|احفظ\s+في\s+الذاكرة)(?:\s+أنني|\s+أني|\s+أن)?[:\s,]+(.+?)[.!؟\s]*$""")
        )
        for (rx in patterns) {
            val match = rx.find(clean)
            if (match != null) {
                val extracted = match.groupValues[1].trim()
                if (extracted.isNotEmpty() && !extracted.endsWith("?") && !extracted.endsWith("؟")) {
                    return extracted
                }
            }
        }
        return null
    }

    private fun extractRecallQuery(clean: String): String? {
        val exactQuestions = listOf(
            "আমি আগে কী বলেছিলাম", "আমি আগে কি বলেছিলাম", "তুমি আমার সম্পর্কে কী জানো",
            "what did i say earlier", "what do you remember about me", "what do you remember",
            "ماذا قلت سابقا", "ماذا قلت سابقاً", "ماذا تتذكر عني"
        )
        val stripped = clean.lowercase(Locale.ROOT).trim('?', '؟', '।', '.', '!', ' ')
        if (exactQuestions.any { stripped == it || stripped.startsWith(it) }) {
            val remainder = exactQuestions.firstOrNull { stripped.startsWith(it) }
                ?.let { stripped.removePrefix(it).trim() }
                .orEmpty()
                .replace(Regex("""^(about|সম্পর্কে|عن)\s+"""), "")
                .trim()
            return remainder
        }

        val patterns = listOf(
            Regex("""(?i)^(?:what\s+do\s+you\s+remember\s+about|do\s+you\s+remember|recall|search\s+memory\s+for|what\s+is\s+my)\s+(.+?)[.!?\s]*$"""),
            Regex("""^আমার\s+(.+?)\s+(?:সম্পর্কে\s+কী\s+মনে\s+আছে|কী\s+ছিল|মনে\s+আছে)[।!?\s]*$"""),
            Regex("""^(?:ماذا\s+تتذكر\s+عن|هل\s+تتذكر|ابحث\s+في\s+الذاكرة\s+عن)\s+(.+?)[.!؟\s]*$""")
        )
        for (rx in patterns) {
            val match = rx.find(clean)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return null
    }

    private fun extractForgetTarget(clean: String): String? {
        val exactForget = listOf(
            "এই তথ্যটি ভুলে যাও", "এটা ভুলে যাও", "forget this", "forget that",
            "انس هذا", "انسَ هذا", "انسَ هذه المعلومة", "انس هذه المعلومة"
        )
        val lower = clean.lowercase(Locale.ROOT).trim('?', '؟', '।', '.', '!', ' ')
        if (exactForget.any { lower == it }) {
            return ""
        }
        val patterns = listOf(
            Regex("""(?i)^(?:please\s+)?(?:forget(?:\s+that|\s+about)?|delete\s+memory(?:\s+about|\s*:)?|remove\s+memory(?:\s+about|\s*:)?)\s+(.+?)[.!?\s]*$"""),
            Regex("""^(.+?)\s+(?:ভুলে\s+যাও|মুছে\s+ফেলো|মেমোরি\s+থেকে\s+মুছো)[।!?\s]*$"""),
            Regex("""^(?:ভুলে\s+যাও|মুছে\s+ফেলো)\s+(.+?)[।!?\s]*$"""),
            Regex("""^(?:انسَ|انس|احذف\s+من\s+الذاكرة|احذف\s+ذكرى)\s+(.+?)[.!؟\s]*$""")
        )
        for (rx in patterns) {
            val match = rx.find(clean)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return null
    }

    private fun extractUpdateRequest(clean: String): MemoryCommand.UpdateRequest? {
        val lower = clean.lowercase(Locale.ROOT).trim('?', '؟', '।', '.', '!', ' ')
        if (lower in setOf("এই তথ্যটি পরিবর্তন করো", "তথ্য পরিবর্তন করো", "edit this memory", "update this memory", "عدّل هذه المعلومة", "عدل هذه المعلومة")) {
            return MemoryCommand.UpdateRequest(targetQuery = "", newContent = null)
        }
        val changeToRegex = Regex("""(?i)^(?:update|change|edit)\s+(?:my\s+)?(?:memory\s+(?:about|for)\s+)?(.+?)\s+to\s+(.+?)[.!?\s]*$""")
        changeToRegex.find(clean)?.let {
            return MemoryCommand.UpdateRequest(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        val bnUpdateRegex = Regex("""^(.+?)\s+(?:পরিবর্তন\s+করো|আপডেট\s+করো)[।!?\s]*$""")
        bnUpdateRegex.find(clean)?.let {
            return MemoryCommand.UpdateRequest(it.groupValues[1].trim(), null)
        }
        val arUpdateRegex = Regex("""^(?:عدّل|عدل|غيّر|غير)\s+(?:معلومة|ذكرى|تفضيل)?\s*(.+?)[.!؟\s]*$""")
        arUpdateRegex.find(clean)?.let {
            return MemoryCommand.UpdateRequest(it.groupValues[1].trim(), null)
        }
        return null
    }

    fun inferCategoryId(content: String): String {
        val lower = content.lowercase(Locale.ROOT)
        return when {
            listOf("prefer", "favorite", "favourite", "like", "language", "bengali", "bangla", "english", "arabic", "theme", "dark mode",
                "পছন্দ", "প্রিয়", "বাংলা", "ইংরেজি", "আরবি", "أفضل", "تفضيل", "تفضيلاتي", "اللغة").any { it in lower } ->
                BuiltInMemoryCategory.PREFERENCES.id
            listOf("project", "app", "life ai", "aria", "repo", "প্রজেক্ট", "অ্যাপ", "مشروع").any { it in lower } ->
                BuiltInMemoryCategory.IMPORTANT_PROJECTS.id
            listOf("work", "office", "job", "company", "boss", "client", "কাজ", "অফিস", "চাকরি", "عمل", "مكتب", "شركة").any { it in lower } ->
                BuiltInMemoryCategory.WORK_CONTEXT.id
            listOf("routine", "morning", "evening", "fajr", "sleep", "wake", "রুটিন", "সকাল", "ঘুম", "নামাজ", "روتين", "صباح").any { it in lower } ->
                BuiltInMemoryCategory.DAILY_ROUTINES.id
            listOf("birthday", "anniversary", "deadline", "date", "exam", "জন্মদিন", "তারিখ", "পরীক্ষা", "عيد ميلاد", "تاريخ", "موعد").any { it in lower } ->
                BuiltInMemoryCategory.IMPORTANT_DATES.id
            listOf("whatsapp", "email", "call me", "contact", "message", "হোয়াটসঅ্যাপ", "কল", "মেসেজ", "واتساب", "تواصل").any { it in lower } ->
                BuiltInMemoryCategory.COMMUNICATION_PREFS.id
            listOf("goal", "dream", "aim", "learn", "plan to", "লক্ষ্য", "স্বপ্ন", "শিখতে", "هدف", "أهداف").any { it in lower } ->
                BuiltInMemoryCategory.LONG_TERM_GOALS.id
            listOf("hobby", "interest", "music", "book", "football", "cricket", "আগ্রহ", "শখ", "বই", "اهتمام", "هواية").any { it in lower } ->
                BuiltInMemoryCategory.INTERESTS.id
            listOf("my name", "i am ", "i'm ", "live in", "student", "engineer", "আমার নাম", "আমি থাকি", "اسمي", "أنا ").any { it in lower } ->
                BuiltInMemoryCategory.PERSONAL_PROFILE.id
            listOf("summary", "সারসংক্ষেপ", "ملخص").any { it in lower } ->
                BuiltInMemoryCategory.CONVERSATION_SUMMARIES.id
            listOf("task", "todo", "pending", "চলমান কাজ", "مهمة").any { it in lower } ->
                BuiltInMemoryCategory.ONGOING_TASKS.id
            else -> BuiltInMemoryCategory.PERSONAL_PROFILE.id
        }
    }
}
