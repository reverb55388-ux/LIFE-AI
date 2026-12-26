package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.EventEntity
import com.example.data.HabitEntity
import com.example.data.NoteEntity
import com.example.data.RoutineEntity
import com.example.data.TaskEntity
import com.example.data.copyForLanguage
import com.example.reminder.AlarmScheduler
import com.example.reminder.AriaVoiceService
import com.example.reminder.CallReminderActivity
import com.example.ui.LifeAiViewModel
import com.example.ui.components.AiAssistantSheet
import com.example.ui.components.RoutineEditorDialog
import com.example.ui.components.TaskEditorDialog
import com.example.ui.screens.AiCallingScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MemoryDashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.LifeAiTheme
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.NavyVoid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val launchActionState = mutableStateOf<String?>(null)
    private val wakeTriggeredState = mutableStateOf(false)
    private val wakeReplySpokenState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check setup with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)
        AlarmScheduler.ensureChannels(this)
        launchActionState.value = intent?.action
        wakeTriggeredState.value = intent?.getBooleanExtra(AriaVoiceService.EXTRA_WAKE_WORD_TRIGGERED, false) == true
        wakeReplySpokenState.value = intent?.getBooleanExtra(AriaVoiceService.EXTRA_WAKE_REPLY_SPOKEN, false) == true

        enableEdgeToEdge()
        setContent {
            LifeAiRootApp(
                launchAction = launchActionState.value,
                wakeTriggered = wakeTriggeredState.value,
                wakeReplySpoken = wakeReplySpokenState.value,
                onConsumeLaunchAction = {
                    launchActionState.value = null
                    wakeTriggeredState.value = false
                    wakeReplySpokenState.value = false
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchActionState.value = intent.action
        wakeTriggeredState.value = intent.getBooleanExtra(AriaVoiceService.EXTRA_WAKE_WORD_TRIGGERED, false)
        wakeReplySpokenState.value = intent.getBooleanExtra(AriaVoiceService.EXTRA_WAKE_REPLY_SPOKEN, false)
    }
}

private data class NavTab(val index: Int, val label: String, val icon: ImageVector, val tag: String)

@Composable
fun LifeAiRootApp(
    launchAction: String? = null,
    wakeTriggered: Boolean = false,
    wakeReplySpoken: Boolean = false,
    onConsumeLaunchAction: () -> Unit = {},
    viewModel: LifeAiViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
    val smartPlanState by viewModel.smartPlanState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val wakeState by viewModel.wakeState.collectAsStateWithLifecycle()
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val openCallingEvent by viewModel.openCallingScreenEvent.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val pendingHealthProposal by viewModel.pendingHealthProposal.collectAsStateWithLifecycle()
    val pendingMessageDraft by viewModel.pendingMessageDraft.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val memoryCategories by viewModel.memoryCategories.collectAsStateWithLifecycle()
    val memoryBackupStatus by viewModel.memoryBackupStatus.collectAsStateWithLifecycle()
    val pendingMemorySuggestion by viewModel.pendingMemorySuggestion.collectAsStateWithLifecycle()
    val pendingMemoryDeletion by viewModel.pendingMemoryDeletion.collectAsStateWithLifecycle()
    val pendingMemoryUpdate by viewModel.pendingMemoryUpdate.collectAsStateWithLifecycle()
    val memoryImportPreview by viewModel.memoryImportPreview.collectAsStateWithLifecycle()
    val openMemoryEvent by viewModel.openMemoryScreenEvent.collectAsStateWithLifecycle()

    val focusTotalSeconds by viewModel.focusTotalSeconds.collectAsStateWithLifecycle()
    val focusRemainingSeconds by viewModel.focusRemainingSeconds.collectAsStateWithLifecycle()
    val focusRunning by viewModel.focusRunning.collectAsStateWithLifecycle()
    val focusBreakMode by viewModel.focusBreakMode.collectAsStateWithLifecycle()

    val copy = remember(prefs.languageCode) { copyForLanguage(prefs.languageCode) }
    val isDark = prefs.themeMode != "LIGHT"

    var showSplash by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var tasksInitialSection by remember { mutableIntStateOf(0) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showVoiceScreen by remember { mutableStateOf(false) }
    var showCallingScreen by remember { mutableStateOf(false) }
    var showMemoryScreen by remember { mutableStateOf(false) }
    var memoryInitialCategory by remember { mutableStateOf<String?>(null) }
    var aiSheetMode by remember { mutableIntStateOf(0) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var taskDefaultDateMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineEntity?>(null) }

    LaunchedEffect(Unit) {
        delay(850L)
        showSplash = false
    }

    LaunchedEffect(openCallingEvent) {
        if (openCallingEvent) {
            showAiSheet = false
            showVoiceScreen = false
            showCallingScreen = true
            viewModel.consumeOpenCallingScreenEvent()
        }
    }

    LaunchedEffect(openMemoryEvent) {
        if (openMemoryEvent.first) {
            showAiSheet = false
            showVoiceScreen = false
            memoryInitialCategory = openMemoryEvent.second
            showMemoryScreen = true
            viewModel.consumeOpenMemoryScreenEvent()
        }
    }

    LaunchedEffect(launchAction, wakeTriggered) {
        when (launchAction) {
            AriaVoiceService.ACTION_OPEN_ARIA, Intent.ACTION_ASSIST -> {
                showAiSheet = false
                showVoiceScreen = true
                showSplash = false
                if (wakeTriggered) {
                    viewModel.handleWakeWordTrigger(alreadySpoken = wakeReplySpoken)
                }
                onConsumeLaunchAction()
            }
            "com.aistudio.lifeai.ACTION_NEW_TASK" -> {
                editingTask = null
                taskDefaultDateMs = System.currentTimeMillis()
                showTaskDialog = true
                showSplash = false
                onConsumeLaunchAction()
            }
            "com.aistudio.lifeai.ACTION_SMART_PLAN" -> {
                aiSheetMode = 1
                showAiSheet = true
                showSplash = false
                onConsumeLaunchAction()
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.postToast(if (granted) "Notifications enabled." else "Notifications permission denied.")
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.postToast("Backup exported successfully.")
                } catch (e: Exception) {
                    viewModel.postToast("Export failed: ${e.localizedMessage}")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    }.orEmpty()
                    viewModel.importBackupJson(content)
                } catch (e: Exception) {
                    viewModel.postToast("Import failed: ${e.localizedMessage}")
                }
            }
        }
    }

    val exportMemoryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportMemoriesJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.postToast("Personal memories exported successfully.")
                } catch (e: Exception) {
                    viewModel.postToast("Memory export failed: ${e.localizedMessage}")
                }
            }
        }
    }

    val importMemoryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = context.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    }.orEmpty()
                    viewModel.previewMemoryImport(content)
                } catch (e: Exception) {
                    viewModel.postToast("Memory import failed: ${e.localizedMessage}")
                }
            }
        }
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    val tabs = remember(copy) {
        listOf(
            NavTab(0, copy.navHome, Icons.Rounded.Home, "nav_home"),
            NavTab(1, copy.navCalendar, Icons.Rounded.CalendarMonth, "nav_calendar"),
            NavTab(2, copy.navTasks, Icons.Rounded.CheckCircle, "nav_tasks"),
            NavTab(3, copy.navReports, Icons.Rounded.BarChart, "nav_reports"),
            NavTab(4, copy.navSettings, Icons.Rounded.Settings, "nav_settings")
        )
    }

    val openCallPreview = {
        val next = tasks.firstOrNull { !it.completed }
        val intent = Intent(context, CallReminderActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ENTITY_ID, next?.id ?: "preview")
            putExtra(AlarmScheduler.EXTRA_TITLE, next?.title ?: "ফজরের নামাজ")
            putExtra(AlarmScheduler.EXTRA_SUBTITLE, next?.description?.ifBlank { copy.incomingReminder } ?: copy.incomingReminder)
        }
        context.startActivity(intent)
    }

    BackHandler(enabled = showTaskDialog || showRoutineDialog || showMemoryScreen || showCallingScreen || showVoiceScreen || showAiSheet || selectedTab != 0) {
        when {
            showTaskDialog -> showTaskDialog = false
            showRoutineDialog -> showRoutineDialog = false
            showMemoryScreen -> showMemoryScreen = false
            showCallingScreen -> showCallingScreen = false
            showVoiceScreen -> {
                viewModel.cancelVoiceSession()
                showVoiceScreen = false
            }
            showAiSheet -> showAiSheet = false
            selectedTab != 0 -> selectedTab = 0
        }
    }

    LifeAiTheme(themeMode = prefs.themeMode, languageCode = prefs.languageCode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 640.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            aiSheetMode = 0
                            showAiSheet = true
                        },
                        containerColor = LifeBluePrimary,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.testTag("fab_ai_assistant")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = copy.aiAssistant)
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab.index,
                                    onClick = {
                                        if (tab.index == 2) tasksInitialSection = 0
                                        selectedTab = tab.index
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            tabs.forEach { tab ->
                                NavigationRailItem(
                                    selected = selectedTab == tab.index,
                                    onClick = {
                                        if (tab.index == 2) tasksInitialSection = 0
                                        selectedTab = tab.index
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                copy = copy,
                                tasks = tasks,
                                displayName = prefs.displayName.ifBlank { currentUser?.displayName.orEmpty() },
                                isDark = isDark,
                                isSignedIn = currentUser != null,
                                pendingSyncCount = pendingSyncCount,
                                onToggleTheme = { viewModel.cycleDarkLight() },
                                onOpenAiChat = {
                                    aiSheetMode = 0
                                    showAiSheet = true
                                },
                                onOpenSmartScheduler = {
                                    aiSheetMode = 1
                                    showAiSheet = true
                                },
                                onAddTask = {
                                    editingTask = null
                                    taskDefaultDateMs = System.currentTimeMillis()
                                    showTaskDialog = true
                                },
                                onToggleTask = { viewModel.toggleTask(it) },
                                onEditTask = {
                                    editingTask = it
                                    showTaskDialog = true
                                },
                                onViewAllTasks = {
                                    tasksInitialSection = 0
                                    selectedTab = 2
                                },
                                onOpenHabits = {
                                    tasksInitialSection = 2
                                    selectedTab = 2
                                },
                                onOpenFocusMode = {
                                    tasksInitialSection = 3
                                    selectedTab = 2
                                },
                                onPreviewCallReminder = openCallPreview,
                                onOpenVoiceAssistant = {
                                    showVoiceScreen = true
                                },
                                onOpenAiCalling = {
                                    viewModel.refreshCallPermissionsAndSims()
                                    showCallingScreen = true
                                },
                                onOpenMemory = {
                                    memoryInitialCategory = null
                                    showMemoryScreen = true
                                }
                            )

                            1 -> CalendarScreen(
                                copy = copy,
                                tasks = tasks,
                                routines = routines,
                                onToggleTask = { viewModel.toggleTask(it) },
                                onEditTask = {
                                    editingTask = it
                                    showTaskDialog = true
                                },
                                onAddTaskForDate = { ms ->
                                    editingTask = null
                                    taskDefaultDateMs = ms
                                    showTaskDialog = true
                                }
                            )

                            2 -> TasksScreen(
                                copy = copy,
                                tasks = tasks,
                                routines = routines,
                                habits = habits,
                                notes = notes,
                                events = events,
                                initialSection = tasksInitialSection,
                                focusTotalSeconds = focusTotalSeconds,
                                focusRemainingSeconds = focusRemainingSeconds,
                                focusRunning = focusRunning,
                                focusBreakMode = focusBreakMode,
                                onToggleTask = { viewModel.toggleTask(it) },
                                onEditTask = {
                                    editingTask = it
                                    showTaskDialog = true
                                },
                                onAddTask = {
                                    editingTask = null
                                    taskDefaultDateMs = System.currentTimeMillis()
                                    showTaskDialog = true
                                },
                                onToggleRoutine = { r ->
                                    viewModel.saveRoutine(r.copy(active = !r.active))
                                },
                                onEditRoutine = {
                                    editingRoutine = it
                                    showRoutineDialog = true
                                },
                                onAddRoutine = {
                                    editingRoutine = null
                                    showRoutineDialog = true
                                },
                                onAddHabit = { title, target ->
                                    viewModel.saveHabit(HabitEntity(id = "", title = title, targetPerDay = target))
                                },
                                onIncrementHabit = { viewModel.incrementHabit(it) },
                                onDeleteHabit = { viewModel.deleteHabit(it) },
                                onSelectFocusPreset = { mins, isBreak -> viewModel.selectFocusPreset(mins, isBreak) },
                                onToggleFocus = { viewModel.toggleFocusTimer() },
                                onResetFocus = { viewModel.resetFocusTimer() },
                                onAddNote = { title, body ->
                                    viewModel.saveNote(NoteEntity(id = "", title = title, body = body))
                                },
                                onDeleteNote = { viewModel.deleteNote(it) },
                                onAddEvent = { title, type, epochMs ->
                                    viewModel.saveEvent(EventEntity(id = "", title = title, eventType = type.name, eventEpochMs = epochMs))
                                },
                                onDeleteEvent = { viewModel.deleteEvent(it) }
                            )

                            3 -> ReportsScreen(
                                copy = copy,
                                tasks = tasks,
                                habits = habits
                            )

                            4 -> SettingsScreen(
                                copy = copy,
                                prefs = prefs,
                                currentUser = currentUser,
                                pendingSyncCount = pendingSyncCount,
                                syncState = syncState,
                                onLanguageChange = { viewModel.updateLanguage(it) },
                                onThemeChange = { viewModel.updateThemeMode(it) },
                                onVoiceGenderChange = { viewModel.updateVoiceGender(it) },
                                onVoiceEnabledChange = { viewModel.updateVoiceEnabled(it) },
                                onVoiceSpeedChange = { viewModel.updateVoiceSpeed(it) },
                                onVoicePitchChange = { viewModel.updateVoicePitch(it) },
                                onAlwaysListeningChange = { viewModel.updateAlwaysListening(it) },
                                onTestVoice = { viewModel.speakPreview() },
                                onSyncNow = { viewModel.triggerSync() },
                                onExportBackup = {
                                    exportBackupLauncher.launch("life_ai_backup.json")
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onRequestNotificationPerm = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.postToast("Notifications are already enabled.")
                                    }
                                },
                                onPreviewCallReminder = openCallPreview,
                                onAuthMessage = { viewModel.postToast(it) },
                                wakeState = wakeState,
                                onWakeWordToggle = { viewModel.setWakeWordEnabled(it) },
                                onWakeWordSensitivityChange = { viewModel.setWakeWordSensitivity(it) },
                                onStartWakeService = { viewModel.startWakeWordService() },
                                onStopWakeService = { viewModel.stopWakeWordService() },
                                onRefreshWakeStatus = { viewModel.refreshWakeWordStatus() },
                                onOpenMemoryDashboard = {
                                    memoryInitialCategory = null
                                    showMemoryScreen = true
                                },
                                onMemoryEnabledChange = { viewModel.setMemoryEnabled(it) }
                            )
                        }
                    }
                }
            }

            if (showAiSheet) {
                AiAssistantSheet(
                    copy = copy,
                    messages = chatMessages,
                    chatState = aiChatState,
                    planState = smartPlanState,
                    healthProposal = pendingHealthProposal,
                    messageDraft = pendingMessageDraft,
                    isListening = isListening,
                    initialMode = aiSheetMode,
                    onDismiss = { showAiSheet = false },
                    onSendMessage = { viewModel.sendAiMessage(it) },
                    onClearChat = { viewModel.clearAiChat() },
                    onSpeakText = { viewModel.speakPreview(it) },
                    onStartVoice = { cb -> viewModel.startVoiceInput(cb) },
                    onStopVoice = { viewModel.stopVoiceInput() },
                    onGeneratePlan = { viewModel.generateSmartPlan(it) },
                    onApplyPlan = { viewModel.applySmartPlan(it) },
                    onConfirmHealthProposal = { viewModel.confirmHealthAdjustment() },
                    onDismissHealthProposal = { viewModel.dismissHealthAdjustment() },
                    onUpdateMessageDraft = { viewModel.updateMessageDraft(it) },
                    onLaunchMessageDraft = { viewModel.launchMessageDraft() },
                    onDismissMessageDraft = { viewModel.dismissMessageDraft() },
                    onOpenVoiceScreen = {
                        showAiSheet = false
                        showVoiceScreen = true
                    },
                    memorySuggestion = pendingMemorySuggestion,
                    memoryDeletion = pendingMemoryDeletion,
                    memoryUpdate = pendingMemoryUpdate,
                    onApproveMemorySuggestion = { replaceDup, sensitiveConsent ->
                        viewModel.approvePendingMemorySuggestion(replaceDup, sensitiveConsent)
                    },
                    onDismissMemorySuggestion = { viewModel.dismissPendingMemorySuggestion() },
                    onConfirmMemoryDeletion = { viewModel.confirmPendingMemoryDeletion() },
                    onDismissMemoryDeletion = { viewModel.dismissPendingMemoryDeletion() },
                    onConfirmMemoryUpdate = { viewModel.confirmPendingMemoryUpdate() },
                    onDismissMemoryUpdate = { viewModel.dismissPendingMemoryUpdate() },
                    onOpenMemoryDashboard = {
                        showAiSheet = false
                        memoryInitialCategory = null
                        showMemoryScreen = true
                    }
                )
            }

            if (showVoiceScreen) {
                VoiceAssistantScreen(
                    copy = copy,
                    prefs = prefs,
                    voiceState = voiceState,
                    onBack = { showVoiceScreen = false },
                    onOpenChat = {
                        showVoiceScreen = false
                        aiSheetMode = 0
                        showAiSheet = true
                    },
                    onRefreshCapabilities = { viewModel.refreshVoiceCapabilities() },
                    onStartConversation = { viewModel.startVoiceConversation() },
                    onStopListeningAndSubmit = { viewModel.stopListeningAndSubmit() },
                    onCancelSession = { viewModel.cancelVoiceSession() },
                    onStopPlayback = { viewModel.stopVoicePlayback() },
                    onRetryTurn = { viewModel.retryLastVoiceTurn() },
                    onSendTextFallback = { viewModel.sendAiMessage(it, fromVoice = true) },
                    onReplayText = { viewModel.speakPreview(it) },
                    onLanguageChange = { viewModel.updateLanguage(it) },
                    onVoiceEnabledChange = { viewModel.updateVoiceEnabled(it) },
                    onVoiceGenderChange = { viewModel.updateVoiceGender(it) },
                    onSelectInstalledVoice = { viewModel.selectInstalledVoice(it) },
                    onVoiceSpeedChange = { viewModel.updateVoiceSpeed(it) },
                    onVoicePitchChange = { viewModel.updateVoicePitch(it) },
                    onContinuousTurnChange = { viewModel.setVoiceContinuousTurn(it) },
                    onTestVoice = { viewModel.speakPreview() },
                    wakeState = wakeState,
                    onStopWakeService = { viewModel.stopWakeWordService() },
                    onVoiceScreenForegroundChanged = { viewModel.setVoiceScreenForeground(it) }
                )
            }

            if (showCallingScreen) {
                AiCallingScreen(
                    languageCode = prefs.languageCode,
                    callState = callState,
                    onBack = { showCallingScreen = false },
                    onRefreshPermissions = { viewModel.refreshCallPermissionsAndSims() },
                    onSearch = { viewModel.searchCallContacts(it) },
                    onStartVoiceCallCommand = {
                        showCallingScreen = false
                        showVoiceScreen = true
                        viewModel.startVoiceConversation()
                    },
                    onSelectCandidate = { viewModel.selectCallCandidate(it) },
                    onSelectSim = { viewModel.selectCallSim(it) },
                    onConfirmCall = { viewModel.confirmAndPlaceCall() },
                    onCancelCall = { viewModel.cancelCallFlow() },
                    onEmergencyConfirmed = { viewModel.triggerEmergencyDialer() },
                    onRedialHistory = { viewModel.redialFromHistory(it) },
                    onClearHistory = { viewModel.clearCallHistory() }
                )
            }

            if (showMemoryScreen) {
                MemoryDashboardScreen(
                    languageCode = prefs.languageCode,
                    memoryEnabled = prefs.memoryEnabled,
                    memories = memories,
                    categories = memoryCategories,
                    backupStatus = memoryBackupStatus,
                    importPreview = memoryImportPreview,
                    initialCategoryFilter = memoryInitialCategory,
                    onBack = { showMemoryScreen = false },
                    onToggleMemoryEnabled = { viewModel.setMemoryEnabled(it) },
                    onSaveMemory = { id, title, content, catId, imp, consent ->
                        viewModel.saveMemoryDirect(id, title, content, catId, imp, consent)
                    },
                    onDeleteMemory = { viewModel.deleteMemory(it) },
                    onDeleteMemoriesBulk = { viewModel.deleteMemoriesBulk(it) },
                    onCreateCategory = { viewModel.createCustomMemoryCategory(it) },
                    onExportMemories = {
                        exportMemoryLauncher.launch("life_ai_memories.json")
                    },
                    onImportMemories = {
                        importMemoryLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onConfirmImport = { replaceDup -> viewModel.confirmMemoryImport(replaceDup) },
                    onDismissImportPreview = { viewModel.dismissMemoryImportPreview() }
                )
            }

            if (showTaskDialog) {
                TaskEditorDialog(
                    initialTask = editingTask,
                    defaultDateMs = taskDefaultDateMs,
                    copy = copy,
                    onDismiss = { showTaskDialog = false },
                    onSave = { task ->
                        viewModel.saveTask(task)
                        showTaskDialog = false
                    },
                    onDelete = { task ->
                        viewModel.deleteTask(task)
                        showTaskDialog = false
                    }
                )
            }

            if (showRoutineDialog) {
                RoutineEditorDialog(
                    initialRoutine = editingRoutine,
                    copy = copy,
                    onDismiss = { showRoutineDialog = false },
                    onSave = { rtn ->
                        viewModel.saveRoutine(rtn)
                        showRoutineDialog = false
                    },
                    onDelete = { rtn ->
                        viewModel.deleteRoutine(rtn)
                        showRoutineDialog = false
                    }
                )
            }

            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF0A2458), NavyVoid))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.life_ai_icon_1798184428551),
                            contentDescription = copy.appName,
                            modifier = Modifier
                                .size(110.dp)
                                .clip(RoundedCornerShape(28.dp))
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = copy.appName,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = copy.tagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LifeCyanAccent
                        )
                    }
                }
            }
        }
    }
}
