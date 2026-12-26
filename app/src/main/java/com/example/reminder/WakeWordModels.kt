package com.example.reminder

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer
import java.util.Locale

/**
 * Real runtime states for the Phase 07 Wake Word & Background Listening Engine.
 * Never reports LISTENING unless the foreground microphone service is actually running
 * with RECORD_AUDIO permission granted.
 */
enum class WakeWordState {
    DISABLED,
    STARTING,
    LISTENING,
    WAKE_WORD_DETECTED,
    PROCESSING,
    SPEAKING,
    ERROR,
    PERMISSION_REQUIRED
}

/**
 * Identifies the active wake-word detection strategy honestly.
 */
enum class WakeWordEngineType(val label: String) {
    /**
     * Free, zero-dependency local PCM energy VAD (Voice Activity Detection) paired with
     * short-window Android SpeechRecognizer phrase verification when speech is detected.
     * Note: Not a dedicated ultra-low-power neural DSP keyword spotter.
     */
    LOCAL_VAD_SPEECH_VERIFIER("Local VAD + On-Demand Speech Verifier")
}

data class WakeWordUiState(
    val state: WakeWordState = WakeWordState.DISABLED,
    val wakeWordEnabled: Boolean = false,
    val backgroundListeningEnabled: Boolean = false,
    val sensitivity: Float = WakeWordMatcher.DEFAULT_SENSITIVITY,
    val micPermissionGranted: Boolean = false,
    val serviceRunning: Boolean = false,
    val engineType: WakeWordEngineType = WakeWordEngineType.LOCAL_VAD_SPEECH_VERIFIER,
    val lastDetectedPhrase: String = "",
    val lastDetectionAtMs: Long = 0L,
    val detectionCount: Int = 0,
    val rmsNormalized: Float = 0f,
    val lastError: String? = null
)

/**
 * Pure, testable Bengali/English/Arabic wake-word matcher and sensitivity tuning utilities.
 */
object WakeWordMatcher {
    const val WAKE_PHRASE_DISPLAY = "আরিয়া!"
    const val WAKE_RESPONSE_BN = "জি, বলুন। আমি শুনছি।"
    const val DEFAULT_SENSITIVITY = 0.55f
    const val DEFAULT_COOLDOWN_MS = 6_000L

    private val BENGALI_PATTERNS = listOf(
        "আরিয়া",
        "আরিয়া",
        "আরিআ",
        "আরীয়া",
        "আরীয়া",
        "আরেয়া",
        "আরেয়া",
        "ও আরিয়া",
        "ও আরিয়া",
        "হে আরিয়া",
        "হে আরিয়া",
        "হ্যালো আরিয়া",
        "হ্যালো আরিয়া",
        "শোনো আরিয়া",
        "শোনো আরিয়া"
    )

    private val ARABIC_PATTERNS = listOf(
        "آريا",
        "أريا",
        "اريا",
        "يا آريا",
        "يا أريا",
        "يا اريا"
    )

    private val ENGLISH_TOKEN_PATTERNS = listOf(
        Regex("""\b(hey|hi|ok|okay|hello)?\s*aria\b"""),
        Regex("""\b(hey|hi|ok|okay|hello)?\s*ariya\b"""),
        Regex("""\b(hey|hi|ok|okay|hello)?\s*aariya\b"""),
        Regex("""\b(hey|hi|ok|okay|hello)?\s*areeya\b""")
    )

    // Words that sound/spell similar to "aria" in Latin transcripts but should never trigger activation
    private val FALSE_POSITIVE_BLACKLIST = setOf(
        "area", "areas", "malaria", "various", "scenario", "aquarium",
        "caviar", "maria", "daria", "sharia", "pizzeria", "cafeteria"
    )

    /**
     * Normalizes Unicode composition, strips punctuation/extra whitespace, and lowercases.
     */
    fun normalizeTranscript(raw: String): String {
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc
            .lowercase(Locale.ROOT)
            .replace(Regex("""[!?.,;:'"()\[\]{}\-—–।؟،]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Returns true when [rawTranscript] contains the wake phrase "আরিয়া!" (or supported
     * Bengali/English/Arabic pronunciation variants) without matching common false positives.
     */
    fun matchesWakePhrase(rawTranscript: String): Boolean {
        val clean = normalizeTranscript(rawTranscript)
        if (clean.isEmpty()) return false

        // Reject transcripts that consist solely of known false-positive words
        val tokens = clean.split(" ").filter { it.isNotBlank() }
        if (tokens.isNotEmpty() && tokens.all { it in FALSE_POSITIVE_BLACKLIST }) return false

        // Exact/contains check for Bengali (Unicode variants NFC normalized)
        if (BENGALI_PATTERNS.any { pattern ->
                val normPattern = normalizeTranscript(pattern)
                clean == normPattern || clean.contains(normPattern)
            }
        ) {
            return true
        }

        // Exact/contains check for Arabic
        if (ARABIC_PATTERNS.any { pattern ->
                val normPattern = normalizeTranscript(pattern)
                clean == normPattern || clean.contains(normPattern)
            }
        ) {
            return true
        }

        // Word-boundary match for English transliterations
        if (tokens.any { it in FALSE_POSITIVE_BLACKLIST } && tokens.none { it in setOf("aria", "ariya", "aariya", "areeya") }) {
            return false
        }
        return ENGLISH_TOKEN_PATTERNS.any { it.containsMatchIn(clean) }
    }

    /**
     * Converts user sensitivity [0.1f..1.0f] into a PCM16 average absolute amplitude threshold.
     * Higher sensitivity -> lower threshold (triggers on softer speech, slightly more false wakes).
     * Lower sensitivity -> higher threshold (requires clearer/closer speech, fewer false wakes).
     */
    fun computeVadThreshold(sensitivity: Float): Int {
        val clamped = if (sensitivity.isNaN() || sensitivity.isInfinite()) {
            DEFAULT_SENSITIVITY
        } else {
            sensitivity.coerceIn(0.1f, 1.0f)
        }
        // Range: 0.1 -> ~2240, 0.55 -> ~1520, 1.0 -> 800
        return (2_400f - (clamped * 1_600f)).toInt().coerceIn(800, 2_400)
    }

    /**
     * Normalizes average PCM16 amplitude into [0f, 1f] for honest microphone feedback.
     */
    fun normalizePcmAmplitude(avgAbsAmplitude: Int): Float {
        if (avgAbsAmplitude <= 0) return 0f
        return (avgAbsAmplitude / 4_000f).coerceIn(0f, 1f)
    }

    /**
     * Prevents repeated or overlapping wake activations within the cooldown window.
     */
    fun isCooldownActive(
        nowMs: Long,
        lastActivationMs: Long,
        cooldownMs: Long = DEFAULT_COOLDOWN_MS
    ): Boolean {
        if (lastActivationMs <= 0L) return false
        return (nowMs - lastActivationMs) in 0 until cooldownMs
    }

    /**
     * Computes the honest UI state from live runtime facts. Guarantees LISTENING is never
     * reported if the foreground service is not running or microphone permission is missing.
     */
    fun resolveHonestState(
        wakeWordEnabled: Boolean,
        backgroundListeningEnabled: Boolean,
        micPermissionGranted: Boolean,
        serviceRunning: Boolean,
        activeTransientState: WakeWordState? = null,
        hasError: Boolean = false
    ): WakeWordState = when {
        !micPermissionGranted && (wakeWordEnabled || backgroundListeningEnabled) -> WakeWordState.PERMISSION_REQUIRED
        hasError -> WakeWordState.ERROR
        activeTransientState == WakeWordState.WAKE_WORD_DETECTED -> WakeWordState.WAKE_WORD_DETECTED
        activeTransientState == WakeWordState.PROCESSING -> WakeWordState.PROCESSING
        activeTransientState == WakeWordState.SPEAKING -> WakeWordState.SPEAKING
        activeTransientState == WakeWordState.STARTING && (wakeWordEnabled || backgroundListeningEnabled) -> WakeWordState.STARTING
        serviceRunning && micPermissionGranted && (wakeWordEnabled || backgroundListeningEnabled) -> WakeWordState.LISTENING
        else -> WakeWordState.DISABLED
    }
}

/**
 * Process-wide single source of truth shared between AriaVoiceService, AriaTileService,
 * LifeAiViewModel, and Compose UI screens.
 */
object WakeWordController {
    private val _state = MutableStateFlow(WakeWordUiState())
    val state: StateFlow<WakeWordUiState> = _state.asStateFlow()

    fun update(transform: (WakeWordUiState) -> WakeWordUiState) {
        _state.value = transform(_state.value)
    }

    fun markStarting(
        wakeWordEnabled: Boolean,
        backgroundListeningEnabled: Boolean,
        sensitivity: Float,
        micGranted: Boolean
    ) {
        _state.value = _state.value.copy(
            wakeWordEnabled = wakeWordEnabled,
            backgroundListeningEnabled = backgroundListeningEnabled,
            sensitivity = sensitivity.coerceIn(0.1f, 1.0f),
            micPermissionGranted = micGranted,
            serviceRunning = false,
            lastError = null,
            rmsNormalized = 0f,
            state = if (micGranted) WakeWordState.STARTING else WakeWordState.PERMISSION_REQUIRED
        )
    }

    fun markListening(sensitivity: Float) {
        _state.value = _state.value.copy(
            state = WakeWordState.LISTENING,
            serviceRunning = true,
            micPermissionGranted = true,
            sensitivity = sensitivity.coerceIn(0.1f, 1.0f),
            lastError = null
        )
    }

    fun updateRms(normalized: Float) {
        val current = _state.value
        if (current.state == WakeWordState.LISTENING) {
            _state.value = current.copy(rmsNormalized = normalized.coerceIn(0f, 1f))
        }
    }

    fun markWakeWordDetected(phrase: String, nowMs: Long) {
        val current = _state.value
        _state.value = current.copy(
            state = WakeWordState.WAKE_WORD_DETECTED,
            lastDetectedPhrase = phrase,
            lastDetectionAtMs = nowMs,
            detectionCount = current.detectionCount + 1,
            rmsNormalized = 0f,
            lastError = null
        )
    }

    fun markTransient(transient: WakeWordState) {
        val current = _state.value
        if (transient in setOf(WakeWordState.PROCESSING, WakeWordState.SPEAKING, WakeWordState.WAKE_WORD_DETECTED)) {
            _state.value = current.copy(state = transient, rmsNormalized = 0f)
        }
    }

    fun restoreSteadyState() {
        val current = _state.value
        val next = WakeWordMatcher.resolveHonestState(
            wakeWordEnabled = current.wakeWordEnabled,
            backgroundListeningEnabled = current.backgroundListeningEnabled,
            micPermissionGranted = current.micPermissionGranted,
            serviceRunning = current.serviceRunning,
            hasError = current.lastError != null
        )
        _state.value = current.copy(state = next, rmsNormalized = 0f)
    }

    fun markPermissionRequired(message: String) {
        _state.value = _state.value.copy(
            state = WakeWordState.PERMISSION_REQUIRED,
            micPermissionGranted = false,
            serviceRunning = false,
            rmsNormalized = 0f,
            lastError = message
        )
    }

    fun markError(message: String) {
        _state.value = _state.value.copy(
            state = WakeWordState.ERROR,
            serviceRunning = false,
            rmsNormalized = 0f,
            lastError = message
        )
    }

    fun markStopped(clearError: Boolean = true) {
        val current = _state.value
        _state.value = current.copy(
            state = if (!clearError && current.lastError != null) WakeWordState.ERROR else WakeWordState.DISABLED,
            serviceRunning = false,
            rmsNormalized = 0f,
            lastError = if (clearError) null else current.lastError
        )
    }
}
