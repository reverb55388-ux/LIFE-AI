package com.example.memory

import com.example.data.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface MemorySaveError {
    data class Validation(val message: String) : MemorySaveError
    data class PrivacyBlocked(val message: String) : MemorySaveError
    data class Duplicate(val existingId: String, val existingTitle: String) : MemorySaveError
}

class MemoryValidationException(val error: MemorySaveError) : Exception(
    when (error) {
        is MemorySaveError.Validation -> error.message
        is MemorySaveError.PrivacyBlocked -> error.message
        is MemorySaveError.Duplicate -> "Duplicate memory already exists: ${error.existingTitle}"
    }
)

class MemoryRepository(
    private val dao: MemoryDao,
    private val cipher: MemoryCipher = AndroidKeystoreMemoryCipher()
) {
    val encryptionScheme: String get() = cipher.schemeName
    val isHardwareProtected: Boolean get() = cipher.isHardwareProtected

    fun observeMemories(): Flow<List<MemoryRecord>> =
        dao.observeMemories().map { list -> list.map(::decryptEntity) }

    fun observeCategories(languageCode: String): Flow<List<MemoryCategory>> =
        dao.observeCategories().map { custom ->
            val builtIns = BuiltInMemoryCategory.entries.map {
                MemoryCategory(id = it.id, name = it.labelFor(languageCode), isCustom = false)
            }
            builtIns + custom.map { MemoryCategory(id = it.id, name = it.name, isCustom = true) }
        }

    suspend fun getAllMemories(): List<MemoryRecord> = withContext(Dispatchers.IO) {
        dao.getAllMemoriesOnce().map(::decryptEntity)
    }

    suspend fun prepareSuggestion(
        rawContent: String,
        titleOverride: String? = null,
        categoryId: String = MemoryCommandParser.inferCategoryId(rawContent),
        importance: MemoryImportance = MemoryImportance.NORMAL,
        source: MemorySource = MemorySource.CHAT_COMMAND,
        languageCode: String = AppLanguage.BENGALI.code
    ): Result<PendingMemorySuggestion> = withContext(Dispatchers.IO) {
        val content = rawContent.trim().take(2_000)
        val title = (titleOverride?.trim().takeIf { !it.isNullOrBlank() } ?: buildConciseTitle(content)).take(120)
        if (content.isEmpty()) {
            return@withContext Result.failure(MemoryValidationException(MemorySaveError.Validation("Memory content cannot be empty.")))
        }

        val privacy = MemoryPrivacyGuard.inspect(title, content)
        if (!privacy.allowed) {
            return@withContext Result.failure(
                MemoryValidationException(
                    MemorySaveError.PrivacyBlocked(privacy.blockedReason ?: "Blocked for privacy protection.")
                )
            )
        }

        val hash = MemoryHasher.sha256Hex(title, content)
        val duplicate = dao.findByContentHash(hash)?.let(::decryptEntity)
        val catLabel = BuiltInMemoryCategory.byId(categoryId)?.labelFor(languageCode) ?: categoryId
        val prompt = when (AppLanguage.safeParse(languageCode)) {
            AppLanguage.BENGALI -> "এই তথ্যটি [$catLabel] ক্যাটাগরিতে সংরক্ষণ করব?\n\"$content\""
            AppLanguage.ARABIC -> "هل تريد حفظ هذه المعلومة في فئة [$catLabel]؟\n\"$content\""
            AppLanguage.ENGLISH -> "Save this to [$catLabel] memory?\n\"$content\""
        }

        Result.success(
            PendingMemorySuggestion(
                title = title,
                content = content,
                categoryId = categoryId,
                importance = importance,
                source = source,
                languageCode = languageCode,
                requiresSensitiveConsent = privacy.isSensitive,
                sensitiveTags = privacy.sensitiveTags,
                duplicateOfId = duplicate?.id,
                duplicateTitle = duplicate?.title,
                promptMessage = prompt
            )
        )
    }

    suspend fun saveMemory(
        title: String,
        content: String,
        categoryId: String,
        importance: MemoryImportance = MemoryImportance.NORMAL,
        source: MemorySource = MemorySource.USER_MANUAL,
        languageCode: String = AppLanguage.BENGALI.code,
        allowDuplicateOverwriteId: String? = null,
        sensitiveConsentGranted: Boolean = false
    ): Result<MemoryRecord> = withContext(Dispatchers.IO) {
        val cleanContent = content.trim().take(2_000)
        val cleanTitle = title.trim().ifBlank { buildConciseTitle(cleanContent) }.take(120)
        if (cleanContent.isEmpty()) {
            return@withContext Result.failure(MemoryValidationException(MemorySaveError.Validation("Memory content cannot be empty.")))
        }

        val privacy = MemoryPrivacyGuard.inspect(cleanTitle, cleanContent)
        if (!privacy.allowed) {
            return@withContext Result.failure(
                MemoryValidationException(
                    MemorySaveError.PrivacyBlocked(privacy.blockedReason ?: "Blocked for privacy protection.")
                )
            )
        }
        if (privacy.isSensitive && !sensitiveConsentGranted) {
            return@withContext Result.failure(
                MemoryValidationException(
                    MemorySaveError.PrivacyBlocked(
                        "Sensitive personal details detected (${privacy.sensitiveTags.joinToString(", ")}). Explicit authorization is required."
                    )
                )
            )
        }

        val hash = MemoryHasher.sha256Hex(cleanTitle, cleanContent)
        val existingDup = dao.findByContentHash(hash)
        if (existingDup != null && existingDup.id != allowDuplicateOverwriteId) {
            val dec = decryptEntity(existingDup)
            return@withContext Result.failure(
                MemoryValidationException(MemorySaveError.Duplicate(dec.id, dec.title))
            )
        }

        val now = System.currentTimeMillis()
        val id = allowDuplicateOverwriteId ?: "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val previous = allowDuplicateOverwriteId?.let { dao.getMemoryById(it) }

        val encTitle = cipher.encrypt(cleanTitle)
        val encContent = cipher.encrypt(cleanContent)
        val entity = MemoryEntity(
            id = id,
            title = encTitle.text,
            content = encContent.text,
            category = categoryId.ifBlank { BuiltInMemoryCategory.PERSONAL_PROFILE.id },
            importance = importance.level,
            source = source.key,
            languageCode = AppLanguage.safeParse(languageCode).code,
            contentHash = hash,
            isEncrypted = encTitle.isEncrypted && encContent.isEncrypted,
            createdAtMs = previous?.createdAtMs ?: now,
            updatedAtMs = now,
            lastAccessedAtMs = previous?.lastAccessedAtMs ?: 0L,
            accessCount = previous?.accessCount ?: 0
        )

        dao.upsertMemory(entity)
        Result.success(decryptEntity(entity))
    }

    suspend fun updateMemory(
        id: String,
        title: String,
        content: String,
        categoryId: String,
        importance: MemoryImportance,
        sensitiveConsentGranted: Boolean = false
    ): Result<MemoryRecord> = saveMemory(
        title = title,
        content = content,
        categoryId = categoryId,
        importance = importance,
        source = MemorySource.USER_MANUAL,
        allowDuplicateOverwriteId = id,
        sensitiveConsentGranted = sensitiveConsentGranted
    )

    suspend fun deleteMemory(id: String) = withContext(Dispatchers.IO) {
        dao.deleteMemoryById(id)
    }

    suspend fun deleteMemoriesBulk(ids: Collection<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        dao.deleteMemoriesByIds(ids.toList())
    }

    suspend fun createCustomCategory(rawName: String): Result<MemoryCategory> = withContext(Dispatchers.IO) {
        val clean = rawName.trim().take(48)
        if (clean.length < 2) {
            return@withContext Result.failure(IllegalArgumentException("Category name must be at least 2 characters."))
        }
        val existing = dao.getAllCategoriesOnce()
        if (existing.any { it.name.equals(clean, ignoreCase = true) } ||
            BuiltInMemoryCategory.entries.any {
                it.labelEn.equals(clean, ignoreCase = true) ||
                    it.labelBn.equals(clean, ignoreCase = true) ||
                    it.labelAr.equals(clean, ignoreCase = true)
            }
        ) {
            return@withContext Result.failure(IllegalArgumentException("Category \"$clean\" already exists."))
        }
        val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        dao.upsertCategory(MemoryCategoryEntity(id = id, name = clean, isCustom = true))
        Result.success(MemoryCategory(id = id, name = clean, isCustom = true))
    }

    suspend fun deleteCustomCategory(id: String) = withContext(Dispatchers.IO) {
        if (id.startsWith("custom_")) {
            dao.deleteCategoryById(id)
        }
    }

    suspend fun searchMemories(query: String, categoryId: String? = null): List<MemoryRecord> =
        withContext(Dispatchers.IO) {
            MemoryRetriever.search(getAllMemories(), query, categoryId)
        }

    suspend fun retrieveContextForPrompt(
        userPrompt: String,
        memoryEnabled: Boolean,
        languageCode: String
    ): MemoryContextBundle = withContext(Dispatchers.IO) {
        if (!memoryEnabled) return@withContext MemoryContextBundle()
        val all = getAllMemories()
        if (all.isEmpty()) return@withContext MemoryContextBundle()
        val customMap = dao.getAllCategoriesOnce().associate { it.id to it.name }
        val builtInMap = BuiltInMemoryCategory.entries.associate { it.id to it.labelFor(languageCode) }
        val bundle = MemoryRetriever.retrieveContext(
            memories = all,
            userPrompt = userPrompt,
            memoryEnabled = true,
            categoriesById = builtInMap + customMap
        )
        if (!bundle.isEmpty) {
            dao.markAccessed(bundle.matchedRecords.map { it.id }, System.currentTimeMillis())
        }
        bundle
    }

    suspend fun exportJson(): Pair<String, Int> = withContext(Dispatchers.IO) {
        val all = getAllMemories()
        val customCats = dao.getAllCategoriesOnce().map {
            MemoryCategory(id = it.id, name = it.name, isCustom = true)
        }
        MemoryBackupCodec.exportJson(all, customCats) to all.size
    }

    suspend fun previewImport(rawJson: String): Result<MemoryImportPreview> = withContext(Dispatchers.IO) {
        MemoryBackupCodec.previewImport(rawJson, getAllMemories())
    }

    suspend fun applyImport(
        preview: MemoryImportPreview,
        replaceDuplicates: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        var imported = 0
        preview.customCategories.forEach { cat ->
            dao.upsertCategory(MemoryCategoryEntity(id = cat.id, name = cat.name, isCustom = true))
        }
        preview.newRecords.forEach { rec ->
            val res = saveMemory(
                title = rec.title,
                content = rec.content,
                categoryId = rec.categoryId,
                importance = rec.importance,
                source = MemorySource.IMPORT,
                languageCode = rec.languageCode,
                sensitiveConsentGranted = true // User explicitly confirmed preview dialog before applyImport
            )
            if (res.isSuccess) imported++
        }
        if (replaceDuplicates) {
            preview.duplicateRecords.forEach { (rec, existingId) ->
                val res = saveMemory(
                    title = rec.title,
                    content = rec.content,
                    categoryId = rec.categoryId,
                    importance = rec.importance,
                    source = MemorySource.IMPORT,
                    languageCode = rec.languageCode,
                    allowDuplicateOverwriteId = existingId,
                    sensitiveConsentGranted = true
                )
                if (res.isSuccess) imported++
            }
        }
        Result.success(imported)
    }

    private fun decryptEntity(e: MemoryEntity): MemoryRecord {
        val decTitle = cipher.decrypt(e.title, e.isEncrypted)
        val decContent = cipher.decrypt(e.content, e.isEncrypted)
        return MemoryRecord(
            id = e.id,
            title = decTitle,
            content = decContent,
            categoryId = e.category,
            importance = MemoryImportance.fromLevel(e.importance),
            source = MemorySource.safeParse(e.source),
            languageCode = e.languageCode,
            contentHash = e.contentHash,
            isEncrypted = e.isEncrypted,
            createdAtMs = e.createdAtMs,
            updatedAtMs = e.updatedAtMs,
            lastAccessedAtMs = e.lastAccessedAtMs,
            accessCount = e.accessCount
        )
    }

    private fun buildConciseTitle(content: String): String =
        content.trim().lineSequence().firstOrNull().orEmpty().take(48).ifBlank { "Memory" }
}
