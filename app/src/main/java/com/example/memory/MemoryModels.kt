package com.example.memory

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.AppLanguage

enum class MemoryImportance(val level: Int) {
    LOW(1),
    NORMAL(2),
    HIGH(3),
    CRITICAL(4);

    companion object {
        fun fromLevel(level: Int): MemoryImportance =
            entries.firstOrNull { it.level == level } ?: NORMAL
    }
}

enum class MemorySource(val key: String) {
    USER_MANUAL("USER_MANUAL"),
    CHAT_COMMAND("CHAT_COMMAND"),
    VOICE_COMMAND("VOICE_COMMAND"),
    SUGGESTION_APPROVED("SUGGESTION_APPROVED"),
    IMPORT("IMPORT");

    companion object {
        fun safeParse(raw: String?): MemorySource =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: USER_MANUAL
    }
}

enum class BuiltInMemoryCategory(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val labelAr: String
) {
    PERSONAL_PROFILE("personal_profile", "Personal Profile", "ব্যক্তিগত প্রোফাইল", "الملف الشخصي"),
    PREFERENCES("preferences", "Preferences", "পছন্দসমূহ", "التفضيلات"),
    INTERESTS("interests", "Interests", "আগ্রহ", "الاهتمامات"),
    IMPORTANT_PROJECTS("important_projects", "Important Projects", "গুরুত্বপূর্ণ প্রজেক্ট", "المشاريع المهمة"),
    WORK_CONTEXT("work_context", "Work Context", "কাজের তথ্য", "سياق العمل"),
    DAILY_ROUTINES("daily_routines", "Daily Routines", "দৈনিক রুটিন", "الروتين اليومي"),
    IMPORTANT_DATES("important_dates", "Important Dates", "গুরুত্বপূর্ণ তারিখ", "التواريخ المهمة"),
    COMMUNICATION_PREFS("communication_prefs", "Communication Preferences", "যোগাযোগের পছন্দ", "تفضيلات التواصل"),
    LONG_TERM_GOALS("long_term_goals", "Long-term Goals", "দীর্ঘমেয়াদি লক্ষ্য", "الأهداف طويلة المدى"),
    CONVERSATION_SUMMARIES("conversation_summaries", "Conversation Summaries", "আলাপের সারসংক্ষেপ", "ملخصات المحادثات"),
    ONGOING_TASKS("ongoing_tasks", "Ongoing Tasks", "চলমান কাজ", "المهام الجارية");

    fun labelFor(languageCode: String): String = when (AppLanguage.safeParse(languageCode)) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.ARABIC -> labelAr
        AppLanguage.ENGLISH -> labelEn
    }

    companion object {
        fun byId(id: String): BuiltInMemoryCategory? =
            entries.firstOrNull { it.id == id }
    }
}

@Entity(
    tableName = "memories",
    indices = [
        Index(value = ["category"]),
        Index(value = ["contentHash"])
    ]
)
data class MemoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val category: String,
    val importance: Int = MemoryImportance.NORMAL.level,
    val source: String = MemorySource.USER_MANUAL.key,
    val languageCode: String = AppLanguage.BENGALI.code,
    val contentHash: String = "",
    val isEncrypted: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val lastAccessedAtMs: Long = 0L,
    val accessCount: Int = 0
)

@Entity(tableName = "memory_categories")
data class MemoryCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isCustom: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class MemoryCategory(
    val id: String,
    val name: String,
    val isCustom: Boolean
)

data class MemoryRecord(
    val id: String,
    val title: String,
    val content: String,
    val categoryId: String,
    val importance: MemoryImportance,
    val source: MemorySource,
    val languageCode: String,
    val contentHash: String,
    val isEncrypted: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val lastAccessedAtMs: Long,
    val accessCount: Int
)

data class PendingMemorySuggestion(
    val title: String,
    val content: String,
    val categoryId: String,
    val importance: MemoryImportance,
    val source: MemorySource,
    val languageCode: String,
    val requiresSensitiveConsent: Boolean = false,
    val sensitiveTags: List<String> = emptyList(),
    val duplicateOfId: String? = null,
    val duplicateTitle: String? = null,
    val promptMessage: String = ""
)

data class PendingMemoryDeletion(
    val memory: MemoryRecord,
    val promptMessage: String
)

data class PendingMemoryUpdate(
    val existing: MemoryRecord,
    val proposedContent: String,
    val promptMessage: String
)

data class MemoryPrivacyCheckResult(
    val allowed: Boolean,
    val isSensitive: Boolean = false,
    val blockedReason: String? = null,
    val sensitiveTags: List<String> = emptyList()
)

data class MemoryImportPreview(
    val totalInFile: Int,
    val newRecords: List<MemoryRecord>,
    val duplicateRecords: List<Pair<MemoryRecord, String>>, // incoming -> existingId
    val blockedSensitiveCount: Int,
    val invalidCount: Int,
    val customCategories: List<MemoryCategory>
)

data class MemoryBackupStatus(
    val lastBackupAtMs: Long = 0L,
    val lastBackupCount: Int = 0,
    val totalMemories: Int = 0,
    val encryptedCount: Int = 0,
    val encryptionScheme: String = "Checking...",
    val keystoreActive: Boolean = false
)

data class MemoryContextBundle(
    val matchedRecords: List<MemoryRecord> = emptyList(),
    val promptContextSection: String = "",
    val cloudDisclosureNeeded: Boolean = false
) {
    val isEmpty: Boolean get() = matchedRecords.isEmpty()
}

sealed interface MemoryCommand {
    data class SaveRequest(
        val content: String,
        val suggestedCategoryId: String
    ) : MemoryCommand

    data class RecallQuery(val query: String) : MemoryCommand
    data class UpdateRequest(val targetQuery: String, val newContent: String?) : MemoryCommand
    data class ForgetRequest(val targetQuery: String) : MemoryCommand
    data class ShowSaved(val categoryId: String? = null) : MemoryCommand
    data class ToggleMemory(val enabled: Boolean) : MemoryCommand
    data object None : MemoryCommand
}
