package com.example.data

import android.content.Context
import com.example.reminder.AlarmScheduler
import com.example.reminder.SyncWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class LifeAiRepository(
    private val context: Context,
    private val dao: LifeAiDao,
    val cloud: CloudSyncRepository
) {
    val tasks: Flow<List<TaskEntity>> = dao.observeTasks()
    val routines: Flow<List<RoutineEntity>> = dao.observeRoutines()
    val habits: Flow<List<HabitEntity>> = dao.observeHabits()
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()
    val events: Flow<List<EventEntity>> = dao.observeEvents()
    val preferences: Flow<PreferencesEntity> = dao.observePreferences().map {
        it ?: PreferencesEntity()
    }
    val pendingSyncCount: Flow<Int> = dao.observePendingQueueCount()
    val chatMessages: Flow<List<ChatMessageEntity>> = dao.observeChatMessages()

    suspend fun ensureSeeded() {
        if (dao.getPreferencesOnce() == null) {
            dao.upsertPreferences(PreferencesEntity())
        }
        val existing = dao.getAllTasksIncludingDeleted()
        if (existing.isEmpty()) {
            val today = Calendar.getInstance()
            fun at(h: Int, m: Int): Long = (today.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val nowMs = System.currentTimeMillis()
            val seedTasks = listOf(
                TaskEntity(
                    id = "seed_wakeup",
                    title = "ঘুম থেকে ওঠা",
                    description = "সকালের শুরু ও পানি পান",
                    category = TaskCategory.HEALTH.name,
                    priority = TaskPriority.HIGH.name,
                    scheduledEpochMs = at(5, 30),
                    durationMinutes = 20,
                    completed = true,
                    reminderType = ReminderType.ALARM.name,
                    repeatRule = RepeatRule.DAILY.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                TaskEntity(
                    id = "seed_fajr",
                    title = "ফজরের নামাজ",
                    description = "দৈনিক ইবাদত ও কুরআন তিলাওয়াত",
                    category = TaskCategory.PRAYER.name,
                    priority = TaskPriority.URGENT.name,
                    scheduledEpochMs = at(6, 0),
                    durationMinutes = 30,
                    completed = false,
                    reminderType = ReminderType.CALL_STYLE.name,
                    repeatRule = RepeatRule.DAILY.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                TaskEntity(
                    id = "seed_breakfast",
                    title = "নাশতা ও পরিকল্পনা",
                    description = "স্বাস্থ্যকর সকালের খাবার",
                    category = TaskCategory.PERSONAL.name,
                    priority = TaskPriority.MEDIUM.name,
                    scheduledEpochMs = at(7, 0),
                    durationMinutes = 30,
                    completed = false,
                    reminderType = ReminderType.NOTIFICATION.name,
                    repeatRule = RepeatRule.DAILY.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                TaskEntity(
                    id = "seed_focus",
                    title = "গভীর মনোযোগে কাজ",
                    description = "দিনের সবচেয়ে গুরুত্বপূর্ণ প্রজেক্ট",
                    category = TaskCategory.WORK.name,
                    priority = TaskPriority.HIGH.name,
                    scheduledEpochMs = at(9, 30),
                    durationMinutes = 90,
                    completed = false,
                    reminderType = ReminderType.NOTIFICATION.name,
                    repeatRule = RepeatRule.WEEKDAYS.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                TaskEntity(
                    id = "seed_study",
                    title = "নতুন দক্ষতা শেখা",
                    description = "৩০ মিনিট পড়াশোনা",
                    category = TaskCategory.STUDY.name,
                    priority = TaskPriority.MEDIUM.name,
                    scheduledEpochMs = at(19, 30),
                    durationMinutes = 45,
                    completed = false,
                    reminderType = ReminderType.NOTIFICATION.name,
                    repeatRule = RepeatRule.DAILY.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                )
            )
            dao.upsertTasks(seedTasks)
            seedTasks.forEach { AlarmScheduler.scheduleTask(context, it) }

            val seedRoutines = listOf(
                RoutineEntity(
                    id = "routine_fajr",
                    title = "ফজরের নামাজ ও সকালের জিকির",
                    cadence = RoutineCadence.DAILY.name,
                    hour = 5,
                    minute = 30,
                    daysMask = 127,
                    category = TaskCategory.PRAYER.name,
                    active = true,
                    reminderType = ReminderType.CALL_STYLE.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                RoutineEntity(
                    id = "routine_walk",
                    title = "সকালের হাঁটা / ব্যায়াম",
                    cadence = RoutineCadence.DAILY.name,
                    hour = 6,
                    minute = 30,
                    daysMask = 127,
                    category = TaskCategory.HEALTH.name,
                    active = true,
                    reminderType = ReminderType.ALARM.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                ),
                RoutineEntity(
                    id = "routine_weekly_review",
                    title = "সাপ্তাহিক পরিকল্পনা ও রিপোর্ট",
                    cadence = RoutineCadence.WEEKLY.name,
                    hour = 20,
                    minute = 0,
                    daysMask = 32,
                    category = TaskCategory.WORK.name,
                    active = true,
                    reminderType = ReminderType.NOTIFICATION.name,
                    clientUpdatedAtMs = nowMs,
                    pendingSync = false
                )
            )
            seedRoutines.forEach {
                dao.upsertRoutine(it)
                AlarmScheduler.scheduleRoutine(context, it)
            }
        }

        if (dao.getAllHabits().isEmpty()) {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            listOf(
                HabitEntity("hab_water", "৮ গ্লাস পানি পান", 8, 3, 5, todayKey, TaskCategory.HEALTH.name),
                HabitEntity("hab_quran", "কুরআন / বই পড়া", 1, 0, 7, "", TaskCategory.PRAYER.name),
                HabitEntity("hab_walk", "২০ মিনিট হাঁটা", 1, 1, 4, todayKey, TaskCategory.HEALTH.name)
            ).forEach { dao.upsertHabit(it) }
        }
    }

    suspend fun saveTask(task: TaskEntity) {
        val now = System.currentTimeMillis()
        val finalTask = task.copy(
            id = task.id.ifBlank { "task_${UUID.randomUUID().toString().replace("-", "").take(16)}" },
            clientUpdatedAtMs = now,
            pendingSync = true
        )
        dao.upsertTask(finalTask)
        AlarmScheduler.scheduleTask(context, finalTask)
        dao.enqueue(SyncQueueEntity(entityType = "TASK", entityId = finalTask.id, operation = "UPSERT"))
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
    }

    suspend fun toggleTaskCompleted(task: TaskEntity) {
        saveTask(task.copy(completed = !task.completed))
    }

    suspend fun postponeTaskByMinutes(task: TaskEntity, minutes: Int) {
        saveTask(task.copy(scheduledEpochMs = task.scheduledEpochMs + minutes * 60_000L))
    }

    suspend fun deleteTask(task: TaskEntity) {
        val now = System.currentTimeMillis()
        val tombstone = task.copy(deleted = true, clientUpdatedAtMs = now, pendingSync = true)
        dao.upsertTask(tombstone)
        AlarmScheduler.cancelById(context, task.id)
        dao.enqueue(SyncQueueEntity(entityType = "TASK", entityId = task.id, operation = "DELETE"))
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
    }

    suspend fun saveRoutine(routine: RoutineEntity) {
        val now = System.currentTimeMillis()
        val finalRoutine = routine.copy(
            id = routine.id.ifBlank { "rtn_${UUID.randomUUID().toString().replace("-", "").take(16)}" },
            clientUpdatedAtMs = now,
            pendingSync = true
        )
        dao.upsertRoutine(finalRoutine)
        AlarmScheduler.scheduleRoutine(context, finalRoutine)
        dao.enqueue(SyncQueueEntity(entityType = "ROUTINE", entityId = finalRoutine.id, operation = "UPSERT"))
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
    }

    suspend fun deleteRoutine(routine: RoutineEntity) {
        val now = System.currentTimeMillis()
        dao.upsertRoutine(routine.copy(deleted = true, clientUpdatedAtMs = now, pendingSync = true))
        AlarmScheduler.cancelById(context, routine.id)
        dao.enqueue(SyncQueueEntity(entityType = "ROUTINE", entityId = routine.id, operation = "DELETE"))
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
    }

    suspend fun saveHabit(habit: HabitEntity) {
        val id = habit.id.ifBlank { "hab_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        dao.upsertHabit(habit.copy(id = id, clientUpdatedAtMs = System.currentTimeMillis()))
    }

    suspend fun incrementHabit(habit: HabitEntity) {
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val isNewDay = habit.lastCompletedDate != todayKey
        val nextCount = if (isNewDay) 1 else (habit.todayCount + 1).coerceAtMost(habit.targetPerDay)
        val reachedTarget = nextCount >= habit.targetPerDay
        val nextStreak = if (reachedTarget && isNewDay) habit.streakDays + 1 else if (reachedTarget && habit.streakDays == 0) 1 else habit.streakDays
        dao.upsertHabit(
            habit.copy(
                todayCount = nextCount,
                streakDays = nextStreak,
                lastCompletedDate = if (reachedTarget) todayKey else habit.lastCompletedDate,
                clientUpdatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHabit(id: String) = dao.deleteHabitById(id)

    suspend fun saveNote(note: NoteEntity) {
        val id = note.id.ifBlank { "note_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        dao.upsertNote(note.copy(id = id, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deleteNote(id: String) = dao.deleteNoteById(id)

    suspend fun saveEvent(event: EventEntity) {
        val id = event.id.ifBlank { "evt_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        dao.upsertEvent(event.copy(id = id))
    }

    suspend fun deleteEvent(id: String) = dao.deleteEventById(id)

    suspend fun updatePreferences(transform: (PreferencesEntity) -> PreferencesEntity) {
        val current = dao.getPreferencesOnce() ?: PreferencesEntity()
        val updated = transform(current).copy(clientUpdatedAtMs = System.currentTimeMillis())
        dao.upsertPreferences(updated)
        dao.enqueue(SyncQueueEntity(entityType = "PREFERENCES", entityId = "settings", operation = "UPSERT"))
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
    }

    suspend fun addChatMessage(role: String, content: String): ChatMessageEntity {
        val msg = ChatMessageEntity(
            id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            role = role,
            content = content,
            timestampMs = System.currentTimeMillis()
        )
        dao.insertChatMessage(msg)
        return msg
    }

    suspend fun clearChat() {
        dao.clearChatMessages()
    }

    suspend fun exportBackupJson(): String {
        return BackupManager.serialize(
            tasks = dao.getAllTasksIncludingDeleted(),
            routines = dao.getAllRoutinesIncludingDeleted(),
            habits = dao.getAllHabits(),
            notes = dao.getAllNotes(),
            events = dao.getAllEvents(),
            prefs = dao.getPreferencesOnce()
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> {
        val parsed = BackupManager.deserialize(rawJson).getOrElse { return Result.failure(it) }
        var restored = 0
        parsed.tasks.forEach { t ->
            val local = dao.getTaskById(t.id)
            if (local == null || t.clientUpdatedAtMs >= local.clientUpdatedAtMs) {
                dao.upsertTask(t)
                AlarmScheduler.scheduleTask(context, t)
                dao.enqueue(SyncQueueEntity(entityType = "TASK", entityId = t.id, operation = "UPSERT"))
                restored++
            }
        }
        parsed.routines.forEach { r ->
            val local = dao.getRoutineById(r.id)
            if (local == null || r.clientUpdatedAtMs >= local.clientUpdatedAtMs) {
                dao.upsertRoutine(r)
                AlarmScheduler.scheduleRoutine(context, r)
                dao.enqueue(SyncQueueEntity(entityType = "ROUTINE", entityId = r.id, operation = "UPSERT"))
                restored++
            }
        }
        parsed.habits.forEach { dao.upsertHabit(it); restored++ }
        parsed.notes.forEach { dao.upsertNote(it); restored++ }
        parsed.events.forEach { dao.upsertEvent(it); restored++ }
        parsed.preferences?.let { dao.upsertPreferences(it) }
        if (cloud.currentUserIdOrNull() != null) {
            SyncWorker.enqueueWhenOnline(context)
        }
        return Result.success(restored)
    }

    suspend fun syncWithCloud(): Result<Int> {
        if (cloud.currentUserIdOrNull() == null) {
            return Result.failure(IllegalStateException("Not signed in to Google."))
        }
        var syncedCount = 0
        val queue = dao.getPendingQueue()
        for (item in queue) {
            val res = when (item.entityType) {
                "TASK" -> {
                    val task = dao.getTaskById(item.entityId)
                    if (task != null) cloud.upsertTask(task) else Result.success(Unit)
                }
                "ROUTINE" -> {
                    val routine = dao.getRoutineById(item.entityId)
                    if (routine != null) cloud.upsertRoutine(routine) else Result.success(Unit)
                }
                "PREFERENCES" -> {
                    val prefs = dao.getPreferencesOnce()
                    if (prefs != null) cloud.upsertPreferences(prefs) else Result.success(Unit)
                }
                else -> Result.success(Unit)
            }
            if (res.isSuccess) {
                dao.removeQueueItem(item.queueId)
                if (item.entityType == "TASK") dao.markTaskSynced(item.entityId)
                if (item.entityType == "ROUTINE") dao.markRoutineSynced(item.entityId)
                syncedCount++
            } else {
                dao.incrementQueueAttempts(item.queueId)
                return Result.failure(res.exceptionOrNull() ?: Exception("Sync push failed"))
            }
        }

        val remote = cloud.fetchAllRemote().getOrElse { return Result.failure(it) }
        val (remoteTasks, remoteRoutines, remotePref) = remote
        for (rt in remoteTasks) {
            if (rt.id.isBlank()) continue
            val local = dao.getTaskById(rt.id)
            if (local == null || rt.clientUpdatedAtMs > local.clientUpdatedAtMs) {
                val merged = TaskEntity(
                    id = rt.id,
                    title = rt.title,
                    description = rt.description,
                    category = rt.category,
                    priority = rt.priority,
                    scheduledEpochMs = rt.scheduledEpochMs,
                    durationMinutes = rt.durationMinutes,
                    completed = rt.completed,
                    reminderType = rt.reminderType,
                    repeatRule = rt.repeatRule,
                    clientUpdatedAtMs = rt.clientUpdatedAtMs,
                    deleted = rt.deleted,
                    pendingSync = false
                )
                dao.upsertTask(merged)
                AlarmScheduler.scheduleTask(context, merged)
                syncedCount++
            }
        }
        for (rr in remoteRoutines) {
            if (rr.id.isBlank()) continue
            val local = dao.getRoutineById(rr.id)
            if (local == null || rr.clientUpdatedAtMs > local.clientUpdatedAtMs) {
                val merged = RoutineEntity(
                    id = rr.id,
                    title = rr.title,
                    cadence = rr.cadence,
                    hour = rr.hour,
                    minute = rr.minute,
                    daysMask = rr.daysMask,
                    category = rr.category,
                    active = rr.active,
                    reminderType = rr.reminderType,
                    clientUpdatedAtMs = rr.clientUpdatedAtMs,
                    deleted = rr.deleted,
                    pendingSync = false
                )
                dao.upsertRoutine(merged)
                AlarmScheduler.scheduleRoutine(context, merged)
                syncedCount++
            }
        }
        if (remotePref != null) {
            val localPref = dao.getPreferencesOnce()
            if (localPref == null || remotePref.clientUpdatedAtMs > localPref.clientUpdatedAtMs) {
                dao.upsertPreferences(
                    PreferencesEntity(
                        id = "settings",
                        displayName = remotePref.displayName,
                        languageCode = remotePref.languageCode,
                        themeMode = remotePref.themeMode,
                        voiceGender = remotePref.voiceGender,
                        voiceEnabled = remotePref.voiceEnabled,
                        ttsSpeed = localPref?.ttsSpeed ?: 0.96f,
                        ttsPitch = localPref?.ttsPitch ?: 1.0f,
                        alwaysListeningEnabled = localPref?.alwaysListeningEnabled ?: false,
                        notificationsEnabled = remotePref.notificationsEnabled,
                        callRemindersEnabled = remotePref.callRemindersEnabled,
                        syncEnabled = true,
                        memoryEnabled = localPref?.memoryEnabled ?: true,
                        lastMemoryBackupAtMs = localPref?.lastMemoryBackupAtMs ?: 0L,
                        lastMemoryBackupCount = localPref?.lastMemoryBackupCount ?: 0,
                        clientUpdatedAtMs = remotePref.clientUpdatedAtMs,
                        lastSyncedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }

        val finalPrefs = dao.getPreferencesOnce() ?: PreferencesEntity()
        dao.upsertPreferences(finalPrefs.copy(lastSyncedAtMs = System.currentTimeMillis(), syncEnabled = true))
        return Result.success(syncedCount)
    }
}
