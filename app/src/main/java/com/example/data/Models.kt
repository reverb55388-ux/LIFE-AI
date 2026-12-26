package com.example.data

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskCategory {
    PRAYER, WORK, HEALTH, STUDY, PERSONAL, FAMILY, FINANCE;

    companion object {
        fun safeParse(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PERSONAL
    }
}

enum class TaskPriority {
    LOW, MEDIUM, HIGH, URGENT;

    companion object {
        fun safeParse(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: MEDIUM
    }
}

enum class ReminderType {
    NONE, NOTIFICATION, ALARM, CALL_STYLE;

    companion object {
        fun safeParse(raw: String?): ReminderType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: NOTIFICATION
    }
}

enum class RepeatRule {
    NONE, DAILY, WEEKLY, WEEKDAYS;

    companion object {
        fun safeParse(raw: String?): RepeatRule =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: NONE
    }
}

enum class RoutineCadence {
    DAILY, WEEKLY;

    companion object {
        fun safeParse(raw: String?): RoutineCadence =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: DAILY
    }
}

enum class AppLanguage(val code: String, val nativeLabel: String, val bcp47: String) {
    BENGALI("bn", "বাংলা", "bn-BD"),
    ENGLISH("en", "English", "en-US"),
    ARABIC("ar", "العربية", "ar-SA");

    companion object {
        fun safeParse(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: BENGALI
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun safeParse(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: DARK
    }
}

enum class VoiceGender {
    FEMALE, MALE;

    companion object {
        fun safeParse(raw: String?): VoiceGender =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: FEMALE
    }
}

enum class EventType {
    BIRTHDAY, ANNIVERSARY, APPOINTMENT, IMPORTANT;

    companion object {
        fun safeParse(raw: String?): EventType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: IMPORTANT
    }
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val category: String = TaskCategory.PERSONAL.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val scheduledEpochMs: Long,
    val durationMinutes: Int = 30,
    val completed: Boolean = false,
    val reminderType: String = ReminderType.NOTIFICATION.name,
    val repeatRule: String = RepeatRule.NONE.name,
    val clientUpdatedAtMs: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val pendingSync: Boolean = true
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String,
    val title: String,
    val cadence: String = RoutineCadence.DAILY.name,
    val hour: Int = 6,
    val minute: Int = 0,
    val daysMask: Int = 127,
    val category: String = TaskCategory.PERSONAL.name,
    val active: Boolean = true,
    val reminderType: String = ReminderType.NOTIFICATION.name,
    val clientUpdatedAtMs: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
    val pendingSync: Boolean = true
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val targetPerDay: Int = 1,
    val todayCount: Int = 0,
    val streakDays: Int = 0,
    val lastCompletedDate: String = "", // yyyy-MM-dd
    val category: String = TaskCategory.HEALTH.name,
    val clientUpdatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val pinned: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "important_events")
data class EventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val eventType: String = EventType.BIRTHDAY.name,
    val eventEpochMs: Long,
    val notes: String = "",
    val yearlyRepeat: Boolean = true
)

@Entity(tableName = "preferences")
data class PreferencesEntity(
    @PrimaryKey val id: String = "settings",
    val displayName: String = "",
    val languageCode: String = AppLanguage.BENGALI.code,
    val themeMode: String = ThemeMode.DARK.name,
    val voiceGender: String = VoiceGender.FEMALE.name,
    val voiceEnabled: Boolean = true,
    val ttsSpeed: Float = 0.96f,
    val ttsPitch: Float = 1.0f,
    val alwaysListeningEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val callRemindersEnabled: Boolean = true,
    val syncEnabled: Boolean = false,
    val memoryEnabled: Boolean = true,
    val lastMemoryBackupAtMs: Long = 0L,
    val lastMemoryBackupCount: Int = 0,
    val clientUpdatedAtMs: Long = System.currentTimeMillis(),
    val lastSyncedAtMs: Long = 0L
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val queueId: Long = 0L,
    val entityType: String, // TASK, ROUTINE, PREFERENCES
    val entityId: String,
    val operation: String,  // UPSERT, DELETE
    val enqueuedAtMs: Long = System.currentTimeMillis(),
    val attempts: Int = 0
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String, // user, model
    val content: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class FirestoreTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = TaskCategory.PERSONAL.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val scheduledEpochMs: Long = 0L,
    val durationMinutes: Int = 30,
    val completed: Boolean = false,
    val reminderType: String = ReminderType.NOTIFICATION.name,
    val repeatRule: String = RepeatRule.NONE.name,
    val clientUpdatedAtMs: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreRoutine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val cadence: String = RoutineCadence.DAILY.name,
    val hour: Int = 6,
    val minute: Int = 0,
    val daysMask: Int = 127,
    val category: String = TaskCategory.PERSONAL.name,
    val active: Boolean = true,
    val reminderType: String = ReminderType.NOTIFICATION.name,
    val clientUpdatedAtMs: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestorePreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val languageCode: String = AppLanguage.BENGALI.code,
    val themeMode: String = ThemeMode.DARK.name,
    val voiceGender: String = VoiceGender.FEMALE.name,
    val voiceEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val callRemindersEnabled: Boolean = true,
    val syncEnabled: Boolean = false,
    val clientUpdatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SmartScheduleSuggestion(
    val title: String,
    val description: String,
    val category: TaskCategory,
    val priority: TaskPriority,
    val hour: Int,
    val minute: Int,
    val durationMinutes: Int,
    val reminderType: ReminderType
)
