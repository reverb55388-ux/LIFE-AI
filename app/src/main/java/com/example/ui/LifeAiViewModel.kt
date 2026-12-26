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
        viewModelScope.launch { repository.updatePreferences { it.copy(languageCode = code) } }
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
        viewModelScope.launch {
            if (enabled) {
                val hasMic = ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    _statusToast.value = "Grant Microphone permission first."
                    return@launch
                }
                AriaVoiceService.start(appContext)
                repository.updatePreferences { it.copy(alwaysListeningEnabled = true) }
                _statusToast.value = "ARIA Always-Ready Service started."
            } else {
                AriaVoiceService.stop(appContext)
                repository.updatePreferences { it.copy(alwaysListeningEnabled = false) }
                _statusToast.value = "ARIA Always-Ready Service paused."
            }
        }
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
        voiceManager.speak(
            text = sample,
            languageCode = prefs.languageCode,
            voiceGender = prefs.voiceGender,
            speed = prefs.ttsSpeed,
            pitch = prefs.ttsPitch
        )
    }

    fun startVoiceInput(onResult: (String) -> Unit) {
        val prefs = preferences.value
        _isListening.value = true
        voiceManager.startListening(
            languageCode = prefs.languageCode,
            onResult = { text ->
                _isListening.value = false
                onResult(text)
            },
            onError = { err ->
                _isListening.value = false
                _statusToast.value = err
            }
        )
    }

    fun stopVoiceInput() {
        _isListening.value = false
        voiceManager.stopListening()
    }

    // ARIA Brain + Hybrid Local/Cloud Assistant
    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val prefs = preferences.value
        val currentTasks = tasks.value

        viewModelScope.launch {
            repository.addChatMessage("user", clean)

            when (val localAction = AriaCommandBrain.processUserInput(clean, currentTasks, prefs.languageCode)) {
                is AriaLocalAction.DirectReply -> {
                    repository.addChatMessage("model", localAction.responseText)
                    if (localAction.speak && prefs.voiceEnabled) {
                        voiceManager.speak(
                            localAction.responseText,
                            prefs.languageCode,
                            prefs.voiceGender,
                            prefs.ttsSpeed,
                            prefs.ttsPitch
                        )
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
                    if (prefs.voiceEnabled) {
                        voiceManager.speak(
                            msg,
                            prefs.languageCode,
                            prefs.voiceGender,
                            prefs.ttsSpeed,
                            prefs.ttsPitch
                        )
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
                    }
                )
                if (reply.isNotBlank()) {
                    repository.addChatMessage("model", reply)
                    _aiChatState.value = AiChatState.Idle
                    if (prefs.voiceEnabled) {
                        voiceManager.speak(
                            reply,
                            prefs.languageCode,
                            prefs.voiceGender,
                            prefs.ttsSpeed,
                            prefs.ttsPitch
                        )
                    }
                } else {
                    _aiChatState.value = AiChatState.Error("Empty AI response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("LifeAiVM", "AI chat timed out", e)
                _aiChatState.value = AiChatState.Error("Request timed out. Offline commands still work anytime.")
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
        voiceManager.shutdown()
        super.onCleared()
    }
}
