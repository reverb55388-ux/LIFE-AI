package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AriaCommandBrain
import com.example.ai.AriaLocalAction
import com.example.ai.HealthAdjustmentProposal
import com.example.ai.LifeAiAssistant
import com.example.data.AppLanguage
import com.example.data.ChatMessageEntity
import com.example.data.CloudSyncRepository
import com.example.data.ContactsHelper
import com.example.data.EventEntity
import com.example.data.HabitEntity
import com.example.data.LifeAiDatabase
import com.example.data.LifeAiRepository
import com.example.data.MessageDraft
import com.example.data.MessagingApp
import com.example.data.MessagingHandoffHelper
import com.example.data.NoteEntity
import com.example.data.PreferencesEntity
import com.example.data.ReminderType
import com.example.data.RepeatRule
import com.example.data.RoutineEntity
import com.example.data.SmartScheduleSuggestion
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import com.example.reminder.AriaVoiceService
import com.example.reminder.VoiceAssistantManager
import com.example.reminder.VoiceEngineState
import com.example.reminder.VoiceEngineUtils
import com.example.reminder.VoiceSessionUiState
import com.example.reminder.WakeWordController
import com.example.reminder.WakeWordMatcher
import com.example.reminder.WakeWordPreferences
import com.example.reminder.WakeWordState
import com.example.reminder.WakeWordUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface AiChatState {
    data object Idle : AiChatState
    data object Loading : AiChatState
    data class Streaming(val partialText: String) : AiChatState
    data class Error(val message: String) : AiChatState
}

sealed interface SmartPlanState {
    data object Idle : SmartPlanState
    data object Loading : SmartPlanState
    data class Ready(val summary: String, val items: List<SmartScheduleSuggestion>) : SmartPlanState
    data class Error(val message: String) : SmartPlanState
}

sealed interface SyncBannerState {
    data object Idle : SyncBannerState
    data object Syncing : SyncBannerState
    data class Success(val message: String) : SyncBannerState
    data class Error(val message: String) : SyncBannerState
}

class LifeAiViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = LifeAiDatabase.getInstance(application)
    private val cloud = CloudSyncRepository(application)
    val repository = LifeAiRepository(application, db.lifeAiDao(), cloud)
    private val aiAssistant = LifeAiAssistant()
    private val voiceManager = VoiceAssistantManager(application)

    val tasks: StateFlow<List<TaskEntity>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = repository.routines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val habits: StateFlow<List<HabitEntity>> = repository.habits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val events: StateFlow<List<EventEntity>> = repository.events
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<PreferencesEntity> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PreferencesEntity())

    val pendingSyncCount: StateFlow<Int> = repository.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _currentUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _aiChatState = MutableStateFlow<AiChatState>(AiChatState.Idle)
    val aiChatState: StateFlow<AiChatState> = _aiChatState.asStateFlow()

    private val _smartPlanState = MutableStateFlow<SmartPlanState>(SmartPlanState.Idle)
    val smartPlanState: StateFlow<SmartPlanState> = _smartPlanState.asStateFlow()

    private val _syncState = MutableStateFlow<SyncBannerState>(SyncBannerState.Idle)
    val syncState: StateFlow<SyncBannerState> = _syncState.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _voiceState = MutableStateFlow(
        VoiceSessionUiState(
            sttServiceAvailable = voiceManager.isSpeechRecognitionAvailable(),
            engineState = if (voiceManager.isSpeechRecognitionAvailable()) {
                VoiceEngineState.IDLE
            } else {
                VoiceEngineState.UNAVAILABLE
            }
        )
    )
    val voiceState: StateFlow<VoiceSessionUiState> = _voiceState.asStateFlow()
    val wakeState: StateFlow<WakeWordUiState> = WakeWordController.state

    private var lastAcceptedVoiceTranscript = ""
    private var lastAcceptedVoiceAtMs = 0L
    private var activeAiRequestJob: Job? = null
    @Volatile
    private var voiceScreenForeground = false

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _pendingHealthProposal = MutableStateFlow<HealthAdjustmentProposal?>(null)
    val pendingHealthProposal: StateFlow<HealthAdjustmentProposal?> = _pendingHealthProposal.asStateFlow()

    private val _pendingMessageDraft = MutableStateFlow<MessageDraft?>(null)
    val pendingMessageDraft: StateFlow<MessageDraft?> = _pendingMessageDraft.asStateFlow()

    // Focus Mode Pomodoro timer
    private val _focusTotalSeconds = MutableStateFlow(25 * 60)
    val focusTotalSeconds: StateFlow<Int> = _focusTotalSeconds.asStateFlow()

    private val _focusRemainingSeconds = MutableStateFlow(25 * 60)
    val focusRemainingSeconds: StateFlow<Int> = _focusRemainingSeconds.asStateFlow()

    private val _focusRunning = MutableStateFlow(false)
    val focusRunning: StateFlow<Boolean> = _focusRunning.asStateFlow()

    private val _focusBreakMode = MutableStateFlow(false)
    val focusBreakMode: StateFlow<Boolean> = _focusBreakMode.asStateFlow()

    private var focusTickerJob: Job? = null

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        _currentUser.value = auth.currentUser
    }

    init {
        Firebase.auth.addAuthStateListener(authListener)
        voiceManager.setOnTtsInitializedListener {
            refreshVoiceCapabilities()
        }
        refreshWakeWordStatus()
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun clearToast() {
        _statusToast.value = null
    }

    fun postToast(msg: String) {
        _statusToast.value = msg
    }

    // Tasks & Routines
    fun saveTask(task: TaskEntity) {
        viewModelScope.launch { repository.saveTask(task) }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch { repository.toggleTaskCompleted(task) }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { repository.deleteTask(task) }
    }

    fun saveRoutine(routine: RoutineEntity) {
        viewModelScope.launch { repository.saveRoutine(routine) }
    }

    fun deleteRoutine(routine: RoutineEntity) {
        viewModelScope.launch { repository.deleteRoutine(routine) }
    }

    // Habits, Notes & Events
    fun saveHabit(habit: HabitEntity) {
        viewModelScope.launch { repository.saveHabit(habit) }
    }

    fun incrementHabit(habit: HabitEntity) {
        viewModelScope.launch { repository.incrementHabit(habit) }
    }

    fun deleteHabit(id: String) {
        viewModelScope.launch { repository.deleteHabit(id) }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { repository.saveNote(note) }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { repository.deleteNote(id) }
    }

    fun saveEvent(event: EventEntity) {
        viewModelScope.launch { repository.saveEvent(event) }
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch { repository.deleteEvent(id) }
    }

    // Focus Timer
    fun selectFocusPreset(minutes: Int, isBreak: Boolean) {
        focusTickerJob?.cancel()
        _focusRunning.value = false
        _focusBreakMode.value = isBreak
        _focusTotalSeconds.value = minutes * 60
        _focusRemainingSeconds.value = minutes * 60
    }

    fun toggleFocusTimer() {
        if (_focusRunning.value) {
            focusTickerJob?.cancel()
            _focusRunning.value = false
            return
        }
        _focusRunning.value = true
        focusTickerJob = viewModelScope.launch {
            while (_focusRemainingSeconds.value > 0 && _focusRunning.value) {
                delay(1_000L)
                _focusRemainingSeconds.value -= 1
            }
            if (_focusRemainingSeconds.value <= 0) {
                _focusRunning.value = false
                val prefs = preferences.value
                val doneMsg = if (_focusBreakMode.value) {
                    "Break complete! Ready for the next focus block."
                } else {
                    "Focus session complete! Take a 5-minute hydration break."
                }
                _statusToast.value = doneMsg
                if (prefs.voiceEnabled) {
                    voiceManager.speak(
                        doneMsg,
                        prefs.languageCode,
                        prefs.voiceGender,
                        prefs.ttsSpeed,
                        prefs.ttsPitch
                    )
                }
            }
        }
    }

    fun resetFocusTimer() {
        focusTickerJob?.cancel()
        _focusRunning.value = false
        _focusRemainingSeconds.value = _focusTotalSeconds.value
    }

    // Preferences & Voice
    fun updateLanguage(code: String) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(languageCode = code) }
            _voiceState.value = _voiceState.value.copy(
                selectedVoiceName = null,
                errorMessage = null
            )
            refreshVoiceCapabilities()
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch { repository.updatePreferences { it.copy(themeMode = mode) } }
    }

    fun cycleDarkLight() {
        viewModelScope.launch {
            repository.updatePreferences {
                val next = if (it.themeMode == "DARK") "LIGHT" else "DARK"
                it.copy(themeMode = next)
            }
        }
    }

    fun updateVoiceGender(gender: String) {
        viewModelScope.launch { repository.updatePreferences { it.copy(voiceGender = gender) } }
    }

    fun updateVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(voiceEnabled = enabled) } }
    }

    fun updateVoiceSpeed(speed: Float) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(ttsSpeed = speed.coerceIn(0.6f, 1.5f)) }
        }
    }

    fun updateVoicePitch(pitch: Float) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(ttsPitch = pitch.coerceIn(0.7f, 1.4f)) }
        }
    }

    fun updateAlwaysListening(enabled: Boolean) {
        setBackgroundListeningEnabled(enabled)
    }

    fun setVoiceScreenForeground(active: Boolean) {
        voiceScreenForeground = active
    }

    fun refreshWakeWordStatus() {
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val wakeEnabled = WakeWordPreferences.isWakeWordEnabled(appContext)
        val bgEnabled = WakeWordPreferences.isBackgroundListeningEnabled(appContext)
        val sensitivity = WakeWordPreferences.getSensitivity(appContext)
        val current = WakeWordController.state.value

        if (!hasMic && current.serviceRunning) {
            WakeWordPreferences.setBackgroundListeningEnabled(appContext, false)
            AriaVoiceService.stop(appContext)
            WakeWordController.markPermissionRequired(
                "Microphone permission was revoked. Background listening stopped."
            )
            return
        }

        val honestState = WakeWordMatcher.resolveHonestState(
            wakeWordEnabled = wakeEnabled,
            backgroundListeningEnabled = bgEnabled,
            micPermissionGranted = hasMic,
            serviceRunning = current.serviceRunning,
            activeTransientState = current.state.takeIf {
                it in setOf(
                    WakeWordState.STARTING,
                    WakeWordState.WAKE_WORD_DETECTED,
                    WakeWordState.PROCESSING,
                    WakeWordState.SPEAKING
                )
            },
            hasError = current.lastError != null
        )
        WakeWordController.update {
            it.copy(
                wakeWordEnabled = wakeEnabled,
                backgroundListeningEnabled = bgEnabled,
                sensitivity = sensitivity,
                micPermissionGranted = hasMic,
                state = honestState
            )
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        WakeWordPreferences.setWakeWordEnabled(appContext, enabled)
        if (!enabled && !WakeWordPreferences.isBackgroundListeningEnabled(appContext)) {
            AriaVoiceService.stop(appContext)
        }
        refreshWakeWordStatus()
    }

    fun setBackgroundListeningEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val hasMic = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (enabled) {
                if (!hasMic) {
                    WakeWordController.markPermissionRequired("Grant Microphone permission first.")
                    _statusToast.value = "Grant Microphone permission first."
                    return@launch
                }
                WakeWordPreferences.setWakeWordEnabled(appContext, true)
                WakeWordPreferences.setBackgroundListeningEnabled(appContext, true)
                repository.updatePreferences { it.copy(alwaysListeningEnabled = true) }
                AriaVoiceService.start(appContext)
                _statusToast.value = "ARIA background listening starting..."
            } else {
                WakeWordPreferences.setBackgroundListeningEnabled(appContext, false)
                repository.updatePreferences { it.copy(alwaysListeningEnabled = false) }
                AriaVoiceService.stop(appContext)
                _statusToast.value = "ARIA background listening stopped."
            }
            refreshWakeWordStatus()
        }
    }

    fun setWakeWordSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.1f, 1.0f)
        WakeWordPreferences.setSensitivity(appContext, clamped)
        WakeWordController.update { it.copy(sensitivity = clamped) }
    }

    fun startWakeWordService() {
        setBackgroundListeningEnabled(true)
    }

    fun stopWakeWordService() {
        setBackgroundListeningEnabled(false)
    }

    fun handleWakeWordTrigger(alreadySpoken: Boolean) {
        val prefs = preferences.value
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            WakeWordController.markPermissionRequired("Microphone permission is required.")
            return
        }
        AriaVoiceService.pauseForActiveTurn(appContext)
        WakeWordController.markTransient(WakeWordState.WAKE_WORD_DETECTED)
        if (alreadySpoken) {
            // Service already spoke "জি, বলুন। আমি শুনছি।"; wait briefly for TTS handoff then listen
            viewModelScope.launch {
                delay(1_100L)
                if (voiceScreenForeground) {
                    startVoiceConversation()
                }
            }
        } else {
            val reply = when (AppLanguage.safeParse(prefs.languageCode)) {
                AppLanguage.BENGALI -> WakeWordMatcher.WAKE_RESPONSE_BN
                AppLanguage.ARABIC -> "نعم، تفضل. أنا أستمع."
                AppLanguage.ENGLISH -> "Yes, I am listening."
            }
            speakWithEngineState(reply, prefs, autoResumeAfterDone = true)
        }
    }

    fun refreshVoiceCapabilities() {
        val sttOk = voiceManager.isSpeechRecognitionAvailable()
        val availability = voiceManager.queryAllLanguagesAvailability()
        val current = _voiceState.value
        val nextEngineState = when {
            !sttOk && current.engineState == VoiceEngineState.IDLE -> VoiceEngineState.UNAVAILABLE
            sttOk && current.engineState == VoiceEngineState.UNAVAILABLE -> VoiceEngineState.IDLE
            else -> current.engineState
        }
        _voiceState.value = current.copy(
            sttServiceAvailable = sttOk,
            ttsReady = voiceManager.isTtsReady(),
            ttsAvailability = availability,
            engineState = nextEngineState
        )
    }

    fun selectInstalledVoice(voiceName: String?) {
        _voiceState.value = _voiceState.value.copy(selectedVoiceName = voiceName)
    }

    fun setVoiceContinuousTurn(enabled: Boolean) {
        _voiceState.value = _voiceState.value.copy(continuousTurnEnabled = enabled)
    }

    fun isVoiceLanguageInstalled(): Boolean =
        voiceManager.isLanguageVoiceInstalled(preferences.value.languageCode)

    fun speakPreview(text: String? = null) {
        val prefs = preferences.value
        val sample = text ?: when (prefs.languageCode) {
            "bn" -> "আসসালামু আলাইকুম! আমি আরিয়া, আপনার লাইফ এআই সহকারী।"
            "ar" -> "السلام عليكم! أنا آريا، مساعدتك الشخصية الذكية."
            else -> "Assalamu Alaikum! I am ARIA, your LIFE AI personal assistant."
        }
        speakWithEngineState(sample, prefs, autoResumeAfterDone = false)
    }

    private fun speakWithEngineState(
        text: String,
        prefs: PreferencesEntity,
        autoResumeAfterDone: Boolean
    ) {
        voiceManager.speakWithCallbacks(
            text = text,
            languageCode = prefs.languageCode,
            voiceGender = prefs.voiceGender,
            preferredVoiceName = _voiceState.value.selectedVoiceName,
            speed = prefs.ttsSpeed,
            pitch = prefs.ttsPitch,
            onStart = {
                _voiceState.value = _voiceState.value.copy(
                    engineState = VoiceEngineState.SPEAKING,
                    assistantReply = text,
                    rmsLevel = 0f,
                    errorMessage = null
                )
                if (WakeWordController.state.value.serviceRunning) {
                    WakeWordController.markTransient(WakeWordState.SPEAKING)
                }
            },
            onComplete = {
                val shouldContinue = autoResumeAfterDone &&
                    voiceScreenForeground &&
                    _voiceState.value.continuousTurnEnabled &&
                    !_voiceState.value.isRequestInFlight
                _voiceState.value = _voiceState.value.copy(
                    engineState = if (voiceManager.isSpeechRecognitionAvailable()) {
                        VoiceEngineState.IDLE
                    } else {
                        VoiceEngineState.UNAVAILABLE
                    },
                    rmsLevel = 0f
                )
                if (shouldContinue) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        appContext,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        startVoiceConversation()
                        return@speakWithCallbacks
                    }
                }
                if (WakeWordController.state.value.serviceRunning) {
                    AriaVoiceService.resumeAfterActiveTurn(appContext)
                    WakeWordController.restoreSteadyState()
                }
            },
            onError = { errMsg ->
                _voiceState.value = _voiceState.value.copy(
                    engineState = VoiceEngineState.ERROR,
                    errorMessage = errMsg,
                    errorRetryable = false,
                    rmsLevel = 0f
                )
                if (WakeWordController.state.value.serviceRunning) {
                    AriaVoiceService.resumeAfterActiveTurn(appContext)
                    WakeWordController.restoreSteadyState()
                }
                _statusToast.value = errMsg
            }
        )
    }

    fun startVoiceConversation() {
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _isListening.value = false
            _voiceState.value = _voiceState.value.copy(
                engineState = VoiceEngineState.ERROR,
                errorMessage = VoiceEngineUtils.mapSpeechError(
                    android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    preferences.value.languageCode
                ).message,
                errorRetryable = false,
                rmsLevel = 0f
            )
            return
        }

        if (_voiceState.value.isRequestInFlight) {
            // Avoid overlapping AI requests during active turn
            return
        }

        val prefs = preferences.value
        if (!voiceManager.isSpeechRecognitionAvailable()) {
            _isListening.value = false
            _voiceState.value = _voiceState.value.copy(
                sttServiceAvailable = false,
                engineState = VoiceEngineState.UNAVAILABLE,
                rmsLevel = 0f,
                errorMessage = when (AppLanguage.safeParse(prefs.languageCode)) {
                    AppLanguage.BENGALI -> "এই ডিভাইসে স্পিচ রিকগনিশন সার্ভিস পাওয়া যায়নি।"
                    AppLanguage.ARABIC -> "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز."
                    AppLanguage.ENGLISH -> "Speech recognition service is not available on this device."
                },
                errorRetryable = false
            )
            return
        }

        AriaVoiceService.pauseForActiveTurn(appContext)
        voiceManager.stopSpeaking()
        _isListening.value = true
        _voiceState.value = _voiceState.value.copy(
            sttServiceAvailable = true,
            engineState = VoiceEngineState.LISTENING,
            partialTranscript = "",
            errorMessage = null,
            errorRetryable = false,
            rmsLevel = 0f,
            rmsHistory = List(28) { 0f }
        )

        voiceManager.startVoiceSession(
            languageCode = prefs.languageCode,
            onReady = {
                _voiceState.value = _voiceState.value.copy(
                    engineState = VoiceEngineState.LISTENING,
                    errorMessage = null
                )
            },
            onRmsChanged = { normalized ->
                val prev = _voiceState.value
                if (prev.engineState == VoiceEngineState.LISTENING) {
                    val updatedHistory = (prev.rmsHistory.drop(1) + normalized)
                    _voiceState.value = prev.copy(
                        rmsLevel = normalized,
                        rmsHistory = updatedHistory
                    )
                }
            },
            onPartialResult = { partial ->
                _voiceState.value = _voiceState.value.copy(
                    partialTranscript = partial
                )
            },
            onFinalResult = { recognized ->
                _isListening.value = false
                val now = System.currentTimeMillis()
                if (VoiceEngineUtils.shouldIgnoreDuplicateTranscript(
                        incoming = recognized,
                        lastAccepted = lastAcceptedVoiceTranscript,
                        nowMs = now,
                        lastAcceptedAtMs = lastAcceptedVoiceAtMs
                    )
                ) {
                    _voiceState.value = _voiceState.value.copy(
                        engineState = VoiceEngineState.IDLE,
                        rmsLevel = 0f,
                        rmsHistory = List(28) { 0f }
                    )
                    return@startVoiceSession
                }
                lastAcceptedVoiceTranscript = recognized
                lastAcceptedVoiceAtMs = now
                _voiceState.value = _voiceState.value.copy(
                    engineState = VoiceEngineState.PROCESSING,
                    partialTranscript = "",
                    finalTranscript = recognized,
                    rmsLevel = 0f,
                    rmsHistory = List(28) { 0f },
                    errorMessage = null
                )
                sendAiMessage(prompt = recognized, fromVoice = true)
            },
            onError = { errInfo ->
                _isListening.value = false
                _voiceState.value = _voiceState.value.copy(
                    engineState = if (errInfo.isUnavailable) {
                        VoiceEngineState.UNAVAILABLE
                    } else {
                        VoiceEngineState.ERROR
                    },
                    rmsLevel = 0f,
                    rmsHistory = List(28) { 0f },
                    errorMessage = errInfo.message,
                    errorRetryable = errInfo.isRetryable
                )
            }
        )
    }

    fun stopListeningAndSubmit() {
        voiceManager.stopListening()
    }

    fun cancelVoiceSession() {
        _isListening.value = false
        voiceManager.cancelListening()
        voiceManager.stopSpeaking()
        _voiceState.value = _voiceState.value.copy(
            engineState = if (voiceManager.isSpeechRecognitionAvailable()) {
                VoiceEngineState.IDLE
            } else {
                VoiceEngineState.UNAVAILABLE
            },
            partialTranscript = "",
            rmsLevel = 0f,
            rmsHistory = List(28) { 0f },
            errorMessage = null,
            errorRetryable = false
        )
        if (WakeWordController.state.value.serviceRunning) {
            AriaVoiceService.resumeAfterActiveTurn(appContext)
            WakeWordController.restoreSteadyState()
        }
    }

    fun stopVoicePlayback() {
        voiceManager.stopSpeaking()
        _voiceState.value = _voiceState.value.copy(
            engineState = if (voiceManager.isSpeechRecognitionAvailable()) {
                VoiceEngineState.IDLE
            } else {
                VoiceEngineState.UNAVAILABLE
            },
            rmsLevel = 0f
        )
    }

    fun retryLastVoiceTurn() {
        val lastText = _voiceState.value.finalTranscript.trim()
        if (_voiceState.value.errorRetryable && lastText.isNotEmpty() && _voiceState.value.assistantReply.isEmpty()) {
            sendAiMessage(lastText, fromVoice = true)
        } else {
            startVoiceConversation()
        }
    }

    fun startVoiceInput(onResult: (String) -> Unit) {
        val prefs = preferences.value
        _isListening.value = true
        _voiceState.value = _voiceState.value.copy(
            engineState = VoiceEngineState.LISTENING,
            errorMessage = null,
            partialTranscript = ""
        )
        voiceManager.startVoiceSession(
            languageCode = prefs.languageCode,
            onReady = {},
            onRmsChanged = { level ->
                _voiceState.value = _voiceState.value.copy(
                    rmsLevel = level,
                    rmsHistory = (_voiceState.value.rmsHistory.drop(1) + level)
                )
            },
            onPartialResult = { partial ->
                _voiceState.value = _voiceState.value.copy(partialTranscript = partial)
            },
            onFinalResult = { text ->
                _isListening.value = false
                _voiceState.value = _voiceState.value.copy(
                    engineState = VoiceEngineState.IDLE,
                    partialTranscript = "",
                    finalTranscript = text,
                    rmsLevel = 0f
                )
                onResult(text)
            },
            onError = { errInfo ->
                _isListening.value = false
                _voiceState.value = _voiceState.value.copy(
                    engineState = if (errInfo.isUnavailable) VoiceEngineState.UNAVAILABLE else VoiceEngineState.ERROR,
                    errorMessage = errInfo.message,
                    errorRetryable = errInfo.isRetryable,
                    rmsLevel = 0f
                )
                _statusToast.value = errInfo.message
            }
        )
    }

    fun stopVoiceInput() {
        _isListening.value = false
        voiceManager.cancelListening()
        _voiceState.value = _voiceState.value.copy(
            engineState = if (voiceManager.isSpeechRecognitionAvailable()) {
                VoiceEngineState.IDLE
            } else {
                VoiceEngineState.UNAVAILABLE
            },
            rmsLevel = 0f
        )
    }

    // ARIA Brain + Hybrid Local/Cloud Assistant (shared by Chat & Voice)
    fun sendAiMessage(prompt: String, fromVoice: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        if (_voiceState.value.isRequestInFlight) return

        val prefs = preferences.value
        val currentTasks = tasks.value
        val nextReqId = _voiceState.value.lastTurnRequestId + 1L

        _voiceState.value = _voiceState.value.copy(
            isRequestInFlight = true,
            lastTurnRequestId = nextReqId,
            finalTranscript = if (fromVoice) clean else _voiceState.value.finalTranscript,
            assistantReply = if (fromVoice) "" else _voiceState.value.assistantReply,
            engineState = if (fromVoice) VoiceEngineState.PROCESSING else _voiceState.value.engineState,
            errorMessage = if (fromVoice) null else _voiceState.value.errorMessage
        )
        if (fromVoice && WakeWordController.state.value.serviceRunning) {
            WakeWordController.markTransient(WakeWordState.PROCESSING)
        }

        activeAiRequestJob = viewModelScope.launch {
            try {
                repository.addChatMessage("user", clean)

                when (val localAction = AriaCommandBrain.processUserInput(clean, currentTasks, prefs.languageCode)) {
                    is AriaLocalAction.DirectReply -> {
                        repository.addChatMessage("model", localAction.responseText)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = localAction.responseText,
                            isRequestInFlight = false
                        )
                        if ((localAction.speak || fromVoice) && prefs.voiceEnabled) {
                            speakWithEngineState(localAction.responseText, prefs, autoResumeAfterDone = fromVoice)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    is AriaLocalAction.ProposeHealthAdjustment -> {
                        _pendingHealthProposal.value = localAction.proposal
                        val msg = buildString {
                            append(localAction.proposal.disclaimer)
                            append("\n\n")
                            append("Fixed (${localAction.proposal.fixedTasks.size}) preserved; ")
                            append("Flexible (${localAction.proposal.flexibleTasks.size}) proposed +2h + Rest block.")
                        }
                        repository.addChatMessage("model", msg)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = msg,
                            isRequestInFlight = false
                        )
                        if (prefs.voiceEnabled) {
                            speakWithEngineState(msg, prefs, autoResumeAfterDone = fromVoice)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    is AriaLocalAction.PrepareMessage -> {
                        prepareMessageDraft(
                            app = localAction.app,
                            recipientQuery = localAction.recipientQuery,
                            messageBody = localAction.messageBody
                        )
                        val msg = "Prepared ${localAction.app.label} draft for ${localAction.recipientQuery.ifBlank { "contact" }}. Please review and confirm before opening ${localAction.app.label}."
                        repository.addChatMessage("model", msg)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = msg,
                            isRequestInFlight = false
                        )
                        if (fromVoice && prefs.voiceEnabled) {
                            speakWithEngineState(msg, prefs, autoResumeAfterDone = false)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    is AriaLocalAction.CreateQuickTask -> {
                        repository.saveTask(
                            TaskEntity(
                                id = "",
                                title = localAction.title,
                                category = localAction.category.name,
                                scheduledEpochMs = System.currentTimeMillis() + 60 * 60_000L,
                                reminderType = ReminderType.NOTIFICATION.name
                            )
                        )
                        val msg = "Added task: \"${localAction.title}\"."
                        repository.addChatMessage("model", msg)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = msg,
                            isRequestInFlight = false
                        )
                        if (fromVoice && prefs.voiceEnabled) {
                            speakWithEngineState(msg, prefs, autoResumeAfterDone = fromVoice)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    is AriaLocalAction.CreateQuickNote -> {
                        repository.saveNote(
                            NoteEntity(
                                id = "",
                                title = localAction.title,
                                body = localAction.body
                            )
                        )
                        val msg = "Saved note: \"${localAction.title}\"."
                        repository.addChatMessage("model", msg)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = msg,
                            isRequestInFlight = false
                        )
                        if (fromVoice && prefs.voiceEnabled) {
                            speakWithEngineState(msg, prefs, autoResumeAfterDone = fromVoice)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    AriaLocalAction.FallbackToAi -> Unit
                }

                // Online Gemini via Firebase AI Logic with offline graceful fallback
                val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                val contextSummary = if (currentTasks.isEmpty()) "No tasks scheduled."
                else currentTasks.take(10).joinToString("; ") {
                    "${it.title} (${fmt.format(Date(it.scheduledEpochMs))}, ${if (it.completed) "done" else "pending"})"
                }
                val rawHistory = chatMessages.value.map { it.role to it.content }
                val historyPairs = if (
                    rawHistory.lastOrNull()?.let { it.first == "user" && it.second == clean } == true
                ) {
                    rawHistory.dropLast(1)
                } else {
                    rawHistory
                }

                _aiChatState.value = AiChatState.Loading
                try {
                    val reply = aiAssistant.streamReply(
                        prompt = clean,
                        history = historyPairs,
                        languageCode = prefs.languageCode,
                        taskContextSummary = contextSummary,
                        onChunk = { partial ->
                            _aiChatState.value = AiChatState.Streaming(partial)
                            if (fromVoice) {
                                _voiceState.value = _voiceState.value.copy(assistantReply = partial)
                            }
                        }
                    )
                    if (reply.isNotBlank()) {
                        repository.addChatMessage("model", reply)
                        _aiChatState.value = AiChatState.Idle
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = reply,
                            isRequestInFlight = false
                        )
                        if (prefs.voiceEnabled) {
                            speakWithEngineState(reply, prefs, autoResumeAfterDone = fromVoice)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                    } else {
                        val emptyMsg = "Empty AI response. Please try again."
                        _aiChatState.value = AiChatState.Error(emptyMsg)
                        _voiceState.value = _voiceState.value.copy(
                            isRequestInFlight = false,
                            engineState = if (fromVoice) VoiceEngineState.ERROR else _voiceState.value.engineState,
                            errorMessage = if (fromVoice) emptyMsg else _voiceState.value.errorMessage,
                            errorRetryable = fromVoice
                        )
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e("LifeAiVM", "AI chat timed out", e)
                    val timeoutMsg = "Request timed out. Offline commands still work anytime."
                    _aiChatState.value = AiChatState.Error(timeoutMsg)
                    _voiceState.value = _voiceState.value.copy(
                        isRequestInFlight = false,
                        engineState = if (fromVoice) VoiceEngineState.ERROR else _voiceState.value.engineState,
                        errorMessage = if (fromVoice) timeoutMsg else _voiceState.value.errorMessage,
                        errorRetryable = fromVoice
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("LifeAiVM", "AI chat failed", e)
                    val offlineHint = when (AppLanguage.safeParse(prefs.languageCode)) {
                        AppLanguage.BENGALI -> "ইন্টারনেট সংযোগ নেই। তবে অফলাইনে 'আজকের কাজ', 'আমি অসুস্থ', বা 'নতুন কাজ ...' ব্যবহার করতে পারবেন।"
                        AppLanguage.ARABIC -> "لا يوجد اتصال بالإنترنت. يمكنك استخدام أوامر ARIA المحلية مثل 'مهام اليوم' أو 'أنا متعب'."
                        AppLanguage.ENGLISH -> "You're offline. Local ARIA commands still work: try 'today's tasks', 'I am sick', or 'add task ...'."
                    }
                    repository.addChatMessage("model", offlineHint)
                    _aiChatState.value = AiChatState.Idle
                    _voiceState.value = _voiceState.value.copy(
                        assistantReply = offlineHint,
                        isRequestInFlight = false
                    )
                    if (fromVoice && prefs.voiceEnabled) {
                        speakWithEngineState(offlineHint, prefs, autoResumeAfterDone = false)
                    } else if (fromVoice) {
                        _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                    }
                }
            } finally {
                if (_voiceState.value.lastTurnRequestId == nextReqId) {
                    _voiceState.value = _voiceState.value.copy(isRequestInFlight = false)
                }
            }
        }
    }

    fun confirmHealthAdjustment() {
        val proposal = _pendingHealthProposal.value ?: return
        viewModelScope.launch {
            proposal.flexibleTasks.forEach { t ->
                repository.postponeTaskByMinutes(t, proposal.shiftMinutes)
            }
            repository.saveTask(
                TaskEntity(
                    id = "",
                    title = proposal.restTitle,
                    description = proposal.disclaimer,
                    category = TaskCategory.HEALTH.name,
                    priority = TaskPriority.HIGH.name,
                    scheduledEpochMs = System.currentTimeMillis() + 5 * 60_000L,
                    durationMinutes = 45,
                    reminderType = ReminderType.NOTIFICATION.name
                )
            )
            _pendingHealthProposal.value = null
            _statusToast.value = "Adjusted ${proposal.flexibleTasks.size} flexible tasks & added Rest break."
        }
    }

    fun dismissHealthAdjustment() {
        _pendingHealthProposal.value = null
    }

    fun prepareMessageDraft(app: MessagingApp, recipientQuery: String, messageBody: String) {
        val candidates = ContactsHelper.findContactsByName(appContext, recipientQuery)
        val top = candidates.firstOrNull()
        _pendingMessageDraft.value = MessageDraft(
            app = app,
            recipientName = top?.displayName ?: recipientQuery,
            phoneNumber = top?.phoneNumber.orEmpty(),
            messageBody = messageBody,
            candidates = candidates
        )
    }

    fun updateMessageDraft(draft: MessageDraft) {
        _pendingMessageDraft.value = draft
    }

    fun launchMessageDraft() {
        val draft = _pendingMessageDraft.value ?: return
        val result = MessagingHandoffHelper.launchHandoff(appContext, draft)
        _statusToast.value = result.userNotice
        if (result.launched) {
            _pendingMessageDraft.value = null
        }
    }

    fun dismissMessageDraft() {
        _pendingMessageDraft.value = null
    }

    fun clearAiChat() {
        viewModelScope.launch {
            repository.clearChat()
            _aiChatState.value = AiChatState.Idle
        }
    }

    fun generateSmartPlan(goalPrompt: String) {
        val clean = goalPrompt.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _smartPlanState.value = SmartPlanState.Loading
            try {
                val (summary, items) = aiAssistant.generateSmartSchedule(clean, preferences.value.languageCode)
                _smartPlanState.value = SmartPlanState.Ready(summary, items)
            } catch (e: TimeoutCancellationException) {
                Log.e("LifeAiVM", "Smart plan timed out", e)
                _smartPlanState.value = SmartPlanState.Error("Smart Scheduler timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("LifeAiVM", "Smart plan failed", e)
                _smartPlanState.value = SmartPlanState.Error(e.localizedMessage ?: "Failed to generate plan.")
            }
        }
    }

    fun applySmartPlan(items: List<SmartScheduleSuggestion>) {
        val today = Calendar.getInstance()
        viewModelScope.launch {
            items.forEach { s ->
                val cal = (today.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, s.hour)
                    set(Calendar.MINUTE, s.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                repository.saveTask(
                    TaskEntity(
                        id = "",
                        title = s.title,
                        description = s.description,
                        category = s.category.name,
                        priority = s.priority.name,
                        scheduledEpochMs = cal.timeInMillis,
                        durationMinutes = s.durationMinutes,
                        completed = false,
                        reminderType = s.reminderType.name,
                        repeatRule = RepeatRule.DAILY.name
                    )
                )
            }
            _smartPlanState.value = SmartPlanState.Idle
            _statusToast.value = "Added ${items.size} smart scheduled tasks!"
        }
    }

    fun triggerSync() {
        viewModelScope.launch {
            _syncState.value = SyncBannerState.Syncing
            val res = repository.syncWithCloud()
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                _syncState.value = SyncBannerState.Success("Synced ($count updates)")
            } else {
                _syncState.value = SyncBannerState.Error(res.exceptionOrNull()?.localizedMessage ?: "Sync failed")
            }
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val res = repository.importBackupJson(raw)
            if (res.isSuccess) {
                _statusToast.value = "Restored ${res.getOrDefault(0)} records."
            } else {
                _statusToast.value = "Restore failed: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    override fun onCleared() {
        Firebase.auth.removeAuthStateListener(authListener)
        focusTickerJob?.cancel()
        activeAiRequestJob?.cancel()
        voiceManager.shutdown()
        super.onCleared()
    }
}
