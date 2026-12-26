package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.memory.MemoryCategoryEntity
import com.example.memory.MemoryDao
import com.example.memory.MemoryEntity

@Database(
    entities = [
        TaskEntity::class,
        RoutineEntity::class,
        HabitEntity::class,
        NoteEntity::class,
        EventEntity::class,
        PreferencesEntity::class,
        SyncQueueEntity::class,
        ChatMessageEntity::class,
        MemoryEntity::class,
        MemoryCategoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LifeAiDatabase : RoomDatabase() {
    abstract fun lifeAiDao(): LifeAiDao
    abstract fun memoryDao(): MemoryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS habits (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        targetPerDay INTEGER NOT NULL,
                        todayCount INTEGER NOT NULL,
                        streakDays INTEGER NOT NULL,
                        lastCompletedDate TEXT NOT NULL,
                        category TEXT NOT NULL,
                        clientUpdatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notes (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        body TEXT NOT NULL,
                        pinned INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS important_events (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        eventType TEXT NOT NULL,
                        eventEpochMs INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        yearlyRepeat INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        role TEXT NOT NULL,
                        content TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(preferences)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext() && nameIdx >= 0) {
                        existingCols += cursor.getString(nameIdx)
                    }
                }
                if ("ttsSpeed" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN ttsSpeed REAL NOT NULL DEFAULT 0.96")
                }
                if ("ttsPitch" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN ttsPitch REAL NOT NULL DEFAULT 1.0")
                }
                if ("alwaysListeningEnabled" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN alwaysListeningEnabled INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS memories (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        category TEXT NOT NULL,
                        importance INTEGER NOT NULL,
                        source TEXT NOT NULL,
                        languageCode TEXT NOT NULL,
                        contentHash TEXT NOT NULL,
                        isEncrypted INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        lastAccessedAtMs INTEGER NOT NULL,
                        accessCount INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_memories_category ON memories(category)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_memories_contentHash ON memories(contentHash)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS memory_categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        isCustom INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                val existingCols = mutableSetOf<String>()
                db.query("PRAGMA table_info(preferences)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext() && nameIdx >= 0) {
                        existingCols += cursor.getString(nameIdx)
                    }
                }
                if ("memoryEnabled" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN memoryEnabled INTEGER NOT NULL DEFAULT 1")
                }
                if ("lastMemoryBackupAtMs" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN lastMemoryBackupAtMs INTEGER NOT NULL DEFAULT 0")
                }
                if ("lastMemoryBackupCount" !in existingCols) {
                    db.execSQL("ALTER TABLE preferences ADD COLUMN lastMemoryBackupCount INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        @Volatile
        private var INSTANCE: LifeAiDatabase? = null

        fun getInstance(context: Context): LifeAiDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LifeAiDatabase::class.java,
                    "life_ai_offline.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
