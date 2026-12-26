package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.reminder.AriaVoiceService
import com.example.reminder.WakeWordController
import com.example.reminder.WakeWordMatcher
import com.example.reminder.WakeWordPreferences
import com.example.reminder.WakeWordState
import com.example.ui.screens.wakeWordCopyForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WakeWordEngineTest {

    @Before
    fun resetController() {
        WakeWordController.update {
            it.copy(
                state = WakeWordState.DISABLED,
                wakeWordEnabled = false,
                backgroundListeningEnabled = false,
                micPermissionGranted = false,
                serviceRunning = false,
                lastError = null,
                detectionCount = 0,
                lastDetectedPhrase = ""
            )
        }
    }

    @Test
    fun `matchesWakePhrase recognizes Bengali pronunciation variants and wake response constant`() {
        assertEquals("জি, বলুন। আমি শুনছি।", WakeWordMatcher.WAKE_RESPONSE_BN)
        assertTrue(WakeWordMatcher.matchesWakePhrase("আরিয়া!"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("আরিয়া"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("হে আরিয়া"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("হ্যালো আরিয়া, আজকের কাজ কী?"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("শোনো আরিয়া!"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("আরিআ"))
    }

    @Test
    fun `matchesWakePhrase recognizes English and Arabic wake variants`() {
        assertTrue(WakeWordMatcher.matchesWakePhrase("ARIA"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("Hey Aria!"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("ok ariya what is next"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("آريا"))
        assertTrue(WakeWordMatcher.matchesWakePhrase("يا أريا"))
    }

    @Test
    fun `matchesWakePhrase rejects common false positives and unrelated speech`() {
        assertFalse(WakeWordMatcher.matchesWakePhrase(""))
        assertFalse(WakeWordMatcher.matchesWakePhrase("   "))
        assertFalse(WakeWordMatcher.matchesWakePhrase("area"))
        assertFalse(WakeWordMatcher.matchesWakePhrase("this area is noisy"))
        assertFalse(WakeWordMatcher.matchesWakePhrase("malaria prevention"))
        assertFalse(WakeWordMatcher.matchesWakePhrase("various scenario"))
        assertFalse(WakeWordMatcher.matchesWakePhrase("maria went home"))
        assertFalse(WakeWordMatcher.matchesWakePhrase("আজকে বৃষ্টি হতে পারে"))
    }

    @Test
    fun `computeVadThreshold and normalizePcmAmplitude clamp and order monotonically`() {
        val lowSens = WakeWordMatcher.computeVadThreshold(0.1f)
        val defaultSens = WakeWordMatcher.computeVadThreshold(0.55f)
        val highSens = WakeWordMatcher.computeVadThreshold(1.0f)

        assertTrue(lowSens > defaultSens)
        assertTrue(defaultSens > highSens)
        assertEquals(defaultSens, WakeWordMatcher.computeVadThreshold(Float.NaN))
        assertEquals(lowSens, WakeWordMatcher.computeVadThreshold(-5f))
        assertEquals(highSens, WakeWordMatcher.computeVadThreshold(9f))

        assertEquals(0f, WakeWordMatcher.normalizePcmAmplitude(-10), 0.001f)
        assertEquals(0f, WakeWordMatcher.normalizePcmAmplitude(0), 0.001f)
        assertEquals(0.5f, WakeWordMatcher.normalizePcmAmplitude(2_000), 0.001f)
        assertEquals(1f, WakeWordMatcher.normalizePcmAmplitude(10_000), 0.001f)
    }

    @Test
    fun `isCooldownActive blocks duplicate wake triggers within window`() {
        assertFalse(WakeWordMatcher.isCooldownActive(nowMs = 10_000L, lastActivationMs = 0L))
        assertTrue(WakeWordMatcher.isCooldownActive(nowMs = 12_000L, lastActivationMs = 10_000L, cooldownMs = 6_000L))
        assertFalse(WakeWordMatcher.isCooldownActive(nowMs = 16_500L, lastActivationMs = 10_000L, cooldownMs = 6_000L))
    }

    @Test
    fun `resolveHonestState never reports LISTENING without running service and mic permission`() {
        assertEquals(
            WakeWordState.PERMISSION_REQUIRED,
            WakeWordMatcher.resolveHonestState(
                wakeWordEnabled = true,
                backgroundListeningEnabled = true,
                micPermissionGranted = false,
                serviceRunning = true
            )
        )
        assertEquals(
            WakeWordState.DISABLED,
            WakeWordMatcher.resolveHonestState(
                wakeWordEnabled = true,
                backgroundListeningEnabled = true,
                micPermissionGranted = true,
                serviceRunning = false
            )
        )
        assertEquals(
            WakeWordState.ERROR,
            WakeWordMatcher.resolveHonestState(
                wakeWordEnabled = true,
                backgroundListeningEnabled = true,
                micPermissionGranted = true,
                serviceRunning = false,
                hasError = true
            )
        )
        assertEquals(
            WakeWordState.STARTING,
            WakeWordMatcher.resolveHonestState(
                wakeWordEnabled = true,
                backgroundListeningEnabled = true,
                micPermissionGranted = true,
                serviceRunning = false,
                activeTransientState = WakeWordState.STARTING
            )
        )
        assertEquals(
            WakeWordState.LISTENING,
            WakeWordMatcher.resolveHonestState(
                wakeWordEnabled = true,
                backgroundListeningEnabled = true,
                micPermissionGranted = true,
                serviceRunning = true
            )
        )
    }

    @Test
    fun `wake word preferences default to opt-in false and persist updates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WakeWordPreferences.setWakeWordEnabled(context, false)
        WakeWordPreferences.setBackgroundListeningEnabled(context, false)
        assertFalse(WakeWordPreferences.isWakeWordEnabled(context))
        assertFalse(WakeWordPreferences.isBackgroundListeningEnabled(context))

        WakeWordPreferences.setWakeWordEnabled(context, true)
        WakeWordPreferences.setBackgroundListeningEnabled(context, true)
        WakeWordPreferences.setSensitivity(context, 1.5f) // should clamp to 1.0f
        WakeWordPreferences.setLastActivationMs(context, 123_456L)

        assertTrue(WakeWordPreferences.isWakeWordEnabled(context))
        assertTrue(WakeWordPreferences.isBackgroundListeningEnabled(context))
        assertEquals(1.0f, WakeWordPreferences.getSensitivity(context), 0.001f)
        assertEquals(123_456L, WakeWordPreferences.getLastActivationMs(context))
    }

    @Test
    fun `wake word controller transitions cleanly through detection and turn handoff`() {
        WakeWordController.markStarting(
            wakeWordEnabled = true,
            backgroundListeningEnabled = true,
            sensitivity = 0.6f,
            micGranted = true
        )
        assertEquals(WakeWordState.STARTING, WakeWordController.state.value.state)

        WakeWordController.markListening(0.6f)
        assertEquals(WakeWordState.LISTENING, WakeWordController.state.value.state)
        assertTrue(WakeWordController.state.value.serviceRunning)

        WakeWordController.markWakeWordDetected("আরিয়া!", 50_000L)
        assertEquals(WakeWordState.WAKE_WORD_DETECTED, WakeWordController.state.value.state)
        assertEquals(1, WakeWordController.state.value.detectionCount)
        assertEquals("আরিয়া!", WakeWordController.state.value.lastDetectedPhrase)

        WakeWordController.markTransient(WakeWordState.PROCESSING)
        assertEquals(WakeWordState.PROCESSING, WakeWordController.state.value.state)

        WakeWordController.markTransient(WakeWordState.SPEAKING)
        assertEquals(WakeWordState.SPEAKING, WakeWordController.state.value.state)

        WakeWordController.restoreSteadyState()
        assertEquals(WakeWordState.LISTENING, WakeWordController.state.value.state)

        WakeWordController.markStopped(clearError = true)
        assertEquals(WakeWordState.DISABLED, WakeWordController.state.value.state)
        assertFalse(WakeWordController.state.value.serviceRunning)
    }

    @Test
    fun `wake word copy provides non-blank labels for all 8 states in bn en ar`() {
        listOf("bn", "en", "ar").forEach { lang ->
            val wc = wakeWordCopyForLanguage(lang)
            WakeWordState.entries.forEach { st ->
                assertTrue("Empty label for $lang / $st", wc.stateLabel(st).isNotBlank())
            }
        }
    }

    @Test
    fun `aria voice service stops safely on ACTION_STOP and missing mic permission`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildService(AriaVoiceService::class.java).create()
        val service = controller.get()

        WakeWordPreferences.setWakeWordEnabled(context, true)
        WakeWordPreferences.setBackgroundListeningEnabled(context, true)

        // Without RECORD_AUDIO granted in Robolectric sandbox, starting service must mark PERMISSION_REQUIRED
        service.onStartCommand(Intent(context, AriaVoiceService::class.java), 0, 1)
        assertEquals(WakeWordState.PERMISSION_REQUIRED, WakeWordController.state.value.state)
        assertFalse(WakeWordController.state.value.serviceRunning)

        // Explicit ACTION_STOP disables background listening cleanly
        service.onStartCommand(
            Intent(context, AriaVoiceService::class.java).apply { action = AriaVoiceService.ACTION_STOP },
            0,
            2
        )
        assertEquals(WakeWordState.DISABLED, WakeWordController.state.value.state)
        assertFalse(WakeWordPreferences.isBackgroundListeningEnabled(context))

        controller.destroy()
    }
}
