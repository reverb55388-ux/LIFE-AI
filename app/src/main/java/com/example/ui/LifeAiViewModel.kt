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
import com.example.calling.AndroidCallManager
import com.example.calling.CallCommandUtils
import com.example.calling.CallEngineState
import com.example.calling.CallHistoryEntry
import com.example.calling.CallHistoryStore
import com.example.calling.CallUiState
import com.example.calling.RichContactCandidate
import com.example.calling.SimSlotOption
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
import com.example.memory.BuiltInMemoryCategory
import com.example.memory.MemoryBackupStatus
import com.example.memory.MemoryCategory
import com.example.memory.MemoryCommand
import com.example.memory.MemoryImportance
import com.example.memory.MemoryImportPreview
import com.example.memory.MemoryRecord
import com.example.memory.MemoryRepository
import com.example.memory.MemoryRetriever
import com.example.memory.MemorySource
import com.example.memory.PendingMemoryDeletion
import com.example.memory.PendingMemorySuggestion
import com.example.memory.PendingMemoryUpdate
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    val memoryRepository = MemoryRepository(db.memoryDao())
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

    val memories: StateFlow<List<MemoryRecord>> = memoryRepository.observeMemories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val memoryCategories: StateFlow<List<MemoryCategory>> = preferences
        .flatMapLatest { memoryRepository.observeCategories(it.languageCode) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            BuiltInMemoryCategory.entries.map {
                MemoryCategory(it.id, it.labelBn, isCustom = false)
            }
        )

    val memoryBackupStatus: StateFlow<MemoryBackupStatus> = combine(memories, preferences) { list, pref ->
        MemoryBackupStatus(
            lastBackupAtMs = pref.lastMemoryBackupAtMs,
            lastBackupCount = pref.lastMemoryBackupCount,
            totalMemories = list.size,
            encryptedCount = list.count { it.isEncrypted },
            encryptionScheme = memoryRepository.encryptionScheme,
            keystoreActive = memoryRepository.isHardwareProtected
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MemoryBackupStatus())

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

    private val _callState = MutableStateFlow(CallUiState())
    val callState: StateFlow<CallUiState> = _callState.asStateFlow()

    private val _openCallingScreenEvent = MutableStateFlow(false)
    val openCallingScreenEvent: StateFlow<Boolean> = _openCallingScreenEvent.asStateFlow()

    private val _pendingMemorySuggestion = MutableStateFlow<PendingMemorySuggestion?>(null)
    val pendingMemorySuggestion: StateFlow<PendingMemorySuggestion?> = _pendingMemorySuggestion.asStateFlow()

    private val _pendingMemoryDeletion = MutableStateFlow<PendingMemoryDeletion?>(null)
    val pendingMemoryDeletion: StateFlow<PendingMemoryDeletion?> = _pendingMemoryDeletion.asStateFlow()

    private val _pendingMemoryUpdate = MutableStateFlow<PendingMemoryUpdate?>(null)
    val pendingMemoryUpdate: StateFlow<PendingMemoryUpdate?> = _pendingMemoryUpdate.asStateFlow()

    private val _memoryImportPreview = MutableStateFlow<MemoryImportPreview?>(null)
    val memoryImportPreview: StateFlow<MemoryImportPreview?> = _memoryImportPreview.asStateFlow()

    private val _openMemoryScreenEvent = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    val openMemoryScreenEvent: StateFlow<Pair<Boolean, String?>> = _openMemoryScreenEvent.asStateFlow()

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
        refreshCallPermissionsAndSims()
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

                    is AriaLocalAction.InitiateCallQuery -> {
                        val reply = handleVoiceCallCommand(localAction.rawQuery, prefs.languageCode)
                        repository.addChatMessage("model", reply)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = reply,
                            isRequestInFlight = false
                        )
                        _openCallingScreenEvent.value = true
                        if (prefs.voiceEnabled) {
                            speakWithEngineState(reply, prefs, autoResumeAfterDone = false)
                        } else if (fromVoice) {
                            _voiceState.value = _voiceState.value.copy(engineState = VoiceEngineState.IDLE)
                        }
                        return@launch
                    }

                    is AriaLocalAction.MemoryAction -> {
                        val reply = handleMemoryCommand(
                            command = localAction.command,
                            source = if (fromVoice) MemorySource.VOICE_COMMAND else MemorySource.CHAT_COMMAND,
                            prefs = prefs
                        )
                        repository.addChatMessage("model", reply)
                        _voiceState.value = _voiceState.value.copy(
                            assistantReply = reply,
                            isRequestInFlight = false
                        )
                        if (prefs.voiceEnabled) {
                            speakWithEngineState(reply, prefs, autoResumeAfterDone = fromVoice)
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
                val memoryBundle = if (prefs.memoryEnabled) {
                    memoryRepository.retrieveContextForPrompt(clean, memoryEnabled = true, languageCode = prefs.languageCode)
                } else {
                    com.example.memory.MemoryContextBundle()
                }
                try {
                    val reply = aiAssistant.streamReply(
                        prompt = clean,
                        history = historyPairs,
                        languageCode = prefs.languageCode,
                        taskContextSummary = contextSummary,
                        memoryContext = memoryBundle.promptContextSection,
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

    // ---- Phase 08: AI-Assisted Phone Calling (Local-only contact search & explicit confirmation) ----
    fun consumeOpenCallingScreenEvent() {
        _openCallingScreenEvent.value = false
    }

    fun refreshCallPermissionsAndSims() {
        val contactsGranted = ContactsHelper.hasContactsPermission(appContext)
        val callPhoneGranted = AndroidCallManager.hasCallPhonePermission(appContext)
        val sims = AndroidCallManager.getAvailableSimOptions(appContext)
        val iso = AndroidCallManager.detectCountryIso(appContext)
        val emergency = CallCommandUtils.detectRegionalEmergencyNumber(iso)
        val history = CallHistoryStore.load(appContext)
        val current = _callState.value
        val selectedSim = current.selectedSim?.takeIf { prev -> sims.any { it.id == prev.id } }
            ?: sims.firstOrNull()

        _callState.value = current.copy(
            contactsPermissionGranted = contactsGranted,
            callPhonePermissionGranted = callPhoneGranted,
            isDefaultDialer = AndroidCallManager.isDefaultDialer(appContext),
            availableSims = sims,
            selectedSim = selectedSim,
            countryIso = iso,
            regionalEmergencyNumber = emergency,
            callHistory = history
        )
    }

    private fun handleVoiceCallCommand(rawTarget: String, languageCode: String): String {
        searchCallContacts(rawTarget)
        val lang = AppLanguage.safeParse(languageCode)
        val st = _callState.value
        return when {
            st.selectedCandidate != null && st.candidates.size == 1 -> when (lang) {
                AppLanguage.BENGALI -> "ঠিক আছে! ${st.selectedCandidate.displayName} (${st.selectedCandidate.phoneNumber})-কে কল করবো? অনুগ্রহ করে নিশ্চিত করুন।"
                AppLanguage.ARABIC -> "حسنًا! هل تريد الاتصال بـ ${st.selectedCandidate.displayName} (${st.selectedCandidate.phoneNumber})؟ يرجى التأكيد."
                AppLanguage.ENGLISH -> "Ready to call ${st.selectedCandidate.displayName} (${st.selectedCandidate.phoneNumber}). Please confirm before calling."
            }
            st.candidates.size > 1 -> when (lang) {
                AppLanguage.BENGALI -> "${st.candidates.size}টি মিল পাওয়া গেছে। কাকে কল করবেন নির্বাচন করুন।"
                AppLanguage.ARABIC -> "تم العثور على ${st.candidates.size} نتائج. اختر الشخص الذي تريد الاتصال به."
                AppLanguage.ENGLISH -> "I found ${st.candidates.size} matches for \"$rawTarget\". Please pick the exact contact and number."
            }
            !st.contactsPermissionGranted && !CallCommandUtils.isValidPhoneNumber(rawTarget) -> when (lang) {
                AppLanguage.BENGALI -> "কন্টাক্ট খোঁজার জন্য READ_CONTACTS অনুমতি দিন অথবা সরাসরি ফোন নম্বর বলুন।"
                AppLanguage.ARABIC -> "يرجى منح إذن جهات الاتصال أو إدخال رقم الهاتف مباشرة."
                AppLanguage.ENGLISH -> "Please grant Contacts permission to search \"$rawTarget\", or enter a phone number directly."
            }
            else -> when (lang) {
                AppLanguage.BENGALI -> "\"$rawTarget\" নামে কোনো কন্টাক্ট পাওয়া যায়নি। অনুগ্রহ করে নাম বা নম্বর পরীক্ষা করুন।"
                AppLanguage.ARABIC -> "لم يتم العثور على جهة اتصال باسم \"$rawTarget\"."
                AppLanguage.ENGLISH -> "No matching contact found for \"$rawTarget\". Please verify the name or enter the number."
            }
        }
    }

    fun searchCallContacts(rawQuery: String) {
        val clean = rawQuery.trim()
        refreshCallPermissionsAndSims()
        if (clean.isEmpty()) {
            _callState.value = _callState.value.copy(
                query = "",
                state = CallEngineState.IDLE,
                candidates = emptyList(),
                selectedCandidate = null,
                errorMessage = null,
                statusNotice = null
            )
            return
        }

        _callState.value = _callState.value.copy(
            query = clean,
            state = CallEngineState.CONTACT_SEARCHING,
            errorMessage = null,
            statusNotice = null
        )

        val sanitized = CallCommandUtils.sanitizePhoneNumber(clean)
        val directValidNumber = CallCommandUtils.isValidPhoneNumber(sanitized)
        val matches = if (ContactsHelper.hasContactsPermission(appContext)) {
            ContactsHelper.searchContactsLocal(appContext, clean, limit = 12)
        } else {
            emptyList()
        }

        val finalCandidates = when {
            matches.isNotEmpty() -> matches
            directValidNumber -> listOf(
                RichContactCandidate(
                    contactId = "direct_$sanitized",
                    displayName = sanitized,
                    phoneNumber = sanitized,
                    numberTypeLabel = "Direct Number"
                )
            )
            else -> emptyList()
        }

        when {
            finalCandidates.size == 1 -> {
                _callState.value = _callState.value.copy(
                    state = CallEngineState.AWAITING_CONFIRMATION,
                    candidates = finalCandidates,
                    selectedCandidate = finalCandidates.first(),
                    errorMessage = null,
                    statusNotice = null
                )
            }
            finalCandidates.size > 1 -> {
                _callState.value = _callState.value.copy(
                    state = CallEngineState.AWAITING_CONFIRMATION,
                    candidates = finalCandidates,
                    selectedCandidate = null,
                    errorMessage = null,
                    statusNotice = "Multiple matches found (${finalCandidates.size}). Please select one before calling."
                )
            }
            !ContactsHelper.hasContactsPermission(appContext) && !directValidNumber -> {
                _callState.value = _callState.value.copy(
                    state = CallEngineState.FAILED,
                    candidates = emptyList(),
                    selectedCandidate = null,
                    errorMessage = "Contacts permission is required to search by name (contacts stay on device)."
                )
            }
            else -> {
                _callState.value = _callState.value.copy(
                    state = CallEngineState.FAILED,
                    candidates = emptyList(),
                    selectedCandidate = null,
                    errorMessage = "No matching contact or valid phone number found for \"$clean\"."
                )
            }
        }
    }

    fun selectCallCandidate(candidate: RichContactCandidate) {
        _callState.value = _callState.value.copy(
            selectedCandidate = candidate,
            state = CallEngineState.AWAITING_CONFIRMATION,
            errorMessage = null,
            statusNotice = null
        )
    }

    fun selectCallSim(sim: SimSlotOption) {
        _callState.value = _callState.value.copy(selectedSim = sim)
    }

    fun confirmAndPlaceCall() {
        val current = _callState.value
        val target = current.selectedCandidate ?: run {
            _callState.value = current.copy(
                state = CallEngineState.FAILED,
                errorMessage = "Please select a contact before confirming the call."
            )
            return
        }

        val result = AndroidCallManager.initiateConfirmedCall(
            context = appContext,
            rawPhoneNumber = target.phoneNumber,
            simOption = current.selectedSim,
            preferDirectCall = true
        )
        val updatedHistory = CallHistoryStore.append(
            context = appContext,
            contactName = target.displayName,
            phoneNumber = target.phoneNumber,
            status = result.resultingState.name,
            method = result.method.label,
            simLabel = current.selectedSim?.label,
            note = result.message
        )
        _callState.value = _callState.value.copy(
            state = result.resultingState,
            lastLaunchMethod = result.method,
            statusNotice = if (result.launched) result.message else null,
            errorMessage = if (!result.launched) result.message else null,
            callHistory = updatedHistory
        )
        _statusToast.value = result.message
    }

    fun cancelCallFlow() {
        val target = _callState.value.selectedCandidate
        val updatedHistory = if (target != null) {
            CallHistoryStore.append(
                context = appContext,
                contactName = target.displayName,
                phoneNumber = target.phoneNumber,
                status = CallEngineState.CANCELLED.name,
                method = "Cancelled by user"
            )
        } else {
            _callState.value.callHistory
        }
        _callState.value = _callState.value.copy(
            state = CallEngineState.CANCELLED,
            selectedCandidate = null,
            statusNotice = "Call cancelled.",
            errorMessage = null,
            callHistory = updatedHistory
        )
    }

    fun triggerEmergencyDialer() {
        val current = _callState.value
        val result = AndroidCallManager.openEmergencyDialer(appContext, current.regionalEmergencyNumber)
        val updatedHistory = CallHistoryStore.append(
            context = appContext,
            contactName = "Emergency Dialer",
            phoneNumber = current.regionalEmergencyNumber ?: "System Dialer",
            status = result.resultingState.name,
            method = result.method.label,
            note = result.message
        )
        _callState.value = current.copy(
            state = result.resultingState,
            lastLaunchMethod = result.method,
            statusNotice = if (result.launched) result.message else null,
            errorMessage = if (!result.launched) result.message else null,
            callHistory = updatedHistory
        )
        _statusToast.value = result.message
    }

    fun redialFromHistory(entry: CallHistoryEntry) {
        val candidate = RichContactCandidate(
            contactId = "hist_${entry.id}",
            displayName = entry.contactName,
            phoneNumber = entry.phoneNumber,
            numberTypeLabel = "History"
        )
        _callState.value = _callState.value.copy(
            query = entry.contactName,
            candidates = listOf(candidate),
            selectedCandidate = candidate,
            state = CallEngineState.AWAITING_CONFIRMATION,
            errorMessage = null,
            statusNotice = null
        )
    }

    fun clearCallHistory() {
        CallHistoryStore.clear(appContext)
        _callState.value = _callState.value.copy(callHistory = emptyList())
        _statusToast.value = "LIFE AI call history cleared."
    }

    // ---- Phase 09: User-Controlled Personal Memory System ----
    fun consumeOpenMemoryScreenEvent() {
        _openMemoryScreenEvent.value = false to null
    }

    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(memoryEnabled = enabled) }
            _statusToast.value = if (enabled) {
                "Personal Memory enabled."
            } else {
                "Personal Memory disabled. Saved facts will not be used in AI context."
            }
        }
    }

    private suspend fun handleMemoryCommand(
        command: MemoryCommand,
        source: MemorySource,
        prefs: PreferencesEntity
    ): String {
        val lang = AppLanguage.safeParse(prefs.languageCode)
        return when (command) {
            is MemoryCommand.ToggleMemory -> {
                repository.updatePreferences { it.copy(memoryEnabled = command.enabled) }
                when (lang) {
                    AppLanguage.BENGALI -> if (command.enabled) "পার্সোনাল মেমোরি চালু করা হয়েছে।" else "পার্সোনাল মেমোরি বন্ধ করা হয়েছে। AI আর ব্যক্তিগত স্মৃতি ব্যবহার করবে না।"
                    AppLanguage.ARABIC -> if (command.enabled) "تم تفعيل الذاكرة الشخصية." else "تم إيقاف الذاكرة الشخصية. لن تُستخدم في سياق الذكاء الاصطناعي."
                    AppLanguage.ENGLISH -> if (command.enabled) "Personal Memory is now ON." else "Personal Memory is now OFF. Saved facts will not be sent to AI context."
                }
            }
            is MemoryCommand.ShowSaved -> {
                val all = memoryRepository.getAllMemories()
                _openMemoryScreenEvent.value = true to command.categoryId
                when (lang) {
                    AppLanguage.BENGALI -> "আপনার ${all.size}টি সংরক্ষিত স্মৃতি আছে। মেমোরি ড্যাশবোর্ড খোলা হচ্ছে।"
                    AppLanguage.ARABIC -> "لديك ${all.size} ذكريات محفوظة. يتم فتح لوحة الذاكرة."
                    AppLanguage.ENGLISH -> "You have ${all.size} saved memories. Opening your Memory Dashboard."
                }
            }
            is MemoryCommand.SaveRequest -> {
                val prepared = memoryRepository.prepareSuggestion(
                    rawContent = command.content,
                    categoryId = command.suggestedCategoryId,
                    source = source,
                    languageCode = prefs.languageCode
                )
                prepared.fold(
                    onSuccess = { suggestion ->
                        _pendingMemorySuggestion.value = suggestion
                        if (suggestion.duplicateOfId != null) {
                            when (lang) {
                                AppLanguage.BENGALI -> "অনুরূপ একটি স্মৃতি আগে থেকেই সংরক্ষিত আছে (\"${suggestion.duplicateTitle}\")। প্রতিস্থাপন করবেন?"
                                AppLanguage.ARABIC -> "توجد ذكرى مشابهة بالفعل (\"${suggestion.duplicateTitle}\"). هل تريد استبدالها؟"
                                AppLanguage.ENGLISH -> "A matching memory already exists (\"${suggestion.duplicateTitle}\"). Would you like to replace it?"
                            }
                        } else {
                            suggestion.promptMessage
                        }
                    },
                    onFailure = { err ->
                        err.localizedMessage ?: "Blocked for privacy protection."
                    }
                )
            }
            is MemoryCommand.RecallQuery -> {
                if (!prefs.memoryEnabled) {
                    return when (lang) {
                        AppLanguage.BENGALI -> "পার্সোনাল মেমোরি বর্তমানে বন্ধ আছে। চালু করলে সংরক্ষিত তথ্য খুঁজে দেখাতে পারব।"
                        AppLanguage.ARABIC -> "الذاكرة الشخصية متوقفة حاليًا. فعّلها للبحث في معلوماتك المحفوظة."
                        AppLanguage.ENGLISH -> "Personal Memory is currently disabled. Turn it on to recall saved facts."
                    }
                }
                val all = memoryRepository.getAllMemories()
                val matches = if (command.query.isBlank()) {
                    all.take(5)
                } else {
                    MemoryRetriever.search(all, command.query).take(5)
                }
                if (matches.isEmpty()) {
                    when (lang) {
                        AppLanguage.BENGALI -> "এই বিষয়ে কোনো অনুমোদিত তথ্য আমার মেমোরিতে সংরক্ষিত নেই।"
                        AppLanguage.ARABIC -> "لا توجد معلومات محفوظة عن هذا الموضوع في ذاكرتك."
                        AppLanguage.ENGLISH -> "I don't have any saved memory matching that yet."
                    }
                } else {
                    val lines = matches.joinToString("\n") { "• ${it.title}: ${it.content}" }
                    when (lang) {
                        AppLanguage.BENGALI -> "আপনার সংরক্ষিত তথ্য অনুযায়ী:\n$lines"
                        AppLanguage.ARABIC -> "بحسب معلوماتك المحفوظة:\n$lines"
                        AppLanguage.ENGLISH -> "Based on your saved memories:\n$lines"
                    }
                }
            }
            is MemoryCommand.ForgetRequest -> {
                val all = memoryRepository.getAllMemories()
                val match = if (command.targetQuery.isBlank()) {
                    all.maxByOrNull { it.updatedAtMs }
                } else {
                    MemoryRetriever.search(all, command.targetQuery).firstOrNull()
                }
                if (match == null) {
                    when (lang) {
                        AppLanguage.BENGALI -> "মুছে ফেলার মতো কোনো মিলিত স্মৃতি পাওয়া যায়নি।"
                        AppLanguage.ARABIC -> "لم يتم العثور على ذكرى مطابقة لحذفها."
                        AppLanguage.ENGLISH -> "I couldn't find a matching memory to forget."
                    }
                } else {
                    val prompt = when (lang) {
                        AppLanguage.BENGALI -> "আপনি কি \"${match.title}\" স্মৃতিটি স্থায়ীভাবে মুছে ফেলতে চান?"
                        AppLanguage.ARABIC -> "هل تريد حذف الذكرى \"${match.title}\" نهائياً؟"
                        AppLanguage.ENGLISH -> "Permanently forget \"${match.title}\"?"
                    }
                    _pendingMemoryDeletion.value = PendingMemoryDeletion(match, prompt)
                    prompt
                }
            }
            is MemoryCommand.UpdateRequest -> {
                val all = memoryRepository.getAllMemories()
                val match = if (command.targetQuery.isBlank()) {
                    all.maxByOrNull { it.updatedAtMs }
                } else {
                    MemoryRetriever.search(all, command.targetQuery).firstOrNull()
                }
                if (match == null) {
                    _openMemoryScreenEvent.value = true to null
                    when (lang) {
                        AppLanguage.BENGALI -> "কোন স্মৃতিটি পরিবর্তন করবেন বুঝতে পারিনি। মেমোরি ড্যাশবোর্ড থেকে সম্পাদনা করুন।"
                        AppLanguage.ARABIC -> "يرجى اختيار الذكرى لتعديلها من لوحة الذاكرة."
                        AppLanguage.ENGLISH -> "I couldn't identify which memory to update. Opening your Memory Dashboard so you can edit it directly."
                    }
                } else if (!command.newContent.isNullOrBlank()) {
                    val prompt = when (lang) {
                        AppLanguage.BENGALI -> "\"${match.title}\" পরিবর্তন করে \"${command.newContent}\" করবেন?"
                        AppLanguage.ARABIC -> "تحديث \"${match.title}\" إلى \"${command.newContent}\"؟"
                        AppLanguage.ENGLISH -> "Update \"${match.title}\" to \"${command.newContent}\"?"
                    }
                    _pendingMemoryUpdate.value = PendingMemoryUpdate(match, command.newContent, prompt)
                    prompt
                } else {
                    _openMemoryScreenEvent.value = true to null
                    when (lang) {
                        AppLanguage.BENGALI -> "\"${match.title}\" সম্পাদনার জন্য মেমোরি ড্যাশবোর্ড খোলা হচ্ছে।"
                        AppLanguage.ARABIC -> "جارٍ فتح لوحة الذاكرة لتعديل \"${match.title}\"."
                        AppLanguage.ENGLISH -> "Opening Memory Dashboard so you can edit \"${match.title}\"."
                    }
                }
            }
            MemoryCommand.None -> ""
        }
    }

    fun approvePendingMemorySuggestion(replaceDuplicate: Boolean = false, sensitiveConsent: Boolean = false) {
        val suggestion = _pendingMemorySuggestion.value ?: return
        viewModelScope.launch {
            val res = memoryRepository.saveMemory(
                title = suggestion.title,
                content = suggestion.content,
                categoryId = suggestion.categoryId,
                importance = suggestion.importance,
                source = MemorySource.SUGGESTION_APPROVED,
                languageCode = suggestion.languageCode,
                allowDuplicateOverwriteId = if (replaceDuplicate) suggestion.duplicateOfId else null,
                sensitiveConsentGranted = sensitiveConsent || !suggestion.requiresSensitiveConsent
            )
            res.fold(
                onSuccess = { saved ->
                    _pendingMemorySuggestion.value = null
                    val msg = "Saved to Personal Memory: \"${saved.title}\"."
                    repository.addChatMessage("model", msg)
                    _statusToast.value = msg
                },
                onFailure = { err ->
                    _statusToast.value = err.localizedMessage ?: "Failed to save memory."
                }
            )
        }
    }

    fun dismissPendingMemorySuggestion() {
        _pendingMemorySuggestion.value = null
    }

    fun confirmPendingMemoryDeletion() {
        val pending = _pendingMemoryDeletion.value ?: return
        viewModelScope.launch {
            memoryRepository.deleteMemory(pending.memory.id)
            _pendingMemoryDeletion.value = null
            val msg = "Deleted from Personal Memory: \"${pending.memory.title}\"."
            repository.addChatMessage("model", msg)
            _statusToast.value = msg
        }
    }

    fun dismissPendingMemoryDeletion() {
        _pendingMemoryDeletion.value = null
    }

    fun confirmPendingMemoryUpdate(sensitiveConsent: Boolean = false) {
        val pending = _pendingMemoryUpdate.value ?: return
        viewModelScope.launch {
            val res = memoryRepository.updateMemory(
                id = pending.existing.id,
                title = pending.existing.title,
                content = pending.proposedContent,
                categoryId = pending.existing.categoryId,
                importance = pending.existing.importance,
                sensitiveConsentGranted = sensitiveConsent
            )
            res.fold(
                onSuccess = { updated ->
                    _pendingMemoryUpdate.value = null
                    val msg = "Updated memory: \"${updated.title}\"."
                    repository.addChatMessage("model", msg)
                    _statusToast.value = msg
                },
                onFailure = { err ->
                    _statusToast.value = err.localizedMessage ?: "Update failed."
                }
            )
        }
    }

    fun dismissPendingMemoryUpdate() {
        _pendingMemoryUpdate.value = null
    }

    fun saveMemoryDirect(
        existingId: String?,
        title: String,
        content: String,
        categoryId: String,
        importance: MemoryImportance,
        sensitiveConsent: Boolean
    ) {
        viewModelScope.launch {
            val res = if (existingId == null) {
                memoryRepository.saveMemory(
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    importance = importance,
                    source = MemorySource.USER_MANUAL,
                    languageCode = preferences.value.languageCode,
                    sensitiveConsentGranted = sensitiveConsent
                )
            } else {
                memoryRepository.updateMemory(
                    id = existingId,
                    title = title,
                    content = content,
                    categoryId = categoryId,
                    importance = importance,
                    sensitiveConsentGranted = sensitiveConsent
                )
            }
            res.fold(
                onSuccess = { saved ->
                    _statusToast.value = if (existingId == null) "Saved \"${saved.title}\"." else "Updated \"${saved.title}\"."
                },
                onFailure = { err ->
                    _statusToast.value = err.localizedMessage ?: "Could not save memory."
                }
            )
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(id)
            _statusToast.value = "Memory deleted."
        }
    }

    fun deleteMemoriesBulk(ids: Collection<String>) {
        viewModelScope.launch {
            memoryRepository.deleteMemoriesBulk(ids)
            _statusToast.value = "Deleted ${ids.size} memories."
        }
    }

    fun createCustomMemoryCategory(name: String) {
        viewModelScope.launch {
            val res = memoryRepository.createCustomCategory(name)
            res.fold(
                onSuccess = { cat -> _statusToast.value = "Created category \"${cat.name}\"." },
                onFailure = { err -> _statusToast.value = err.localizedMessage ?: "Could not create category." }
            )
        }
    }

    suspend fun exportMemoriesJson(): String {
        val (json, count) = memoryRepository.exportJson()
        repository.updatePreferences {
            it.copy(
                lastMemoryBackupAtMs = System.currentTimeMillis(),
                lastMemoryBackupCount = count
            )
        }
        return json
    }

    fun previewMemoryImport(rawJson: String) {
        viewModelScope.launch {
            val res = memoryRepository.previewImport(rawJson)
            res.fold(
                onSuccess = { preview -> _memoryImportPreview.value = preview },
                onFailure = { err -> _statusToast.value = "Import failed: ${err.localizedMessage}" }
            )
        }
    }

    fun confirmMemoryImport(replaceDuplicates: Boolean) {
        val preview = _memoryImportPreview.value ?: return
        viewModelScope.launch {
            val res = memoryRepository.applyImport(preview, replaceDuplicates)
            _memoryImportPreview.value = null
            res.fold(
                onSuccess = { count -> _statusToast.value = "Imported $count memories." },
                onFailure = { err -> _statusToast.value = "Import failed: ${err.localizedMessage}" }
            )
        }
    }

    fun dismissMemoryImportPreview() {
        _memoryImportPreview.value = null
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
