package com.example.memory

import com.example.data.AppLanguage
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Validated JSON export/import codec for user-controlled Personal Memory backups.
 * Never silently overwrites records — previewImport returns new vs duplicate vs blocked counts.
 */
object MemoryBackupCodec {
    private const val APP_TAG = "LIFE_AI_MEMORY"
    private const val SCHEMA_VERSION = 1

    fun exportJson(
        memories: List<MemoryRecord>,
        customCategories: List<MemoryCategory>,
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("app", APP_TAG)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAtMs", exportedAtMs)
        }

        val catArr = JSONArray()
        customCategories.filter { it.isCustom }.forEach { cat ->
            catArr.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                }
            )
        }
        root.put("customCategories", catArr)

        val memArr = JSONArray()
        memories.forEach { m ->
            memArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("content", m.content)
                    put("categoryId", m.categoryId)
                    put("importance", m.importance.level)
                    put("source", m.source.key)
                    put("languageCode", m.languageCode)
                    put("createdAtMs", m.createdAtMs)
                    put("updatedAtMs", m.updatedAtMs)
                }
            )
        }
        root.put("memories", memArr)
        return root.toString(2)
    }

    fun previewImport(
        rawJson: String,
        existingMemories: List<MemoryRecord>
    ): Result<MemoryImportPreview> = runCatching {
        val root = JSONObject(rawJson)
        require(root.optString("app") == APP_TAG) {
            "Invalid memory backup file (expected LIFE_AI_MEMORY format)."
        }

        val existingByHash = existingMemories.associateBy {
            it.contentHash.ifBlank { MemoryHasher.sha256Hex(it.title, it.content) }
        }
        val existingById = existingMemories.associateBy { it.id }

        val customCats = mutableListOf<MemoryCategory>()
        val catArr = root.optJSONArray("customCategories") ?: JSONArray()
        for (i in 0 until catArr.length()) {
            val obj = catArr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim().take(64)
            val name = obj.optString("name").trim().take(60)
            if (id.isNotEmpty() && name.isNotEmpty()) {
                customCats.add(MemoryCategory(id = id, name = name, isCustom = true))
            }
        }

        val memArr = root.optJSONArray("memories") ?: JSONArray()
        val newRecords = mutableListOf<MemoryRecord>()
        val duplicateRecords = mutableListOf<Pair<MemoryRecord, String>>()
        val seenImportHashes = mutableSetOf<String>()
        var blockedCount = 0
        var invalidCount = 0

        for (i in 0 until memArr.length()) {
            val obj = memArr.optJSONObject(i)
            if (obj == null) {
                invalidCount++
                continue
            }
            val title = obj.optString("title").trim().take(120)
            val content = obj.optString("content").trim().take(2_000)
            if (content.isEmpty()) {
                invalidCount++
                continue
            }
            val finalTitle = title.ifBlank { content.take(48) }

            val privacy = MemoryPrivacyGuard.inspect(finalTitle, content)
            if (!privacy.allowed) {
                blockedCount++
                continue
            }

            val id = obj.optString("id").trim().ifBlank {
                "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            }
            val categoryId = obj.optString("categoryId").trim()
                .ifBlank { BuiltInMemoryCategory.PERSONAL_PROFILE.id }
            val importance = MemoryImportance.fromLevel(obj.optInt("importance", MemoryImportance.NORMAL.level))
            val languageCode = AppLanguage.safeParse(obj.optString("languageCode")).code
            val now = System.currentTimeMillis()
            val hash = MemoryHasher.sha256Hex(finalTitle, content)

            val record = MemoryRecord(
                id = id,
                title = finalTitle,
                content = content,
                categoryId = categoryId,
                importance = importance,
                source = MemorySource.IMPORT,
                languageCode = languageCode,
                contentHash = hash,
                isEncrypted = false,
                createdAtMs = obj.optLong("createdAtMs", now),
                updatedAtMs = obj.optLong("updatedAtMs", now),
                lastAccessedAtMs = 0L,
                accessCount = 0
            )

            val existingMatchId = existingByHash[hash]?.id ?: existingById[id]?.id
            if (existingMatchId != null) {
                duplicateRecords.add(record to existingMatchId)
            } else if (seenImportHashes.add(hash)) {
                newRecords.add(record)
            } else {
                duplicateRecords.add(record to id)
            }
        }

        MemoryImportPreview(
            totalInFile = memArr.length(),
            newRecords = newRecords,
            duplicateRecords = duplicateRecords,
            blockedSensitiveCount = blockedCount,
            invalidCount = invalidCount,
            customCategories = customCats
        )
    }
}
