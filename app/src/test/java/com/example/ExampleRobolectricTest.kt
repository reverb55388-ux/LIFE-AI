package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupManager
import com.example.data.EventEntity
import com.example.data.HabitEntity
import com.example.data.NoteEntity
import com.example.data.PreferencesEntity
import com.example.data.RoutineEntity
import com.example.data.TaskEntity
import com.example.data.copyForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name matches LIFE AI — ARIA`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LIFE AI — ARIA", appName)
    }

    @Test
    fun `localized copies support Bengali English and Arabic`() {
        val bn = copyForLanguage("bn")
        val en = copyForLanguage("en")
        val ar = copyForLanguage("ar")
        assertTrue(bn.ariaWakeReply.contains("শুনছি"))
        assertTrue(en.ariaCallGreeting("Fajr").contains("Fajr"))
        assertTrue(ar.greeting.contains("السلام"))
    }

    @Test
    fun `backup manager v2 preserves habits notes events and tts settings`() {
        val tasks = listOf(TaskEntity(id = "task1", title = "Prayer", scheduledEpochMs = 5000L))
        val routines = listOf(RoutineEntity(id = "rtn1", title = "Walk"))
        val habits = listOf(HabitEntity(id = "hab1", title = "Water", targetPerDay = 8, todayCount = 4))
        val notes = listOf(NoteEntity(id = "n1", title = "Idea", body = "Build ARIA"))
        val events = listOf(EventEntity(id = "e1", title = "Mom Birthday", eventEpochMs = 9000L))
        val prefs = PreferencesEntity(languageCode = "bn", ttsSpeed = 1.15f, ttsPitch = 0.92f)

        val json = BackupManager.serialize(tasks, routines, habits, notes, events, prefs)
        val parsed = BackupManager.deserialize(json).getOrThrow()

        assertEquals(1, parsed.tasks.size)
        assertEquals(1, parsed.routines.size)
        assertEquals(1, parsed.habits.size)
        assertEquals("Water", parsed.habits.first().title)
        assertEquals(1, parsed.notes.size)
        assertEquals(1, parsed.events.size)
        assertEquals(1.15f, parsed.preferences?.ttsSpeed ?: 0f, 0.01f)
    }

    @Test
    fun `google services generated resources match uploaded firebase config`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val res = context.resources
        val pkg = context.packageName

        fun getRes(name: String): String {
            val id = res.getIdentifier(name, "string", pkg)
            assertTrue("Missing generated Firebase resource: $name", id != 0)
            return context.getString(id)
        }

        assertEquals(
            "103608159060-7h1m8ot4r5or80kfq6sviehktpnk3gkq.apps.googleusercontent.com",
            getRes("default_web_client_id")
        )
        assertEquals(
            "103608159060-7h1m8ot4r5or80kfq6sviehktpnk3gkq.apps.googleusercontent.com",
            context.getString(R.string.default_web_client_id)
        )
        assertEquals("gen-lang-client-0747091576", getRes("project_id"))
        assertEquals("103608159060", getRes("gcm_defaultSenderId"))
        assertEquals("1:103608159060:android:e9102306fea8875df556c1", getRes("google_app_id"))
        assertEquals(
            "ai-studio-android-lifeaicr-b7f1c75e-2bf8-44ac-9b12-e36c2369e77a",
            getRes("firestore_database_id")
        )
    }

    @Test
    fun `room database persists and queries tasks offline`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.LifeAiDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.lifeAiDao()
            val task = TaskEntity(
                id = "room_test_1",
                title = "Fajr Offline Check",
                scheduledEpochMs = 123_456_789L
            )
            dao.upsertTask(task)
            val loaded = dao.getTaskById("room_test_1")
            assertEquals("Fajr Offline Check", loaded?.title)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room migration 1 to 2 preserves v1 tasks and preferences while adding v2 tables`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE tasks (
                                id TEXT NOT NULL PRIMARY KEY,
                                title TEXT NOT NULL,
                                description TEXT NOT NULL,
                                category TEXT NOT NULL,
                                priority TEXT NOT NULL,
                                scheduledEpochMs INTEGER NOT NULL,
                                durationMinutes INTEGER NOT NULL,
                                completed INTEGER NOT NULL,
                                reminderType TEXT NOT NULL,
                                repeatRule TEXT NOT NULL,
                                clientUpdatedAtMs INTEGER NOT NULL,
                                deleted INTEGER NOT NULL,
                                pendingSync INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE routines (
                                id TEXT NOT NULL PRIMARY KEY,
                                title TEXT NOT NULL,
                                cadence TEXT NOT NULL,
                                hour INTEGER NOT NULL,
                                minute INTEGER NOT NULL,
                                daysMask INTEGER NOT NULL,
                                category TEXT NOT NULL,
                                active INTEGER NOT NULL,
                                reminderType TEXT NOT NULL,
                                clientUpdatedAtMs INTEGER NOT NULL,
                                deleted INTEGER NOT NULL,
                                pendingSync INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE preferences (
                                id TEXT NOT NULL PRIMARY KEY,
                                displayName TEXT NOT NULL,
                                languageCode TEXT NOT NULL,
                                themeMode TEXT NOT NULL,
                                voiceGender TEXT NOT NULL,
                                voiceEnabled INTEGER NOT NULL,
                                notificationsEnabled INTEGER NOT NULL,
                                callRemindersEnabled INTEGER NOT NULL,
                                syncEnabled INTEGER NOT NULL,
                                clientUpdatedAtMs INTEGER NOT NULL,
                                lastSyncedAtMs INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE sync_queue (
                                queueId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                entityType TEXT NOT NULL,
                                entityId TEXT NOT NULL,
                                operation TEXT NOT NULL,
                                enqueuedAtMs INTEGER NOT NULL,
                                attempts INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO tasks VALUES ('v1_task', 'Morning Walk', '', 'HEALTH', 'HIGH', 5000, 30, 0, 'ALARM', 'DAILY', 1000, 0, 1)"
                        )
                        db.execSQL(
                            "INSERT INTO preferences VALUES ('settings', 'Amarchand', 'bn', 'DARK', 'FEMALE', 1, 1, 1, 0, 1000, 0)"
                        )
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )
        helper.writableDatabase.use { v1Db ->
            com.example.data.LifeAiDatabase.MIGRATION_1_2.migrate(v1Db)
        }

        val migratedRoom = androidx.room.Room.databaseBuilder(
            context,
            com.example.data.LifeAiDatabase::class.java,
            dbName
        ).addMigrations(
            com.example.data.LifeAiDatabase.MIGRATION_1_2,
            com.example.data.LifeAiDatabase.MIGRATION_2_3
        )
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migratedRoom.lifeAiDao()
            val preservedTask = dao.getTaskById("v1_task")
            assertEquals("Morning Walk", preservedTask?.title)

            val prefs = dao.getPreferencesOnce()
            assertEquals("bn", prefs?.languageCode)
            assertEquals(0.96f, prefs?.ttsSpeed ?: 0f, 0.01f)
            assertEquals(1.0f, prefs?.ttsPitch ?: 0f, 0.01f)
            assertEquals(false, prefs?.alwaysListeningEnabled)

            dao.upsertHabit(HabitEntity(id = "h_mig", title = "Drink Water", targetPerDay = 8, todayCount = 2))
            dao.upsertNote(NoteEntity(id = "n_mig", title = "Study Note", body = "Finish chapter 3"))
            dao.upsertEvent(EventEntity(id = "e_mig", title = "Doctor Visit", eventEpochMs = 9999L))
            dao.insertChatMessage(com.example.data.ChatMessageEntity(id = "c_mig", role = "user", content = "Hi ARIA"))

            assertEquals(1, dao.getAllHabits().size)
            assertEquals(1, dao.getAllNotes().size)
            assertEquals(1, dao.getAllEvents().size)
        } finally {
            migratedRoom.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `dao handles offline habits notes events and sync queue updates`() = kotlinx.coroutines.test.runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.LifeAiDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.lifeAiDao()
            dao.upsertTask(TaskEntity(id = "t1", title = "Read Quran", scheduledEpochMs = 1000L, pendingSync = true))
            dao.enqueue(com.example.data.SyncQueueEntity(entityType = "TASK", entityId = "t1", operation = "UPSERT"))
            assertEquals(1, dao.getPendingQueue().size)

            dao.markTaskSynced("t1")
            dao.removeQueueForEntity("TASK", "t1")
            assertEquals(false, dao.getTaskById("t1")?.pendingSync)
            assertEquals(0, dao.getPendingQueue().size)

            dao.upsertNote(NoteEntity(id = "n1", title = "Idea", body = "Offline first"))
            assertEquals(1, dao.getAllNotes().size)
            dao.deleteNoteById("n1")
            assertEquals(0, dao.getAllNotes().size)
        } finally {
            db.close()
        }
    }
}
