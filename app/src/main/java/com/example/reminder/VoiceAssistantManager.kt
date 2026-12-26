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

class VoiceAssistantManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var onPendingSpeakAfterInit: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    onPendingSpeakAfterInit?.invoke()
                    onPendingSpeakAfterInit = null
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun isLanguageVoiceInstalled(languageCode: String): Boolean {
        val engine = tts ?: return false
        if (!ttsReady) return true
        val locale = Locale.forLanguageTag(AppLanguage.safeParse(languageCode).bcp47)
        val availability = engine.isLanguageAvailable(locale)
        return availability >= TextToSpeech.LANG_AVAILABLE
    }

    fun speak(
        text: String,
        languageCode: String,
        voiceGender: String,
        speed: Float = 0.96f,
        pitch: Float = 1.0f,
        onComplete: (() -> Unit)? = null
    ) {
        val doSpeak: () -> Unit = {
            val engine = tts
            if (engine != null && ttsReady && text.isNotBlank()) {
                val lang = AppLanguage.safeParse(languageCode)
                val locale = Locale.forLanguageTag(lang.bcp47)
                val targetGender = VoiceGender.safeParse(voiceGender)
                engine.language = locale

                val selectedVoice = selectPreferredVoice(engine, locale, targetGender)
                if (selectedVoice != null) {
                    engine.voice = selectedVoice
                }
                val genderMultiplier = if (selectedVoice == null) {
                    if (targetGender == VoiceGender.MALE) 0.88f else 1.10f
                } else 1.0f

                engine.setPitch((pitch * genderMultiplier).coerceIn(0.5f, 2.0f))
                engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))

                val utteranceId = "aria_${System.currentTimeMillis()}"
                if (onComplete != null) {
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(uid: String?) {}
                        override fun onDone(uid: String?) {
                            if (uid == utteranceId) {
                                mainHandler.post { onComplete() }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(uid: String?) {
                            if (uid == utteranceId) {
                                mainHandler.post { onComplete() }
                            }
                        }

                        override fun onError(uid: String?, errorCode: Int) {
                            if (uid == utteranceId) {
                                mainHandler.post { onComplete() }
                            }
                        }
                    })
                } else {
                    engine.setOnUtteranceProgressListener(null)
                }

                engine.speak(text.take(700), TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } else {
                onComplete?.let { mainHandler.post(it) }
            }
        }

        if (ttsReady) {
            doSpeak()
        } else {
            onPendingSpeakAfterInit = doSpeak
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun selectPreferredVoice(
        engine: TextToSpeech,
        locale: Locale,
        gender: VoiceGender
    ): Voice? {
        val voices = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            return null
        }
        val matchingLang = voices.filter {
            it.locale.language.equals(locale.language, ignoreCase = true)
        }
        if (matchingLang.isEmpty()) return null
        val genderHints = if (gender == VoiceGender.MALE) {
            listOf("male", "-m-", "bnm", "arm", "enm", "david", "daniel", "guy")
        } else {
            listOf("female", "-f-", "bnf", "arf", "enf", "aria", "samantha", "zira")
        }
        return matchingLang.firstOrNull { v ->
            val name = v.name.lowercase(Locale.ROOT)
            genderHints.any { hint -> name.contains(hint) }
        } ?: matchingLang.firstOrNull { !it.isNetworkConnectionRequired }
            ?: matchingLang.firstOrNull()
    }

    fun startListening(
        languageCode: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Speech recognition service is not available on this device.")
            return
        }
        mainHandler.post {
            stopListeningInternal()
            val lang = AppLanguage.safeParse(languageCode)
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    onError("Voice capture ended (code $error).")
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val top = matches?.firstOrNull().orEmpty()
                    if (top.isNotBlank()) onResult(top)
                    else onError("No speech detected.")
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
            }
            recognizer.startListening(intent)
        }
    }

    private fun stopListeningInternal() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    fun stopListening() {
        mainHandler.post { stopListeningInternal() }
    }

    fun shutdown() {
        stopListening()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            ttsReady = false
        }
    }
}
