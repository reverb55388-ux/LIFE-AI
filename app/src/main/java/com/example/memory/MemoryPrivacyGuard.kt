package com.example.memory

/**
 * Privacy-first scanner guarding personal memory writes and outbound prompt context.
 *
 * - HARD BLOCKS credentials, passwords, OTPs, API tokens, private keys, card numbers, and CVV.
 * - FLAGS sensitive personal details (health, IDs, financial accounts, addresses, phone/email)
 *   so the UI requires explicit user sensitive-data authorization before persisting.
 */
object MemoryPrivacyGuard {

    private val PASSWORD_REGEX = Regex(
        """(?i)\b(password|passwd|passcode|pwd|secret\s*code)\b|পাসওয়ার্ড|পাসওয়ার্ড|كلمة\s*(المرور|السر)"""
    )
    private val OTP_REGEX = Regex(
        """(?i)\b(otp|2fa|one[\s-]?time[\s-]?password|verification\s*code|auth\s*code|pin\s*code|atm\s*pin|cvv|cvc)\b|ওটিপি|পিন\s*কোড|যাচাইকরণ\s*কোড|رمز\s*التحقق|رمز\s*المرور"""
    )
    private val API_KEY_REGEX = Regex(
        """(?i)(AIza[0-9A-Za-z\-_]{20,}|sk-[0-9A-Za-z]{16,}|ghp_[0-9A-Za-z]{20,}|BEGIN\s+(RSA\s+|EC\s+|OPENSSH\s+)?PRIVATE\s+KEY|api[_\s-]?key\s*[:=]\s*\S+|bearer\s+[0-9A-Za-z._\-]{16,})"""
    )
    private val BANK_SECRET_REGEX = Regex(
        """(?i)\b(iban|routing\s*number|swift\s*code|bank\s*account\s*number|bkash\s*pin|nagad\s*pin|rocket\s*pin)\b|বিকাশ\s*পিন|নগদ\s*পিন|ব্যাংক\s*অ্যাকাউন্ট\s*নম্বর|رقم\s*الحساب\s*البنكي"""
    )
    private val CARD_CANDIDATE_REGEX = Regex("""\b(?:\d[ -]*?){13,19}\b""")

    private val SENSITIVE_HEALTH_REGEX = Regex(
        """(?i)\b(diagnosis|disease|diabetes|cancer|blood\s*group|medication|medicine|allergy|mental\s*health|hospital|doctor|prescription)\b|রোগ|ডায়াবেটিস|ওষুধ|রক্তের\s*গ্রুপ|অ্যালার্জি|চিকিৎসা|مرض|دواء|تشخيص|فصيلة\s*الدم"""
    )
    private val SENSITIVE_ID_REGEX = Regex(
        """(?i)\b(passport|national\s*id|nid|ssn|social\s*security|driving\s*licen[cs]e|birth\s*certificate)\b|পাসপোর্ট|জাতীয়\s*পরিচয়পত্র|এনআইডি|جواز\s*السفر|رقم\s*الهوية"""
    )
    private val SENSITIVE_CONTACT_REGEX = Regex(
        """(?i)(\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b|\+?\d[\d\s\-()]{8,15}\d|\bhome\s*address\b|বাসার\s*ঠিকানা|عنوان\s*المنزل)"""
    )
    private val SENSITIVE_FINANCE_REGEX = Regex(
        """(?i)\b(salary|income|debt|loan|tax\s*id|tin\s*number)\b|বেতন|আয়|ঋণ|ট্যাক্স|راتب|دخل|دين"""
    )

    fun inspect(title: String, content: String): MemoryPrivacyCheckResult {
        val combined = "$title\n$content"
        if (combined.isBlank()) {
            return MemoryPrivacyCheckResult(
                allowed = false,
                blockedReason = "Memory content cannot be empty."
            )
        }

        if (API_KEY_REGEX.containsMatchIn(combined)) {
            return MemoryPrivacyCheckResult(
                allowed = false,
                isSensitive = true,
                blockedReason = "API keys, access tokens, and private keys cannot be stored in Personal Memory."
            )
        }
        if (PASSWORD_REGEX.containsMatchIn(combined)) {
            return MemoryPrivacyCheckResult(
                allowed = false,
                isSensitive = true,
                blockedReason = "Passwords and passcodes are blocked from Personal Memory for your safety."
            )
        }
        if (OTP_REGEX.containsMatchIn(combined)) {
            return MemoryPrivacyCheckResult(
                allowed = false,
                isSensitive = true,
                blockedReason = "OTP, 2FA, PIN, and CVV codes cannot be stored in Personal Memory."
            )
        }
        if (BANK_SECRET_REGEX.containsMatchIn(combined) || containsLuhnCardNumber(combined)) {
            return MemoryPrivacyCheckResult(
                allowed = false,
                isSensitive = true,
                blockedReason = "Payment card numbers and banking secrets are blocked from Personal Memory."
            )
        }

        val sensitiveTags = mutableListOf<String>()
        if (SENSITIVE_HEALTH_REGEX.containsMatchIn(combined)) sensitiveTags += "Health"
        if (SENSITIVE_ID_REGEX.containsMatchIn(combined)) sensitiveTags += "Government ID"
        if (SENSITIVE_CONTACT_REGEX.containsMatchIn(combined)) sensitiveTags += "Address/Contact"
        if (SENSITIVE_FINANCE_REGEX.containsMatchIn(combined)) sensitiveTags += "Financial"

        return MemoryPrivacyCheckResult(
            allowed = true,
            isSensitive = sensitiveTags.isNotEmpty(),
            sensitiveTags = sensitiveTags
        )
    }

    /**
     * Redacts any accidentally present token/key/card-like substring before sending
     * memory snippets to a cloud AI provider.
     */
    fun sanitizeForCloudPrompt(raw: String): String =
        raw
            .replace(API_KEY_REGEX, "[REDACTED_KEY]")
            .replace(CARD_CANDIDATE_REGEX) { m ->
                val digits = m.value.filter { it.isDigit() }
                if (digits.length in 13..19 && passesLuhn(digits)) "[REDACTED_CARD]" else m.value
            }

    private fun containsLuhnCardNumber(text: String): Boolean =
        CARD_CANDIDATE_REGEX.findAll(text).any { match ->
            val digits = match.value.filter { it.isDigit() }
            digits.length in 13..19 && passesLuhn(digits)
        }

    internal fun passesLuhn(digits: String): Boolean {
        if (digits.isEmpty() || !digits.all { it.isDigit() }) return false
        var sum = 0
        var doubleNext = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (doubleNext) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleNext = !doubleNext
        }
        return sum % 10 == 0
    }
}
