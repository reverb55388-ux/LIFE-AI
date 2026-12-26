package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AriaCommandBrain
import com.example.ai.AriaLocalAction
import com.example.data.LifeAiDatabase
import com.example.memory.AesGcmMemoryCipher
import com.example.memory.BuiltInMemoryCategory
import com.example.memory.MemoryBackupCodec
import com.example.memory.MemoryCommand
import com.example.memory.MemoryCommandParser
import com.example.memory.MemoryImportance
import com.example.memory.MemoryPrivacyGuard
import com.example.memory.MemoryRepository
import com.example.memory.MemoryRetriever
import com.example.memory.MemorySource
import com.example.memory.MemoryValidationException
import com.example.ui.screens.memoryCopyForLanguage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalMemoryTest {

    private fun testAesCipher(): AesGcmMemoryCipher {
        val kg = KeyGenerator.getInstance("AES").apply { init(256) }
        val key = kg.generateKey()
        return AesGcmMemoryCipher(
            keyProvider = { key },
            schemeName = "Test AES-256-GCM",
            isHardwareProtected = true,
            base64Encoder = { Base64.getEncoder().encodeToString(it) },
            base64Decoder = { Base64.getDecoder().decode(it) }
        )
    }

    @Test
    fun `save edit delete and bulk delete work with AES-256-GCM encryption at rest`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LifeAiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val cipher = testAesCipher()
            val repo = MemoryRepository(db.memoryDao(), cipher)

            // 1. Save memory
            val saved = repo.saveMemory(
                title = "Language",
                content = "I prefer Bengali for daily conversation",
                categoryId = BuiltInMemoryCategory.PREFERENCES.id,
                importance = MemoryImportance.HIGH,
                source = MemorySource.CHAT_COMMAND,
                languageCode = "bn"
            ).getOrThrow()

            // Verify SQLite stores ciphertext, NOT plaintext
            val rawRow = db.memoryDao().getMemoryById(saved.id)!!
            assertTrue(rawRow.isEncrypted)
            assertTrue(rawRow.content.startsWith(AesGcmMemoryCipher.PREFIX))
            assertNotEquals("I prefer Bengali for daily conversation", rawRow.content)

            // Verify decrypted model matches
            assertEquals("I prefer Bengali for daily conversation", repo.getAllMemories().first().content)

            // 2. Duplicate detection rejects identical content
            val dupAttempt = repo.saveMemory(
                title = "language",
                content = "  i prefer bengali for daily conversation  ",
                categoryId = BuiltInMemoryCategory.PREFERENCES.id
            )
            assertTrue(dupAttempt.isFailure)
            assertTrue(dupAttempt.exceptionOrNull() is MemoryValidationException)

            // 3. Edit memory
            val updated = repo.updateMemory(
                id = saved.id,
                title = "Preferred Language",
                content = "I prefer Bengali and English mix",
                categoryId = BuiltInMemoryCategory.COMMUNICATION_PREFS.id,
                importance = MemoryImportance.CRITICAL
            ).getOrThrow()
            assertEquals(saved.id, updated.id)
            assertEquals(saved.createdAtMs, updated.createdAtMs)
            assertEquals("I prefer Bengali and English mix", updated.content)
            assertEquals(MemoryImportance.CRITICAL, updated.importance)

            // 4. Add two more and verify single + bulk delete
            val m2 = repo.saveMemory("Goal", "Build LIFE AI", BuiltInMemoryCategory.LONG_TERM_GOALS.id).getOrThrow()
            val m3 = repo.saveMemory("Hobby", "Reading books", BuiltInMemoryCategory.INTERESTS.id).getOrThrow()
            assertEquals(3, repo.getAllMemories().size)

            repo.deleteMemory(m2.id)
            assertEquals(2, repo.getAllMemories().size)

            repo.deleteMemoriesBulk(listOf(saved.id, m3.id))
            assertTrue(repo.getAllMemories().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `memory persists across database close and reopen`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "memory_persist_${System.nanoTime()}.db"
        val cipher = testAesCipher()

        val db1 = Room.databaseBuilder(context, LifeAiDatabase::class.java, dbName)
            .addMigrations(LifeAiDatabase.MIGRATION_1_2, LifeAiDatabase.MIGRATION_2_3)
            .allowMainThreadQueries().build()
        val repo1 = MemoryRepository(db1.memoryDao(), cipher)
        val saved = repo1.saveMemory(
            title = "Routine",
            content = "Wake up at Fajr every morning",
            categoryId = BuiltInMemoryCategory.DAILY_ROUTINES.id
        ).getOrThrow()
        repo1.createCustomCategory("Family")
        db1.close()

        val db2 = Room.databaseBuilder(context, LifeAiDatabase::class.java, dbName)
            .addMigrations(LifeAiDatabase.MIGRATION_1_2, LifeAiDatabase.MIGRATION_2_3)
            .allowMainThreadQueries().build()
        try {
            val repo2 = MemoryRepository(db2.memoryDao(), cipher)
            val loaded = repo2.getAllMemories()
            assertEquals(1, loaded.size)
            assertEquals(saved.id, loaded.first().id)
            assertEquals("Wake up at Fajr every morning", loaded.first().content)
            assertTrue(db2.memoryDao().getAllCategoriesOnce().any { it.name == "Family" })
        } finally {
            db2.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `migration 2 to 3 preserves v2 records and adds memory schema`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_3_${System.nanoTime()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, description TEXT NOT NULL, category TEXT NOT NULL, priority TEXT NOT NULL, scheduledEpochMs INTEGER NOT NULL, durationMinutes INTEGER NOT NULL, completed INTEGER NOT NULL, reminderType TEXT NOT NULL, repeatRule TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL, deleted INTEGER NOT NULL, pendingSync INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE routines (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, cadence TEXT NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, daysMask INTEGER NOT NULL, category TEXT NOT NULL, active INTEGER NOT NULL, reminderType TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL, deleted INTEGER NOT NULL, pendingSync INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE habits (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, targetPerDay INTEGER NOT NULL, todayCount INTEGER NOT NULL, streakDays INTEGER NOT NULL, lastCompletedDate TEXT NOT NULL, category TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE notes (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL, pinned INTEGER NOT NULL, updatedAtMs INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE important_events (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, eventType TEXT NOT NULL, eventEpochMs INTEGER NOT NULL, notes TEXT NOT NULL, yearlyRepeat INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE chat_messages (id TEXT NOT NULL PRIMARY KEY, role TEXT NOT NULL, content TEXT NOT NULL, timestampMs INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE sync_queue (queueId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, entityType TEXT NOT NULL, entityId TEXT NOT NULL, operation TEXT NOT NULL, enqueuedAtMs INTEGER NOT NULL, attempts INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE preferences (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL, languageCode TEXT NOT NULL, themeMode TEXT NOT NULL, voiceGender TEXT NOT NULL, voiceEnabled INTEGER NOT NULL, ttsSpeed REAL NOT NULL, ttsPitch REAL NOT NULL, alwaysListeningEnabled INTEGER NOT NULL, notificationsEnabled INTEGER NOT NULL, callRemindersEnabled INTEGER NOT NULL, syncEnabled INTEGER NOT NULL, clientUpdatedAtMs INTEGER NOT NULL, lastSyncedAtMs INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO notes VALUES ('n_v2', 'Old Note', 'Keep me safe', 0, 1234)")
                        db.execSQL("INSERT INTO preferences VALUES ('settings', 'User', 'bn', 'DARK', 'FEMALE', 1, 0.96, 1.0, 0, 1, 1, 0, 1000, 0)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.use { LifeAiDatabase.MIGRATION_2_3.migrate(it) }

        val migrated = Room.databaseBuilder(context, LifeAiDatabase::class.java, dbName)
            .addMigrations(LifeAiDatabase.MIGRATION_1_2, LifeAiDatabase.MIGRATION_2_3)
            .allowMainThreadQueries().build()
        try {
            assertEquals("Old Note", migrated.lifeAiDao().getAllNotes().first().title)
            val prefs = migrated.lifeAiDao().getPreferencesOnce()!!
            assertTrue(prefs.memoryEnabled)
            assertEquals(0L, prefs.lastMemoryBackupAtMs)
            assertEquals(0, prefs.lastMemoryBackupCount)

            val repo = MemoryRepository(migrated.memoryDao(), testAesCipher())
            repo.saveMemory("Migrated", "Memory works after v2->v3 upgrade", BuiltInMemoryCategory.WORK_CONTEXT.id).getOrThrow()
            assertEquals(1, repo.getAllMemories().size)
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `retrieval matches relevant bn en ar facts and returns empty when memory is disabled`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LifeAiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = MemoryRepository(db.memoryDao(), testAesCipher())
            val langMem = repo.saveMemory("Language", "আমি বাংলা ভাষায় কথা বলতে পছন্দ করি", BuiltInMemoryCategory.PREFERENCES.id).getOrThrow()
            repo.saveMemory("Birthday", "Best friend birthday is 15 October", BuiltInMemoryCategory.IMPORTANT_DATES.id).getOrThrow()

            // Disabled memory must NEVER return personal facts
            val disabled = repo.retrieveContextForPrompt("Which language do I prefer?", memoryEnabled = false, languageCode = "en")
            assertTrue(disabled.isEmpty)
            assertTrue(disabled.promptContextSection.isEmpty())

            // Cross-lingual match: English question matches Bengali language memory only (NOT birthday!)
            val matched = repo.retrieveContextForPrompt("Which language do I prefer?", memoryEnabled = true, languageCode = "en")
            assertEquals(1, matched.matchedRecords.size)
            assertEquals(langMem.id, matched.matchedRecords.first().id)
            assertTrue(matched.promptContextSection.contains("Saved Fact"))
            assertTrue(matched.cloudDisclosureNeeded)

            // Unrelated query returns nothing
            val unrelated = repo.retrieveContextForPrompt("Explain quantum computing briefly", memoryEnabled = true, languageCode = "en")
            assertTrue(unrelated.isEmpty)

            // Access counter incremented
            assertEquals(1, db.memoryDao().getMemoryById(langMem.id)?.accessCount)
        } finally {
            db.close()
        }
    }

    @Test
    fun `privacy guard blocks passwords otps api keys cards and flags sensitive details`() {
        assertFalse(MemoryPrivacyGuard.inspect("Login", "My password is superSecret123").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("নিরাপত্তা", "আমার পাসওয়ার্ড ১২৩৪").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("سري", "كلمة المرور هي abc").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("OTP", "Bank otp 482910").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("Key", "AIzaSyD1234567890123456789012345678").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("Card", "Card 4532 0151 1283 0366").allowed)
        assertFalse(MemoryPrivacyGuard.inspect("bKash", "My bkash pin is 9988").allowed)

        val sensitiveHealth = MemoryPrivacyGuard.inspect("Medical", "I have diabetes and take daily medicine")
        assertTrue(sensitiveHealth.allowed)
        assertTrue(sensitiveHealth.isSensitive)
        assertTrue(sensitiveHealth.sensitiveTags.contains("Health"))

        val normal = MemoryPrivacyGuard.inspect("Preference", "I prefer Bengali and dark mode")
        assertTrue(normal.allowed)
        assertFalse(normal.isSensitive)

        val redacted = MemoryPrivacyGuard.sanitizeForCloudPrompt("Oops card 4532 0151 1283 0366")
        assertTrue(redacted.contains("[REDACTED_CARD]"))
    }

    @Test
    fun `command parser and ariaCommandBrain handle bn en ar memory commands`() {
        assertTrue(MemoryCommandParser.parse("Turn off personal memory.") is MemoryCommand.ToggleMemory)
        assertEquals(false, (MemoryCommandParser.parse("Turn off personal memory.") as MemoryCommand.ToggleMemory).enabled)
        assertEquals(false, (MemoryCommandParser.parse("মেমোরি বন্ধ করো") as MemoryCommand.ToggleMemory).enabled)
        assertEquals(true, (MemoryCommandParser.parse("فعّل الذاكرة") as MemoryCommand.ToggleMemory).enabled)

        assertTrue(MemoryCommandParser.parse("Show my saved preferences.") is MemoryCommand.ShowSaved)
        assertTrue(MemoryCommandParser.parse("আমার সংরক্ষিত তথ্য দেখাও।") is MemoryCommand.ShowSaved)
        assertTrue(MemoryCommandParser.parse("اعرض تفضيلاتي") is MemoryCommand.ShowSaved)

        val bnSave = MemoryCommandParser.parse("আমার পছন্দগুলো মনে রাখো।")
        assertTrue(bnSave is MemoryCommand.SaveRequest)

        val arSave = MemoryCommandParser.parse("تذكر تفضيلاتي.")
        assertTrue(arSave is MemoryCommand.SaveRequest)

        val enSave = AriaCommandBrain.processUserInput("ARIA, remember that I prefer Bengali.", emptyList(), "en")
        assertTrue(enSave is AriaLocalAction.MemoryAction)
        assertTrue((enSave as AriaLocalAction.MemoryAction).command is MemoryCommand.SaveRequest)

        assertTrue(MemoryCommandParser.parse("আমি আগে কী বলেছিলাম?") is MemoryCommand.RecallQuery)
        assertTrue(MemoryCommandParser.parse("এই তথ্যটি পরিবর্তন করো।") is MemoryCommand.UpdateRequest)
        assertTrue(MemoryCommandParser.parse("এই তথ্যটি ভুলে যাও।") is MemoryCommand.ForgetRequest)
    }

    @Test
    fun `export and import validate schema detect duplicates and block embedded secrets`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LifeAiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = MemoryRepository(db.memoryDao(), testAesCipher())
            repo.saveMemory("Language", "I prefer Bengali", BuiltInMemoryCategory.PREFERENCES.id).getOrThrow()
            repo.createCustomCategory("Study")

            val (json, count) = repo.exportJson()
            assertEquals(1, count)

            // Preview against same DB finds 1 duplicate, 0 new
            val dupPreview = repo.previewImport(json).getOrThrow()
            assertEquals(0, dupPreview.newRecords.size)
            assertEquals(1, dupPreview.duplicateRecords.size)

            // Skip duplicates imports 0
            assertEquals(0, repo.applyImport(dupPreview, replaceDuplicates = false).getOrThrow())

            // Tampered import containing a password gets blocked
            val withSecret = """
                {
                  "app": "LIFE_AI_MEMORY",
                  "schemaVersion": 1,
                  "memories": [
                    {"title":"Goal","content":"Master Kotlin","categoryId":"long_term_goals"},
                    {"title":"Pwd","content":"My password is 12345","categoryId":"personal_profile"}
                  ]
                }
            """.trimIndent()
            val secPreview = repo.previewImport(withSecret).getOrThrow()
            assertEquals(1, secPreview.newRecords.size)
            assertEquals(1, secPreview.blockedSensitiveCount)
            assertEquals(1, repo.applyImport(secPreview, replaceDuplicates = false).getOrThrow())

            // Invalid JSON rejected
            assertTrue(repo.previewImport("{\"app\":\"WRONG\"}").isFailure)
        } finally {
            db.close()
        }
    }

    @Test
    fun `built-in categories and localized copy cover all 11 categories across bn en ar`() {
        assertEquals(11, BuiltInMemoryCategory.entries.size)
        listOf("bn", "en", "ar").forEach { lang ->
            val mc = memoryCopyForLanguage(lang)
            assertTrue(mc.title.isNotBlank())
            assertTrue(mc.bulkDeleteBody.isNotBlank())
            BuiltInMemoryCategory.entries.forEach { cat ->
                assertTrue(cat.labelFor(lang).isNotBlank())
            }
            MemoryImportance.entries.forEach { imp ->
                assertTrue(mc.importanceLabel(imp).isNotBlank())
            }
        }
    }

    @Test
    fun `search filters by query and category accurately`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LifeAiDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo = MemoryRepository(db.memoryDao(), testAesCipher())
            repo.saveMemory("Work", "Android developer at Dhaka", BuiltInMemoryCategory.WORK_CONTEXT.id).getOrThrow()
            repo.saveMemory("Routine", "Morning Fajr and walk", BuiltInMemoryCategory.DAILY_ROUTINES.id).getOrThrow()

            val byCat = repo.searchMemories("", BuiltInMemoryCategory.WORK_CONTEXT.id)
            assertEquals(1, byCat.size)
            assertEquals("Work", byCat.first().title)

            val byQuery = repo.searchMemories("Dhaka")
            assertEquals(1, byQuery.size)
            assertEquals("Work", byQuery.first().title)

            assertTrue(MemoryRetriever.search(repo.getAllMemories(), "nonexistentterm").isEmpty())
        } finally {
            db.close()
        }
    }
}
