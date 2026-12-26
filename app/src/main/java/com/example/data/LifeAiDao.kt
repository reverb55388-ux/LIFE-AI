package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LifeAiDao {
    // Tasks
    @Query("SELECT * FROM tasks WHERE deleted = 0 ORDER BY scheduledEpochMs ASC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksIncludingDeleted(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(tasks: List<TaskEntity>)

    @Query("UPDATE tasks SET pendingSync = 0 WHERE id = :id")
    suspend fun markTaskSynced(id: String)

    // Routines
    @Query("SELECT * FROM routines WHERE deleted = 0 ORDER BY hour ASC, minute ASC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines")
    suspend fun getAllRoutinesIncludingDeleted(): List<RoutineEntity>

    @Query("SELECT * FROM routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: String): RoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: RoutineEntity)

    @Query("UPDATE routines SET pendingSync = 0 WHERE id = :id")
    suspend fun markRoutineSynced(id: String)

    // Habits
    @Query("SELECT * FROM habits ORDER BY streakDays DESC, title ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllHabits(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabitById(id: String)

    // Notes
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAtMs DESC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    // Important Events & Birthdays
    @Query("SELECT * FROM important_events ORDER BY eventEpochMs ASC")
    fun observeEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM important_events")
    suspend fun getAllEvents(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventEntity)

    @Query("DELETE FROM important_events WHERE id = :id")
    suspend fun deleteEventById(id: String)

    // Preferences
    @Query("SELECT * FROM preferences WHERE id = 'settings' LIMIT 1")
    fun observePreferences(): Flow<PreferencesEntity?>

    @Query("SELECT * FROM preferences WHERE id = 'settings' LIMIT 1")
    suspend fun getPreferencesOnce(): PreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: PreferencesEntity)

    // Sync Queue
    @Query("SELECT * FROM sync_queue ORDER BY enqueuedAtMs ASC")
    suspend fun getPendingQueue(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observePendingQueueCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun removeQueueForEntity(entityType: String, entityId: String)

    @Query("DELETE FROM sync_queue WHERE queueId = :queueId")
    suspend fun removeQueueItem(queueId: Long)

    @Query("UPDATE sync_queue SET attempts = attempts + 1 WHERE queueId = :queueId")
    suspend fun incrementQueueAttempts(queueId: Long)

    // Chat Messages
    @Query("SELECT * FROM chat_messages ORDER BY timestampMs ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()
}
