package com.example.calling

import android.telecom.PhoneAccountHandle
import java.util.Locale

/**
 * Honest runtime states for the Phase 08 AI-assisted calling flow.
 * RINGING and ACTIVE are reserved strictly for scenarios with reliable Telecom/InCallService
 * evidence; ordinary third-party apps transition honestly from DIALING after handing off
 * to Android's Telephony/Dialer stack.
 */
enum class CallEngineState {
    IDLE,
    CONTACT_SEARCHING,
    AWAITING_CONFIRMATION,
    DIALING,
    RINGING,
    ACTIVE,
    ENDED,
    FAILED,
    CANCELLED
}

enum class CallLaunchMethod(val label: String) {
    ACTION_CALL("Direct Call (ACTION_CALL)"),
    ACTION_DIAL("System Dialer (ACTION_DIAL)"),
    EMERGENCY_DIALER("Emergency Dialer (ACTION_DIAL)")
}

data class RichContactCandidate(
    val contactId: String,
    val displayName: String,
    val phoneNumber: String,
    val numberTypeLabel: String = "Phone",
    val photoUri: String? = null
)

data class SimSlotOption(
    val id: String,
    val label: String,
    val handle: PhoneAccountHandle? = null
)

data class CallHistoryEntry(
    val id: String,
    val contactName: String,
    val phoneNumber: String,
    val timestampMs: Long,
    val status: String,
    val method: String,
    val simLabel: String? = null,
    val note: String? = null
)

data class CallLaunchResult(
    val launched: Boolean,
    val method: CallLaunchMethod,
    val resultingState: CallEngineState,
    val message: String
)

data class CallUiState(
    val state: CallEngineState = CallEngineState.IDLE,
    val query: String = "",
    val candidates: List<RichContactCandidate> = emptyList(),
    val selectedCandidate: RichContactCandidate? = null,
    val availableSims: List<SimSlotOption> = emptyList(),
    val selectedSim: SimSlotOption? = null,
    val statusNotice: String? = null,
    val errorMessage: String? = null,
    val lastLaunchMethod: CallLaunchMethod? = null,
    val contactsPermissionGranted: Boolean = false,
    val callPhonePermissionGranted: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val regionalEmergencyNumber: String? = null,
    val countryIso: String? = null,
    val callHistory: List<CallHistoryEntry> = emptyList()
)

object CallCommandUtils {

    private val BENGALI_DIGITS = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val ARABIC_DIGITS = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    private val RELATIONSHIP_ALIASES: Map<String, List<String>> = mapOf(
        "father" to listOf("বাবা", "আব্বু", "আব্বা", "father", "dad", "papa", "baba", "abbu", "أبي", "ابي", "والدي"),
        "mother" to listOf("মা", "আম্মু", "আম্মা", "mother", "mom", "mama", "ma", "ammu", "أمي", "امي", "والدتي"),
        "brother" to listOf("ভাই", "ভাইয়া", "দাদা", "brother", "bhai", "bro", "أخي", "اخي", "أخ", "اخ"),
        "sister" to listOf("বোন", "আপু", "দিদি", "sister", "apu", "sis", "أختي", "اختي", "أخت", "اخت"),
        "wife" to listOf("স্ত্রী", "বউ", "wife", "زوجتي"),
        "husband" to listOf("স্বামী", "husband", "زوجي"),
        "boss" to listOf("বস", "স্যার", "boss", "manager", "مديري")
    )

    // Verified national emergency numbers keyed strictly by ISO 3166-1 alpha-2 country code.
    // Returns null for unknown/unlisted countries rather than guessing.
    private val EMERGENCY_NUMBERS_BY_ISO: Map<String, String> = mapOf(
        "BD" to "999",
        "IN" to "112",
        "PK" to "15",
        "US" to "911",
        "CA" to "911",
        "GB" to "999",
        "AU" to "000",
        "SA" to "999",
        "AE" to "999",
        "QA" to "999",
        "KW" to "112",
        "DE" to "112",
        "FR" to "112",
        "ES" to "112",
        "IT" to "112",
        "NL" to "112",
        "MY" to "999",
        "SG" to "999"
    )

    /**
     * Converts Bengali/Arabic-Indic numerals to ASCII and strips formatting symbols while
     * preserving an optional leading '+'.
     */
    fun sanitizePhoneNumber(raw: String): String {
        val ascii = buildString {
            raw.trim().forEach { ch ->
                append(BENGALI_DIGITS[ch] ?: ARABIC_DIGITS[ch] ?: ch)
            }
        }
        val cleaned = ascii.replace(Regex("[^+0-9]"), "")
        return if (cleaned.startsWith("+")) {
            "+" + cleaned.drop(1).replace("+", "")
        } else {
            cleaned.replace("+", "")
        }
    }

    /**
     * Returns true for normal callable phone numbers (7–15 digits, optional leading '+').
     */
    fun isValidPhoneNumber(raw: String): Boolean {
        val sanitized = sanitizePhoneNumber(raw)
        val digitsOnly = sanitized.removePrefix("+")
        return digitsOnly.length in 7..15 && digitsOnly.all { it.isDigit() }
    }

    /**
     * Validates a short emergency number (2–5 digits) strictly for emergency dialing intents.
     */
    fun isValidEmergencyNumber(raw: String): Boolean {
        val digits = sanitizePhoneNumber(raw).removePrefix("+")
        return digits.length in 2..5 && digits.all { it.isDigit() }
    }

    /**
     * Returns the reliably mapped regional emergency number for [countryIso], or null if unknown.
     */
    fun detectRegionalEmergencyNumber(countryIso: String?): String? {
        val code = countryIso?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (code.length != 2) return null
        return EMERGENCY_NUMBERS_BY_ISO[code]
    }

    /**
     * Expands a relationship alias (e.g. "আমার বাবা", "my brother", "أخي") into local search terms.
     */
    fun resolveRelationshipAlias(rawQuery: String): List<String> {
        val clean = rawQuery
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("""^(my|আমার|আমাদের)\s+"""), "")
            .trim()
        if (clean.isEmpty()) return emptyList()

        RELATIONSHIP_ALIASES.values.forEach { synonyms ->
            if (synonyms.any { syn -> clean == syn.lowercase(Locale.ROOT) || clean.contains(syn.lowercase(Locale.ROOT)) }) {
                return (listOf(clean) + synonyms).distinct()
            }
        }
        return listOf(clean)
    }

    /**
     * Extracts the intended contact name/number from a Bengali, English, or Arabic voice/text
     * call command. Returns null when the input is not a calling command.
     */
    fun extractCallTarget(input: String): String? {
        val trimmed = input.trim()
            .replace(Regex("""^(?:aria|hey aria|ok aria|আরিয়া|আরিয়া|হে আরিয়া|آريا|أريا)[,\s।:!-]+""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (trimmed.isEmpty()) return null

        // Reject reminder/task commands that merely contain "call"
        val lower = trimmed.lowercase(Locale.ROOT)
        if (listOf("add task", "create task", "remind me", "save note", "নতুন কাজ", "নোট:").any { lower.startsWith(it) }) {
            return null
        }

        // 1. Bengali patterns: "রহিমকে ফোন করো", "আমার বাবাকে কল দাও", "০১৭১২৩৪৫৬৭৮ নম্বরে কল করো"
        val bnRegexes = listOf(
            Regex("""^(.+?)\s*(?:কে|এর|এ)\s+(?:একটা\s+|একটু\s+)?(?:ফোন|কল)\s*(?:করো|কর|করুন|দাও|দিন|লাগাও)?[।!?\s]*$"""),
            Regex("""^(.+?)\s+নম্বরে\s+(?:ফোন|কল)\s*(?:করো|কর|করুন|দাও|দিন)?[।!?\s]*$"""),
            Regex("""^(?:ফোন|কল)\s+(?:করো|কর|করুন|দাও|দিন)\s+(.+?)[।!?\s]*$""")
        )
        for (rx in bnRegexes) {
            val match = rx.find(trimmed)
            if (match != null) {
                val target = cleanExtractedTarget(match.groupValues[1])
                if (target.isNotEmpty()) return target
            }
        }

        // 2. Arabic patterns: "اتصل بأحمد", "اتصل بـ أخي", "كلم رحيم", "اتصال برحيم"
        val arRegexes = listOf(
            Regex("""^(?:اتصل|اتصال)\s+(?:بـ\s*|على\s*|ب)(.+?)[؟!.\s]*$"""),
            Regex("""^(?:كلم|هاتف)\s+(.+?)[؟!.\s]*$""")
        )
        for (rx in arRegexes) {
            val match = rx.find(trimmed)
            if (match != null) {
                val target = cleanExtractedTarget(match.groupValues[1])
                if (target.isNotEmpty()) return target
            }
        }

        // 3. English patterns: "Call Rahim", "Call my brother", "Dial +8801712345678", "Phone Mom"
        val enRegexes = listOf(
            Regex("""(?i)^(?:please\s+)?(?:call|dial|phone|ring)\s+(?:to\s+)?(.+?)[.!?,\s]*$"""),
            Regex("""(?i)^make\s+a\s+call\s+to\s+(.+?)[.!?,\s]*$""")
        )
        for (rx in enRegexes) {
            val match = rx.find(trimmed)
            if (match != null) {
                val target = cleanExtractedTarget(match.groupValues[1])
                if (target.isNotEmpty()) return target
            }
        }

        return null
    }

    private fun cleanExtractedTarget(raw: String): String =
        raw.trim()
            .replace(Regex("""^(?:now|please|একটু|এখন|من فضلك)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:now|please|এখন|এক্ষুনি|الآن)$""", RegexOption.IGNORE_CASE), "")
            .trim()

    /**
     * Checks whether all candidates belong to distinct people (ambiguous duplicate names)
     * or multiple phone numbers for the same contact.
     */
    fun needsUserDisambiguation(candidates: List<RichContactCandidate>): Boolean =
        candidates.size > 1
}
