package com.example.reminder

import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.data.AppLanguage
import com.example.data.VoiceGender
import java.util.Locale

/**
 * Genuine runtime state of the Phase 06 user-initiated Voice Assistant Engine.
 * Never driven by simulated microphone activity.
 */
enum class VoiceEngineState {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR,
    UNAVAILABLE
}

/**
 * Honest installation status reported by Android TextToSpeech for a language locale.
 */
enum class TtsLanguageStatus {
    INSTALLED,
    MISSING_DATA,
    NOT_SUPPORTED,
    UNKNOWN
}

data class TtsVoiceOption(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val isNetworkRequired: Boolean,
    val inferredGender: VoiceGender?,
    val quality: Int
)

data class VoiceLanguageAvailability(
    val language: AppLanguage,
    val sttServiceAvailable: Boolean,
    val ttsStatus: TtsLanguageStatus,
    val voices: List<TtsVoiceOption>
) {
    val hasOfflineVoice: Boolean get() = voices.any { !it.isNetworkRequired }
    val hasMaleVoice: Boolean get() = voices.any { it.inferredGender == VoiceGender.MALE }
    val hasFemaleVoice: Boolean get() = voices.any { it.inferredGender == VoiceGender.FEMALE }
}

data class SpeechErrorInfo(
    val code: Int,
    val message: String,
    val isUnavailable: Boolean,
    val isRetryable: Boolean
)

/**
 * Complete UI state observed by the dedicated VoiceAssistantScreen.
 */
data class VoiceSessionUiState(
    val engineState: VoiceEngineState = VoiceEngineState.IDLE,
    val partialTranscript: String = "",
    val finalTranscript: String = "",
    val assistantReply: String = "",
    val rmsLevel: Float = 0f,
    val rmsHistory: List<Float> = List(28) { 0f },
    val errorMessage: String? = null,
    val errorRetryable: Boolean = false,
    val sttServiceAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val ttsAvailability: Map<String, VoiceLanguageAvailability> = emptyMap(),
    val selectedVoiceName: String? = null,
    val continuousTurnEnabled: Boolean = false,
    val isRequestInFlight: Boolean = false,
    val lastTurnRequestId: Long = 0L
)

object VoiceEngineUtils {
    private val MALE_HINTS = listOf("male", "-m-", "bnm", "arm", "enm", "david", "daniel", "guy", "rishi", "tarek", "omar")
    private val FEMALE_HINTS = listOf("female", "-f-", "bnf", "arf", "enf", "aria", "samantha", "zira", "heera", "salma", "hoda")

    /**
     * Normalizes Android SpeechRecognizer `onRmsChanged(rmsdB)` into [0f, 1f].
     * Typical quiet ambient dB is around -2..2 dB; loud speech reaches ~10..12 dB.
     */
    fun normalizeRmsDb(rmsdB: Float): Float {
        if (rmsdB.isNaN() || rmsdB.isInfinite()) return 0f
        return ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
    }

    /**
     * Maps Android TTS `isLanguageAvailable` return codes to honest enum values.
     */
    fun mapTtsAvailability(code: Int): TtsLanguageStatus = when {
        code >= TextToSpeech.LANG_AVAILABLE -> TtsLanguageStatus.INSTALLED
        code == TextToSpeech.LANG_MISSING_DATA -> TtsLanguageStatus.MISSING_DATA
        code == TextToSpeech.LANG_NOT_SUPPORTED -> TtsLanguageStatus.NOT_SUPPORTED
        else -> TtsLanguageStatus.UNKNOWN
    }

    /**
     * Infers likely gender strictly from common engine voice name tokens.
     * Returns null when the device voice name does not expose gender reliably.
     */
    fun inferVoiceGender(voiceName: String): VoiceGender? {
        val lower = voiceName.lowercase(Locale.ROOT)
        return when {
            MALE_HINTS.any { lower.contains(it) } && FEMALE_HINTS.none { lower.contains(it) } -> VoiceGender.MALE
            FEMALE_HINTS.any { lower.contains(it) } -> VoiceGender.FEMALE
            else -> null
        }
    }

    /**
     * Builds a clean user-facing label for a device-installed TTS voice.
     */
    fun formatVoiceLabel(name: String, localeTag: String, isNetworkRequired: Boolean): String {
        val genderSuffix = when (inferVoiceGender(name)) {
            VoiceGender.MALE -> "Male"
            VoiceGender.FEMALE -> "Female"
            null -> "System"
        }
        val modeSuffix = if (isNetworkRequired) "Online" else "Offline"
        val shortCode = name.substringAfterLast("-").take(12).ifBlank { localeTag }
        return "$localeTag • $genderSuffix ($modeSuffix) [$shortCode]"
    }

    /**
     * Selects the best matching voice from a device-provided list without ever returning
     * a voice for a different language.
     */
    fun selectBestVoiceOption(
        voices: List<TtsVoiceOption>,
        preferredVoiceName: String?,
        preferredGender: VoiceGender
    ): TtsVoiceOption? {
        if (voices.isEmpty()) return null
        if (!preferredVoiceName.isNullOrBlank()) {
            voices.firstOrNull { it.name == preferredVoiceName }?.let { return it }
        }
        return voices
            .filter { it.inferredGender == preferredGender }
            .sortedWith(compareBy<TtsVoiceOption> { it.isNetworkRequired }.thenByDescending { it.quality })
            .firstOrNull()
            ?: voices
                .sortedWith(compareBy<TtsVoiceOption> { it.isNetworkRequired }.thenByDescending { it.quality })
                .firstOrNull()
    }

    /**
     * Maps Android SpeechRecognizer error codes to localized, honest messages.
     */
    fun mapSpeechError(errorCode: Int, languageCode: String): SpeechErrorInfo {
        val lang = AppLanguage.safeParse(languageCode)
        return when (errorCode) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "মাইক্রোফোন অনুমতি দেওয়া হয়নি। ভয়েস ব্যবহার করতে অনুগ্রহ করে অনুমতি দিন।"
                    AppLanguage.ARABIC -> "لم يتم منح إذن الميكروفون. يرجى السماح بالوصول لاستخدام الصوت."
                    AppLanguage.ENGLISH -> "Microphone permission is required to listen. Please grant RECORD_AUDIO access."
                },
                isUnavailable = false,
                isRetryable = false
            )
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "নেটওয়ার্ক সংযোগ সমস্যা। ইন্টারনেট পরীক্ষা করুন অথবা টেক্সট লিখে জিজ্ঞাসা করুন।"
                    AppLanguage.ARABIC -> "مشكلة في الاتصال بالشبكة. تحقق من الإنترنت أو استخدم الكتابة."
                    AppLanguage.ENGLISH -> "Network error during speech recognition. Check your connection or type instead."
                },
                isUnavailable = false,
                isRetryable = true
            )
            SpeechRecognizer.ERROR_AUDIO -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "অডিও গ্রহণে সমস্যা হয়েছে। অন্য কোনো অ্যাপ মাইক্রোফোন ব্যবহার করছে কি না দেখুন।"
                    AppLanguage.ARABIC -> "حدث خطأ في تسجيل الصوت. تأكد من عدم استخدام الميكروفون من تطبيق آخر."
                    AppLanguage.ENGLISH -> "Audio capture error. Check whether another app is using the microphone."
                },
                isUnavailable = false,
                isRetryable = true
            )
            SpeechRecognizer.ERROR_NO_MATCH -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "কোনো কথা স্পষ্টভাবে বোঝা যায়নি। আবার চেষ্টা করুন।"
                    AppLanguage.ARABIC -> "لم يتم التعرف على كلام واضح. حاول مرة أخرى."
                    AppLanguage.ENGLISH -> "No clear speech recognized. Please try speaking again."
                },
                isUnavailable = false,
                isRetryable = true
            )
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "কোনো কথা শোনা যায়নি। মাইকে ট্যাপ করে আবার বলুন।"
                    AppLanguage.ARABIC -> "لم يُسمع أي كلام. اضغط على الميكروفون وحاول مجددًا."
                    AppLanguage.ENGLISH -> "No speech detected in time. Tap the mic to try again."
                },
                isUnavailable = false,
                isRetryable = true
            )
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "স্পিচ সার্ভিস এখন ব্যস্ত। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
                    AppLanguage.ARABIC -> "خدمة التعرف على الصوت مشغولة الآن. حاول بعد لحظات."
                    AppLanguage.ENGLISH -> "Speech recognition service is busy. Please wait a moment and retry."
                },
                isUnavailable = false,
                isRetryable = true
            )
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "এই ডিভাইসে ${lang.nativeLabel} স্পিচ প্যাক অনুপস্থিত বা সমর্থিত নয়। ফোনের Speech সেটিংসে ভাষা ডাউনলোড করুন।"
                    AppLanguage.ARABIC -> "حزمة التعرف على ${lang.nativeLabel} غير متوفرة على هذا الجهاز. قم بتنزيلها من إعدادات الصوت."
                    AppLanguage.ENGLISH -> "${lang.nativeLabel} speech recognition is unavailable on this device. Install the language pack in Android Speech settings."
                },
                isUnavailable = true,
                isRetryable = false
            )
            SpeechRecognizer.ERROR_SERVER -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "স্পিচ সার্ভারে অস্থায়ী সমস্যা হয়েছে। আবার চেষ্টা করুন।"
                    AppLanguage.ARABIC -> "حدث خطأ مؤقت في خادم الصوت. حاول مرة أخرى."
                    AppLanguage.ENGLISH -> "Speech recognition server returned an error. Please retry."
                },
                isUnavailable = false,
                isRetryable = true
            )
            else -> SpeechErrorInfo(
                code = errorCode,
                message = when (lang) {
                    AppLanguage.BENGALI -> "ভয়েস রিকগনিশন সম্পন্ন হয়নি (কোড $errorCode)। আবার চেষ্টা করুন।"
                    AppLanguage.ARABIC -> "تعذر إكمال التعرف على الصوت (رمز $errorCode). حاول مجددًا."
                    AppLanguage.ENGLISH -> "Voice recognition did not complete (code $errorCode). Please retry."
                },
                isUnavailable = false,
                isRetryable = true
            )
        }
    }

    /**
     * Prevents duplicate consecutive voice submissions within the active cooldown window.
     */
    fun shouldIgnoreDuplicateTranscript(
        incoming: String,
        lastAccepted: String,
        nowMs: Long,
        lastAcceptedAtMs: Long,
        cooldownMs: Long = 1_500L
    ): Boolean {
        val cleanNew = incoming.trim()
        val cleanPrev = lastAccepted.trim()
        if (cleanNew.isEmpty()) return true
        return cleanNew.equals(cleanPrev, ignoreCase = true) && (nowMs - lastAcceptedAtMs) < cooldownMs
    }
}
