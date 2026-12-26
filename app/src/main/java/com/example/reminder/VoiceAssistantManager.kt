package com.example.reminder

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.AppLanguage
import com.example.data.VoiceGender
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Manages real Android SpeechRecognizer (user-initiated) and TextToSpeech lifecycles.
 * Guarantees:
 * - No secret/background recording and zero audio file persistence.
 * - Strict session ID isolation to avoid stale callbacks or overlapping mic sessions.
 * - Honest reporting of installed languages/voices and SpeechRecognizer errors.
 */
class VoiceAssistantManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val pendingSpeakActions = mutableListOf<() -> Unit>()
    private val sessionCounter = AtomicLong(0L)
    @Volatile
    private var activeSessionId = 0L
    @Volatile
    private var activeUtteranceId: String? = null
    private var onTtsReadyCallback: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    ttsReady = status == TextToSpeech.SUCCESS
                    if (ttsReady) {
                        val queued = pendingSpeakActions.toList()
                        pendingSpeakActions.clear()
                        queued.forEach { it.invoke() }
                        onTtsReadyCallback?.invoke()
                    } else {
                        pendingSpeakActions.clear()
                        onTtsReadyCallback?.invoke()
                    }
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun setOnTtsInitializedListener(listener: (() -> Unit)?) {
        onTtsReadyCallback = listener
        if (ttsReady && listener != null) {
            mainHandler.post(listener)
        }
    }

    fun isTtsReady(): Boolean = ttsReady

    fun isSpeechRecognitionAvailable(): Boolean = try {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    } catch (_: Exception) {
        false
    }

    fun isLanguageVoiceInstalled(languageCode: String): Boolean {
        val engine = tts ?: return false
        if (!ttsReady) return false
        return try {
            val locale = Locale.forLanguageTag(AppLanguage.safeParse(languageCode).bcp47)
            val availability = engine.isLanguageAvailable(locale)
            availability >= TextToSpeech.LANG_AVAILABLE
        } catch (_: Exception) {
            false
        }
    }

    fun queryTtsStatus(languageCode: String): TtsLanguageStatus {
        val engine = tts ?: return TtsLanguageStatus.UNKNOWN
        if (!ttsReady) return TtsLanguageStatus.UNKNOWN
        return try {
            val locale = Locale.forLanguageTag(AppLanguage.safeParse(languageCode).bcp47)
            VoiceEngineUtils.mapTtsAvailability(engine.isLanguageAvailable(locale))
        } catch (_: Exception) {
            TtsLanguageStatus.UNKNOWN
        }
    }

    fun getAvailableVoicesForLanguage(languageCode: String): List<TtsVoiceOption> {
        val engine = tts ?: return emptyList()
        if (!ttsReady) return emptyList()
        val targetLang = Locale.forLanguageTag(AppLanguage.safeParse(languageCode).bcp47).language
        val voices = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            return emptyList()
        }
        return voices
            .filter { it.locale?.language.equals(targetLang, ignoreCase = true) }
            .map { voice ->
                val tag = voice.locale?.toLanguageTag().orEmpty().ifBlank { targetLang }
                TtsVoiceOption(
                    name = voice.name,
                    displayName = VoiceEngineUtils.formatVoiceLabel(
                        name = voice.name,
                        localeTag = tag,
                        isNetworkRequired = voice.isNetworkConnectionRequired
                    ),
                    localeTag = tag,
                    isNetworkRequired = voice.isNetworkConnectionRequired,
                    inferredGender = VoiceEngineUtils.inferVoiceGender(voice.name),
                    quality = voice.quality
                )
            }
            .sortedWith(compareBy<TtsVoiceOption> { it.isNetworkRequired }.thenByDescending { it.quality })
    }

    fun queryAllLanguagesAvailability(): Map<String, VoiceLanguageAvailability> {
        val sttOk = isSpeechRecognitionAvailable()
        return AppLanguage.entries.associate { lang ->
            lang.code to VoiceLanguageAvailability(
                language = lang,
                sttServiceAvailable = sttOk,
                ttsStatus = queryTtsStatus(lang.code),
                voices = getAvailableVoicesForLanguage(lang.code)
            )
        }
    }

    fun speak(
        text: String,
        languageCode: String,
        voiceGender: String,
        speed: Float = 0.96f,
        pitch: Float = 1.0f,
        onComplete: (() -> Unit)? = null
    ) {
        speakWithCallbacks(
            text = text,
            languageCode = languageCode,
            voiceGender = voiceGender,
            preferredVoiceName = null,
            speed = speed,
            pitch = pitch,
            onStart = null,
            onComplete = onComplete,
            onError = { _ -> onComplete?.invoke() }
        )
    }

    fun speakWithCallbacks(
        text: String,
        languageCode: String,
        voiceGender: String,
        preferredVoiceName: String? = null,
        speed: Float = 0.96f,
        pitch: Float = 1.0f,
        onStart: (() -> Unit)? = null,
        onComplete: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            mainHandler.post { onComplete?.invoke() }
            return
        }

        val doSpeak: () -> Unit = {
            val engine = tts
            if (engine == null || !ttsReady) {
                mainHandler.post {
                    onError?.invoke("Text-to-Speech engine is unavailable on this device.")
                }
            } else {
                try {
                    val lang = AppLanguage.safeParse(languageCode)
                    val locale = Locale.forLanguageTag(lang.bcp47)
                    val targetGender = VoiceGender.safeParse(voiceGender)
                    val availability = engine.isLanguageAvailable(locale)

                    if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val reason = when (lang) {
                            AppLanguage.BENGALI -> "এই ডিভাইসে বাংলা ভয়েস প্যাক ইনস্টল নেই। Android TTS সেটিংস থেকে বাংলা ডাউনলোড করুন।"
                            AppLanguage.ARABIC -> "حزمة الصوت العربية غير مثبتة على هذا الجهاز. قم بتنزيلها من إعدادات TTS."
                            AppLanguage.ENGLISH -> "${lang.nativeLabel} TTS voice data is not installed on this device."
                        }
                        mainHandler.post { onError?.invoke(reason) }
                    } else {
                        engine.language = locale
                        val options = getAvailableVoicesForLanguage(languageCode)
                        val selectedOption = VoiceEngineUtils.selectBestVoiceOption(
                            voices = options,
                            preferredVoiceName = preferredVoiceName,
                            preferredGender = targetGender
                        )
                        val selectedVoice = selectedOption?.let { findNativeVoice(engine, it.name) }
                        if (selectedVoice != null) {
                            engine.voice = selectedVoice
                        }
                        val genderMultiplier = if (selectedVoice == null) {
                            if (targetGender == VoiceGender.MALE) 0.88f else 1.08f
                        } else 1.0f

                        engine.setPitch((pitch * genderMultiplier).coerceIn(0.5f, 2.0f))
                        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))

                        val utteranceId = "aria_${sessionCounter.incrementAndGet()}_${System.currentTimeMillis()}"
                        activeUtteranceId = utteranceId

                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(uid: String?) {
                                if (uid == activeUtteranceId) {
                                    mainHandler.post { onStart?.invoke() }
                                }
                            }

                            override fun onDone(uid: String?) {
                                if (uid == activeUtteranceId) {
                                    activeUtteranceId = null
                                    mainHandler.post { onComplete?.invoke() }
                                }
                            }

                            override fun onStop(uid: String?, interrupted: Boolean) {
                                if (uid == activeUtteranceId) {
                                    activeUtteranceId = null
                                    mainHandler.post { onComplete?.invoke() }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(uid: String?) {
                                if (uid == activeUtteranceId) {
                                    activeUtteranceId = null
                                    mainHandler.post {
                                        onError?.invoke("Speech playback failed for ${lang.nativeLabel}.")
                                    }
                                }
                            }

                            override fun onError(uid: String?, errorCode: Int) {
                                if (uid == activeUtteranceId) {
                                    activeUtteranceId = null
                                    mainHandler.post {
                                        onError?.invoke("Speech playback error (code $errorCode).")
                                    }
                                }
                            }
                        })

                        val result = engine.speak(cleanText.take(1_200), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                        if (result == TextToSpeech.ERROR) {
                            activeUtteranceId = null
                            mainHandler.post {
                                onError?.invoke("Unable to queue speech output on this device.")
                            }
                        }
                    }
                } catch (e: Exception) {
                    activeUtteranceId = null
                    mainHandler.post {
                        onError?.invoke(e.localizedMessage ?: "Text-to-Speech error.")
                    }
                }
            }
        }

        mainHandler.post {
            if (ttsReady) {
                doSpeak()
            } else {
                // Keep queue bounded while TTS initializes
                if (pendingSpeakActions.size >= 2) pendingSpeakActions.clear()
                pendingSpeakActions.add(doSpeak)
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            activeUtteranceId = null
            pendingSpeakActions.clear()
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
        }
    }

    private fun findNativeVoice(engine: TextToSpeech, name: String): Voice? = try {
        engine.voices?.firstOrNull { it.name == name }
    } catch (_: Exception) {
        null
    }

    /**
     * Legacy simplified listener API kept for compatibility with existing callers.
     */
    fun startListening(
        languageCode: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        startVoiceSession(
            languageCode = languageCode,
            onReady = {},
            onRmsChanged = {},
            onPartialResult = {},
            onFinalResult = onResult,
            onError = { info -> onError(info.message) }
        )
    }

    /**
     * Starts a strictly guarded, user-initiated Android SpeechRecognizer session with
     * real partial transcripts, real RMS dB readings, and localized error info.
     */
    fun startVoiceSession(
        languageCode: String,
        onReady: () -> Unit,
        onRmsChanged: (Float) -> Unit,
        onPartialResult: (String) -> Unit,
        onFinalResult: (String) -> Unit,
        onError: (SpeechErrorInfo) -> Unit
    ) {
        if (!isSpeechRecognitionAvailable()) {
            val lang = AppLanguage.safeParse(languageCode)
            val msg = when (lang) {
                AppLanguage.BENGALI -> "এই ডিভাইসে স্পিচ রিকগনিশন সার্ভিস পাওয়া যায়নি। Google Speech Services ইনস্টল/চালু করুন।"
                AppLanguage.ARABIC -> "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز."
                AppLanguage.ENGLISH -> "Speech recognition service is not available on this device. Install or enable Google Speech Services."
            }
            mainHandler.post {
                onError(
                    SpeechErrorInfo(
                        code = SpeechRecognizer.ERROR_CLIENT,
                        message = msg,
                        isUnavailable = true,
                        isRetryable = false
                    )
                )
            }
            return
        }

        val mySessionId = sessionCounter.incrementAndGet()
        val resultDelivered = AtomicBoolean(false)

        mainHandler.post {
            stopSpeakingInternal()
            destroyRecognizerInternal()
            activeSessionId = mySessionId

            val lang = AppLanguage.safeParse(languageCode)
            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (e: Exception) {
                if (activeSessionId == mySessionId) {
                    activeSessionId = 0L
                    onError(
                        SpeechErrorInfo(
                            code = SpeechRecognizer.ERROR_CLIENT,
                            message = e.localizedMessage ?: "Failed to initialize speech recognizer.",
                            isUnavailable = true,
                            isRetryable = false
                        )
                    )
                }
                return@post
            }

            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (activeSessionId == mySessionId) onReady()
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    if (activeSessionId == mySessionId && !resultDelivered.get()) {
                        onRmsChanged(VoiceEngineUtils.normalizeRmsDb(rmsdB))
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (activeSessionId == mySessionId) {
                        onRmsChanged(0f)
                    }
                }

                override fun onError(error: Int) {
                    if (activeSessionId != mySessionId) return
                    if (resultDelivered.compareAndSet(false, true)) {
                        activeSessionId = 0L
                        destroyRecognizerInternal()
                        onRmsChanged(0f)
                        onError(VoiceEngineUtils.mapSpeechError(error, lang.code))
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (activeSessionId != mySessionId) return
                    if (resultDelivered.compareAndSet(false, true)) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val top = matches?.firstOrNull()?.trim().orEmpty()
                        activeSessionId = 0L
                        destroyRecognizerInternal()
                        onRmsChanged(0f)
                        if (top.isNotBlank()) {
                            onFinalResult(top)
                        } else {
                            onError(VoiceEngineUtils.mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH, lang.code))
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (activeSessionId != mySessionId || resultDelivered.get()) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val top = matches?.firstOrNull()?.trim().orEmpty()
                    if (top.isNotBlank()) {
                        onPartialResult(top)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }
            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                if (activeSessionId == mySessionId && resultDelivered.compareAndSet(false, true)) {
                    activeSessionId = 0L
                    destroyRecognizerInternal()
                    onError(
                        SpeechErrorInfo(
                            code = SpeechRecognizer.ERROR_CLIENT,
                            message = e.localizedMessage ?: "Could not start speech recognition.",
                            isUnavailable = false,
                            isRetryable = true
                        )
                    )
                }
            }
        }
    }

    /**
     * Stops capturing audio and requests the recognizer to finalize the utterance.
     */
    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
                destroyRecognizerInternal()
            }
        }
    }

    /**
     * Immediately cancels any active listening session without emitting a final result.
     */
    fun cancelListening() {
        mainHandler.post {
            activeSessionId = 0L
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            } finally {
                destroyRecognizerInternal()
            }
        }
    }

    private fun stopSpeakingInternal() {
        activeUtteranceId = null
        pendingSpeakActions.clear()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun destroyRecognizerInternal() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    fun shutdown() {
        mainHandler.post {
            activeSessionId = 0L
            onTtsReadyCallback = null
            stopSpeakingInternal()
            destroyRecognizerInternal()
            try {
                tts?.shutdown()
            } catch (_: Exception) {
            } finally {
                tts = null
                ttsReady = false
            }
        }
    }
}
