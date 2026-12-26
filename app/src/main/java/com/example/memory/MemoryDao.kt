package com.example.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY importance DESC, updatedAtMs DESC")
    fun observeMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY importance DESC, updatedAtMs DESC")
    suspend fun getAllMemoriesOnce(): List<MemoryEntity>

    @Query("SELECT * FROM memories WHERE id = :id LIMIT 1")
    suspend fun getMemoryById(id: String): MemoryEntity?

    @Query("SELECT * FROM memories WHERE contentHash = :hash LIMIT 1")
    suspend fun findByContentHash(hash: String): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(entity: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: String)

    @Query("DELETE FROM memories WHERE id IN (:ids)")
    suspend fun deleteMemoriesByIds(ids: List<String>)

    @Query("UPDATE memories SET lastAccessedAtMs = :accessedAtMs, accessCount = accessCount + 1 WHERE id IN (:ids)")
    suspend fun markAccessed(ids: List<String>, accessedAtMs: Long)

    // Custom categories
    @Query("SELECT * FROM memory_categories ORDER BY name ASC")
    fun observeCategories(): Flow<List<MemoryCategoryEntity>>

    @Query("SELECT * FROM memory_categories ORDER BY name ASC")
    suspend fun getAllCategoriesOnce(): List<MemoryCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: MemoryCategoryEntity)

    @Query("DELETE FROM memory_categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)
}
