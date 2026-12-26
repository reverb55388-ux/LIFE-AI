package com.example

import android.content.Context
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AriaCommandBrain
import com.example.ai.AriaLocalAction
import com.example.data.TaskEntity
import com.example.data.VoiceGender
import com.example.reminder.TtsLanguageStatus
import com.example.reminder.TtsVoiceOption
import com.example.reminder.VoiceAssistantManager
import com.example.reminder.VoiceEngineUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceEngineTest {

    @Test
    fun `normalizeRmsDb clamps ambient silence loud speech and invalid values`() {
        assertEquals(0f, VoiceEngineUtils.normalizeRmsDb(-5f), 0.001f)
        assertEquals(0f, VoiceEngineUtils.normalizeRmsDb(-2f), 0.001f)
        assertEquals(0.5f, VoiceEngineUtils.normalizeRmsDb(4f), 0.001f)
        assertEquals(1f, VoiceEngineUtils.normalizeRmsDb(10f), 0.001f)
        assertEquals(1f, VoiceEngineUtils.normalizeRmsDb(28f), 0.001f)
        assertEquals(0f, VoiceEngineUtils.normalizeRmsDb(Float.NaN), 0.001f)
        assertEquals(0f, VoiceEngineUtils.normalizeRmsDb(Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(0f, VoiceEngineUtils.normalizeRmsDb(Float.NEGATIVE_INFINITY), 0.001f)
    }

    @Test
    fun `mapTtsAvailability returns honest status values`() {
        assertEquals(TtsLanguageStatus.INSTALLED, VoiceEngineUtils.mapTtsAvailability(TextToSpeech.LANG_AVAILABLE))
        assertEquals(TtsLanguageStatus.INSTALLED, VoiceEngineUtils.mapTtsAvailability(TextToSpeech.LANG_COUNTRY_AVAILABLE))
        assertEquals(TtsLanguageStatus.INSTALLED, VoiceEngineUtils.mapTtsAvailability(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
        assertEquals(TtsLanguageStatus.MISSING_DATA, VoiceEngineUtils.mapTtsAvailability(TextToSpeech.LANG_MISSING_DATA))
        assertEquals(TtsLanguageStatus.NOT_SUPPORTED, VoiceEngineUtils.mapTtsAvailability(TextToSpeech.LANG_NOT_SUPPORTED))
        assertEquals(TtsLanguageStatus.UNKNOWN, VoiceEngineUtils.mapTtsAvailability(-999))
    }

    @Test
    fun `inferVoiceGender detects hints and returns null when ambiguous`() {
        assertEquals(VoiceGender.MALE, VoiceEngineUtils.inferVoiceGender("bn-bd-x-bnm-local"))
        assertEquals(VoiceGender.FEMALE, VoiceEngineUtils.inferVoiceGender("en-us-x-samantha-female"))
        assertEquals(VoiceGender.MALE, VoiceEngineUtils.inferVoiceGender("ar-sa-male-network"))
        assertNull(VoiceEngineUtils.inferVoiceGender("en-us-x-iol-local"))
    }

    @Test
    fun `selectBestVoiceOption honors explicit name then offline gender match then fallback`() {
        val onlineFemale = TtsVoiceOption(
            name = "en-us-female-net",
            displayName = "en-US • Female (Online)",
            localeTag = "en-US",
            isNetworkRequired = true,
            inferredGender = VoiceGender.FEMALE,
            quality = 500
        )
        val offlineFemaleLow = TtsVoiceOption(
            name = "en-us-female-local-low",
            displayName = "en-US • Female (Offline)",
            localeTag = "en-US",
            isNetworkRequired = false,
            inferredGender = VoiceGender.FEMALE,
            quality = 300
        )
        val offlineFemaleHigh = TtsVoiceOption(
            name = "en-us-female-local-high",
            displayName = "en-US • Female (Offline)",
            localeTag = "en-US",
            isNetworkRequired = false,
            inferredGender = VoiceGender.FEMALE,
            quality = 450
        )
        val offlineMale = TtsVoiceOption(
            name = "en-us-male-local",
            displayName = "en-US • Male (Offline)",
            localeTag = "en-US",
            isNetworkRequired = false,
            inferredGender = VoiceGender.MALE,
            quality = 400
        )
        val all = listOf(onlineFemale, offlineFemaleLow, offlineFemaleHigh, offlineMale)

        assertNull(VoiceEngineUtils.selectBestVoiceOption(emptyList(), null, VoiceGender.FEMALE))
        assertEquals(
            "en-us-female-net",
            VoiceEngineUtils.selectBestVoiceOption(all, "en-us-female-net", VoiceGender.MALE)?.name
        )
        assertEquals(
            "en-us-female-local-high",
            VoiceEngineUtils.selectBestVoiceOption(all, null, VoiceGender.FEMALE)?.name
        )
        assertEquals(
            "en-us-male-local",
            VoiceEngineUtils.selectBestVoiceOption(all, "missing-voice", VoiceGender.MALE)?.name
        )
        assertEquals(
            "en-us-female-local-high",
            VoiceEngineUtils.selectBestVoiceOption(listOf(onlineFemale, offlineFemaleHigh), null, VoiceGender.MALE)?.name
        )
    }

    @Test
    fun `mapSpeechError returns localized honest messages for all critical error codes`() {
        val codes = listOf(
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_AUDIO,
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            SpeechRecognizer.ERROR_SERVER
        )

        listOf("bn", "en", "ar").forEach { lang ->
            codes.forEach { code ->
                val info = VoiceEngineUtils.mapSpeechError(code, lang)
                assertEquals(code, info.code)
                assertTrue("Empty message for code=$code lang=$lang", info.message.isNotBlank())
            }
        }

        val perm = VoiceEngineUtils.mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, "en")
        assertFalse(perm.isRetryable)
        assertFalse(perm.isUnavailable)

        val missingLang = VoiceEngineUtils.mapSpeechError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, "bn")
        assertTrue(missingLang.isUnavailable)
        assertFalse(missingLang.isRetryable)
        assertTrue(missingLang.message.contains("বাংলা"))

        val arabicNetwork = VoiceEngineUtils.mapSpeechError(SpeechRecognizer.ERROR_NETWORK, "ar")
        assertTrue(arabicNetwork.isRetryable)
        assertFalse(arabicNetwork.isUnavailable)
        assertTrue(arabicNetwork.message.contains("الشبكة"))
    }

    @Test
    fun `shouldIgnoreDuplicateTranscript blocks blank and cooldown duplicates only`() {
        assertTrue(VoiceEngineUtils.shouldIgnoreDuplicateTranscript("   ", "hello", 2_000L, 1_000L))
        assertTrue(VoiceEngineUtils.shouldIgnoreDuplicateTranscript("Hello ARIA", "hello aria", 2_000L, 1_000L))
        assertFalse(VoiceEngineUtils.shouldIgnoreDuplicateTranscript("Hello ARIA", "hello aria", 3_000L, 1_000L))
        assertFalse(VoiceEngineUtils.shouldIgnoreDuplicateTranscript("Open settings", "hello aria", 1_500L, 1_000L))
    }

    @Test
    fun `voice assistant manager lifecycle operations are safe under robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = VoiceAssistantManager(context)
        try {
            // Do not assume recognizer/TTS pack exists in headless JVM; verify safe honest queries
            val sttAvailable = manager.isSpeechRecognitionAvailable()
            assertNotNull(sttAvailable)
            assertFalse(manager.isLanguageVoiceInstalled("bn"))
            assertEquals(TtsLanguageStatus.UNKNOWN, manager.queryTtsStatus("en"))
            assertTrue(manager.getAvailableVoicesForLanguage("ar").isEmpty())
            val all = manager.queryAllLanguagesAvailability()
            assertEquals(setOf("bn", "en", "ar"), all.keys)

            manager.stopListening()
            manager.cancelListening()
            manager.stopSpeaking()
        } finally {
            manager.shutdown()
        }
    }

    @Test
    fun `aria command brain processes multilingual voice transcripts offline`() {
        val tasks = listOf(
            TaskEntity(id = "t1", title = "Fajr Prayer", scheduledEpochMs = 1_000L, completed = false)
        )

        val bn = AriaCommandBrain.processUserInput("আজকের কাজ কী?", tasks, "bn")
        assertTrue(bn is AriaLocalAction.DirectReply)
        assertTrue((bn as AriaLocalAction.DirectReply).responseText.contains("Fajr Prayer"))

        val en = AriaCommandBrain.processUserInput("today's tasks", tasks, "en")
        assertTrue(en is AriaLocalAction.DirectReply)
        assertTrue((en as AriaLocalAction.DirectReply).responseText.contains("Fajr Prayer"))

        val ar = AriaCommandBrain.processUserInput("مهام اليوم", tasks, "ar")
        assertTrue(ar is AriaLocalAction.DirectReply)
        assertTrue((ar as AriaLocalAction.DirectReply).responseText.contains("Fajr Prayer"))
    }
}
