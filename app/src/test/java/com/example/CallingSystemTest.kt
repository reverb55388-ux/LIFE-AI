package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AriaCommandBrain
import com.example.ai.AriaLocalAction
import com.example.calling.AndroidCallManager
import com.example.calling.CallCommandUtils
import com.example.calling.CallEngineState
import com.example.calling.CallHistoryEntry
import com.example.calling.CallHistoryStore
import com.example.calling.CallLaunchMethod
import com.example.calling.RichContactCandidate
import com.example.data.ContactsHelper
import com.example.ui.screens.aiCallingCopyForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CallingSystemTest {

    @Test
    fun `extractCallTarget parses Bengali English and Arabic voice commands`() {
        assertEquals("রহিম", CallCommandUtils.extractCallTarget("আরিয়া, রহিমকে ফোন করো।"))
        assertEquals("আমার বাবা", CallCommandUtils.extractCallTarget("আমার বাবাকে কল করো"))
        assertEquals("০১৭১২৩৪৫৬৭৮", CallCommandUtils.extractCallTarget("০১৭১২৩৪৫৬৭৮ নম্বরে কল করো"))

        assertEquals("Rahim", CallCommandUtils.extractCallTarget("ARIA, call Rahim."))
        assertEquals("my brother", CallCommandUtils.extractCallTarget("Call my brother"))
        assertEquals("+8801712345678", CallCommandUtils.extractCallTarget("Dial +8801712345678"))

        assertEquals("أحمد", CallCommandUtils.extractCallTarget("اتصل بأحمد."))
        assertEquals("أخي", CallCommandUtils.extractCallTarget("اتصل بأخي"))
        assertEquals("رحيم", CallCommandUtils.extractCallTarget("كلم رحيم"))
    }

    @Test
    fun `extractCallTarget rejects non-call commands and task prefixes`() {
        assertNull(CallCommandUtils.extractCallTarget("add task call mom"))
        assertNull(CallCommandUtils.extractCallTarget("save note call Rahim"))
        assertNull(CallCommandUtils.extractCallTarget("remind me to call brother"))
        assertNull(CallCommandUtils.extractCallTarget("today's tasks"))
        assertNull(CallCommandUtils.extractCallTarget("   "))
    }

    @Test
    fun `ariaCommandBrain routes bn en ar calling requests locally`() {
        val bn = AriaCommandBrain.processUserInput("আরিয়া, রহিমকে ফোন করো।", emptyList(), "bn")
        assertTrue(bn is AriaLocalAction.InitiateCallQuery)
        assertEquals("রহিম", (bn as AriaLocalAction.InitiateCallQuery).rawQuery)

        val en = AriaCommandBrain.processUserInput("ARIA, call Rahim.", emptyList(), "en")
        assertTrue(en is AriaLocalAction.InitiateCallQuery)
        assertEquals("Rahim", (en as AriaLocalAction.InitiateCallQuery).rawQuery)

        val ar = AriaCommandBrain.processUserInput("اتصل بأحمد.", emptyList(), "ar")
        assertTrue(ar is AriaLocalAction.InitiateCallQuery)
        assertEquals("أحمد", (ar as AriaLocalAction.InitiateCallQuery).rawQuery)
    }

    @Test
    fun `resolveRelationshipAlias expands Bengali English and Arabic family terms`() {
        val bnFather = CallCommandUtils.resolveRelationshipAlias("আমার বাবা")
        assertTrue(bnFather.contains("father"))
        assertTrue(bnFather.contains("আব্বু"))

        val enBrother = CallCommandUtils.resolveRelationshipAlias("my brother")
        assertTrue(enBrother.contains("ভাই"))
        assertTrue(enBrother.contains("أخي"))

        val arBrother = CallCommandUtils.resolveRelationshipAlias("أخي")
        assertTrue(arBrother.contains("brother"))
        assertTrue(arBrother.contains("ভাই"))
    }

    @Test
    fun `sanitizePhoneNumber converts Bengali and Arabic digits and validates lengths`() {
        assertEquals("+8801712345678", CallCommandUtils.sanitizePhoneNumber("+৮৮০১৭১২-৩৪৫৬৭৮"))
        assertEquals("01712345678", CallCommandUtils.sanitizePhoneNumber("٠١٧١٢ ٣٤٥٦٧٨"))
        assertEquals("+8801712345678", CallCommandUtils.sanitizePhoneNumber("  +880 (171) 234+5678 "))

        assertTrue(CallCommandUtils.isValidPhoneNumber("+8801712345678"))
        assertTrue(CallCommandUtils.isValidPhoneNumber("০১৭১২৩৪৫৬৭৮"))
        assertFalse(CallCommandUtils.isValidPhoneNumber("999"))
        assertFalse(CallCommandUtils.isValidPhoneNumber("123456"))
        assertFalse(CallCommandUtils.isValidPhoneNumber("1234567890123456"))

        assertTrue(CallCommandUtils.isValidEmergencyNumber("999"))
        assertTrue(CallCommandUtils.isValidEmergencyNumber("911"))
        assertTrue(CallCommandUtils.isValidEmergencyNumber("112"))
        assertFalse(CallCommandUtils.isValidEmergencyNumber("1"))
        assertFalse(CallCommandUtils.isValidEmergencyNumber("01712345678"))
    }

    @Test
    fun `detectRegionalEmergencyNumber returns verified ISO mappings only`() {
        assertEquals("999", CallCommandUtils.detectRegionalEmergencyNumber("BD"))
        assertEquals("999", CallCommandUtils.detectRegionalEmergencyNumber("bd"))
        assertEquals("911", CallCommandUtils.detectRegionalEmergencyNumber("US"))
        assertEquals("112", CallCommandUtils.detectRegionalEmergencyNumber("IN"))
        assertEquals("999", CallCommandUtils.detectRegionalEmergencyNumber("SA"))
        assertNull(CallCommandUtils.detectRegionalEmergencyNumber(null))
        assertNull(CallCommandUtils.detectRegionalEmergencyNumber(""))
        assertNull(CallCommandUtils.detectRegionalEmergencyNumber("ZZ"))
        assertNull(CallCommandUtils.detectRegionalEmergencyNumber("INVALID"))
    }

    @Test
    fun `needsUserDisambiguation flags duplicate names and multiple numbers`() {
        val one = listOf(RichContactCandidate("1", "Rahim", "+8801712345678", "Mobile"))
        val duplicates = listOf(
            RichContactCandidate("1", "Rahim", "+8801712345678", "Mobile"),
            RichContactCandidate("2", "Rahim", "+8801812345678", "Work")
        )
        val multiNum = listOf(
            RichContactCandidate("1", "Rahim", "+8801712345678", "Mobile"),
            RichContactCandidate("1", "Rahim", "+8801912345678", "Home")
        )

        assertFalse(CallCommandUtils.needsUserDisambiguation(emptyList()))
        assertFalse(CallCommandUtils.needsUserDisambiguation(one))
        assertTrue(CallCommandUtils.needsUserDisambiguation(duplicates))
        assertTrue(CallCommandUtils.needsUserDisambiguation(multiNum))
    }

    @Test
    fun `callHistoryStore persists loads clears and handles malformed json safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CallHistoryStore.clear(context)
        assertTrue(CallHistoryStore.load(context).isEmpty())

        val afterAppend = CallHistoryStore.append(
            context = context,
            contactName = "Rahim",
            phoneNumber = "+8801712345678",
            status = CallEngineState.DIALING.name,
            method = CallLaunchMethod.ACTION_DIAL.label,
            simLabel = "SIM 1",
            note = "Test entry",
            timestampMs = 1_700_000_000_000L
        )
        assertEquals(1, afterAppend.size)

        val reloaded = CallHistoryStore.load(context)
        assertEquals(1, reloaded.size)
        assertEquals("Rahim", reloaded[0].contactName)
        assertEquals("+8801712345678", reloaded[0].phoneNumber)
        assertEquals("SIM 1", reloaded[0].simLabel)

        val serialized = CallHistoryStore.serialize(reloaded)
        val parsed = CallHistoryStore.deserialize(serialized)
        assertEquals(1, parsed.size)
        assertEquals("Test entry", parsed[0].note)

        assertTrue(CallHistoryStore.deserialize("").isEmpty())
        assertTrue(CallHistoryStore.deserialize("{not valid json").isEmpty())
        assertTrue(CallHistoryStore.deserialize("""[{"contactName":"NoNumber"}]""").isEmpty())

        CallHistoryStore.clear(context)
        assertTrue(CallHistoryStore.load(context).isEmpty())
    }

    @Test
    fun `androidCallManager rejects invalid numbers safely and falls back to ACTION_DIAL`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(AndroidCallManager.hasCallPhonePermission(context))
        assertFalse(AndroidCallManager.isDefaultDialer(context))
        assertTrue(AndroidCallManager.getAvailableSimOptions(context).isEmpty())

        val invalid = AndroidCallManager.initiateConfirmedCall(context, "abc-12")
        assertFalse(invalid.launched)
        assertEquals(CallEngineState.FAILED, invalid.resultingState)

        val valid = AndroidCallManager.initiateConfirmedCall(context, "+8801712345678")
        assertTrue(valid.launched)
        assertEquals(CallLaunchMethod.ACTION_DIAL, valid.method)
        assertEquals(CallEngineState.DIALING, valid.resultingState)

        val app = context as android.app.Application
        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_DIAL, started.action)
        assertEquals("tel:+8801712345678", started.dataString)
    }

    @Test
    fun `openEmergencyDialer always uses ACTION_DIAL and handles unknown region`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context as android.app.Application

        val known = AndroidCallManager.openEmergencyDialer(context, "999")
        assertTrue(known.launched)
        assertEquals(CallLaunchMethod.EMERGENCY_DIALER, known.method)
        val knownIntent = shadowOf(app).nextStartedActivity
        assertNotNull(knownIntent)
        assertEquals(Intent.ACTION_DIAL, knownIntent.action)
        assertEquals("tel:999", knownIntent.dataString)

        val unknown = AndroidCallManager.openEmergencyDialer(context, null)
        assertTrue(unknown.launched)
        assertEquals(CallLaunchMethod.EMERGENCY_DIALER, unknown.method)
        val unknownIntent = shadowOf(app).nextStartedActivity
        assertNotNull(unknownIntent)
        assertEquals(Intent.ACTION_DIAL, unknownIntent.action)
        assertNull(unknownIntent.dataString)
    }

    @Test
    fun `contactsHelper returns empty safely when READ_CONTACTS is not granted`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(ContactsHelper.hasContactsPermission(context))
        assertTrue(ContactsHelper.searchContactsLocal(context, "Rahim").isEmpty())
        assertTrue(ContactsHelper.findContactsByName(context, "Rahim").isEmpty())
    }

    @Test
    fun `aiCallingCopyForLanguage supplies non-blank labels for all 9 states across bn en ar`() {
        listOf("bn", "en", "ar").forEach { lang ->
            val copy = aiCallingCopyForLanguage(lang)
            assertTrue(copy.title.isNotBlank())
            assertTrue(copy.confirmCallButton.isNotBlank())
            assertTrue(copy.cancelButton.isNotBlank())
            assertTrue(copy.privacyFooter.isNotBlank())
            CallEngineState.entries.forEach { state ->
                assertTrue("Blank label for $lang / $state", copy.stateLabel(state).isNotBlank())
            }
        }
    }
}
