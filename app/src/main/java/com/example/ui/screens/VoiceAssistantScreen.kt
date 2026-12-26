package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AppLanguage
import com.example.data.LocalizedCopy
import com.example.data.PreferencesEntity
import com.example.data.VoiceGender
import com.example.reminder.TtsLanguageStatus
import com.example.reminder.VoiceEngineState
import com.example.reminder.VoiceSessionUiState
import com.example.reminder.WakeWordUiState
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBlueDeep
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import com.example.ui.theme.LifeViolet
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    copy: LocalizedCopy,
    prefs: PreferencesEntity,
    voiceState: VoiceSessionUiState,
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    onRefreshCapabilities: () -> Unit,
    onStartConversation: () -> Unit,
    onStopListeningAndSubmit: () -> Unit,
    onCancelSession: () -> Unit,
    onStopPlayback: () -> Unit,
    onRetryTurn: () -> Unit,
    onSendTextFallback: (String) -> Unit,
    onReplayText: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onVoiceEnabledChange: (Boolean) -> Unit,
    onVoiceGenderChange: (String) -> Unit,
    onSelectInstalledVoice: (String?) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onContinuousTurnChange: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    wakeState: WakeWordUiState = WakeWordUiState(),
    onStopWakeService: () -> Unit = {},
    onVoiceScreenForegroundChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val voiceCopy = remember(prefs.languageCode) { voiceCopyForLanguage(prefs.languageCode) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var micDeniedOnce by remember { mutableStateOf(false) }
    var textFallback by remember { mutableStateOf("") }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            micDeniedOnce = false
            onStartConversation()
        } else {
            micDeniedOnce = true
        }
    }

    LaunchedEffect(Unit) {
        onRefreshCapabilities()
    }

    val currentEngineState by rememberUpdatedState(voiceState.engineState)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                onVoiceScreenForegroundChanged(true)
                onRefreshCapabilities()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                onVoiceScreenForegroundChanged(false)
                // Release active mic session cleanly when user leaves the screen (no background recording)
                if (currentEngineState == VoiceEngineState.LISTENING) {
                    onCancelSession()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onVoiceScreenForegroundChanged(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openAppSettings = {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    val openTtsSettings = {
        try {
            context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    val backdropBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF061229),
                MaterialTheme.colorScheme.background,
                Color(0xFF091B3A)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFEAF3FF),
                MaterialTheme.colorScheme.background,
                Color(0xFFF6FAFF)
            )
        )
    }

    val stateLabel = when (voiceState.engineState) {
        VoiceEngineState.IDLE -> voiceCopy.stateIdle
        VoiceEngineState.LISTENING -> voiceCopy.stateListening
        VoiceEngineState.PROCESSING -> voiceCopy.stateProcessing
        VoiceEngineState.SPEAKING -> voiceCopy.stateSpeaking
        VoiceEngineState.ERROR -> voiceCopy.stateError
        VoiceEngineState.UNAVAILABLE -> voiceCopy.stateUnavailable
    }

    val stateAccent = when (voiceState.engineState) {
        VoiceEngineState.IDLE -> LifeBluePrimary
        VoiceEngineState.LISTENING -> LifeCyanAccent
        VoiceEngineState.PROCESSING -> LifeViolet
        VoiceEngineState.SPEAKING -> LifeEmerald
        VoiceEngineState.ERROR -> LifeCoral
        VoiceEngineState.UNAVAILABLE -> LifeAmber
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("voice_assistant_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // 1. Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        onCancelSession()
                        onBack()
                    },
                    modifier = Modifier.testTag("voice_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = copy.cancel,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = voiceCopy.screenTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = voiceCopy.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.testTag("voice_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = voiceCopy.voiceSettingsTitle,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2. Scrollable Hero Avatar, Waveform, Transcript & Status Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(Modifier.height(4.dp))

                // Honest State Pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = stateAccent.copy(alpha = if (isDark) 0.18f else 0.14f),
                    modifier = Modifier
                        .border(1.dp, stateAccent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .testTag("voice_state_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(stateAccent, CircleShape)
                        )
                        Text(
                            text = stateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = stateAccent
                        )
                    }
                }

                // Honest Wake Word / Background Listening Banner (Phase 07)
                WakeWordStatusBanner(
                    languageCode = prefs.languageCode,
                    wakeState = wakeState,
                    onStopListening = onStopWakeService
                )

                // ARIA Avatar Listening Orb (reactive strictly to real state / RMS)
                AriaVoiceAvatarHub(
                    state = voiceState.engineState,
                    rmsLevel = voiceState.rmsLevel,
                    accent = stateAccent,
                    isDark = isDark
                )

                // Honest RMS-driven Waveform Visualizer
                VoiceWaveformVisualizer(
                    state = voiceState.engineState,
                    rmsHistory = voiceState.rmsHistory,
                    accent = stateAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 8.dp)
                )

                // STT Service Unavailable Notice (when device has no recognizer)
                if (!voiceState.sttServiceAvailable) {
                    Surface(
                        color = LifeAmber.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_stt_unavailable_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.MicOff, null, tint = LifeAmber)
                            Text(
                                text = voiceCopy.sttUnavailableNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Runtime Microphone Permission Card
                if (!hasMicPermission && voiceState.sttServiceAvailable) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_permission_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Security, null, tint = LifeCyanAccent)
                                Text(
                                    text = voiceCopy.micPermissionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = voiceCopy.micPermissionBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("voice_grant_mic_button")
                                ) {
                                    Text(voiceCopy.grantMic)
                                }
                                if (micDeniedOnce) {
                                    OutlinedButton(
                                        onClick = openAppSettings,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(voiceCopy.openAppSettings)
                                    }
                                }
                            }
                        }
                    }
                }

                // Error Banner with Retry
                if (!voiceState.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = stateAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, stateAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .testTag("voice_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = stateAccent)
                            Text(
                                text = voiceState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (voiceState.errorRetryable) {
                                TextButton(
                                    onClick = onRetryTurn,
                                    modifier = Modifier.testTag("voice_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(voiceCopy.retry)
                                }
                            }
                        }
                    }
                }

                // Live Recognized Transcript Card
                val displayedUserText = when {
                    voiceState.engineState == VoiceEngineState.LISTENING && voiceState.partialTranscript.isNotBlank() ->
                        voiceState.partialTranscript
                    voiceState.engineState == VoiceEngineState.LISTENING -> voiceCopy.listeningHint
                    voiceState.finalTranscript.isNotBlank() -> voiceState.finalTranscript
                    else -> ""
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (displayedUserText.isNotEmpty()) voiceCopy.youSaid else voiceCopy.screenTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = displayedUserText.ifEmpty { voiceCopy.emptyTranscriptHint },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (displayedUserText.isNotEmpty()) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // ARIA Response Card
                if (voiceState.assistantReply.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = LifeBluePrimary.copy(alpha = if (isDark) 0.16f else 0.10f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                LifeCyanAccent.copy(alpha = 0.30f),
                                RoundedCornerShape(20.dp)
                            )
                            .testTag("voice_reply_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = LifeCyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = voiceCopy.ariaReply,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LifeCyanAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (voiceState.engineState == VoiceEngineState.SPEAKING) {
                                        IconButton(
                                            onClick = onStopPlayback,
                                            modifier = Modifier.testTag("voice_stop_tts_button")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Stop,
                                                contentDescription = voiceCopy.stopPlayback,
                                                tint = LifeCoral,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onReplayText(voiceState.assistantReply) },
                                            modifier = Modifier.testTag("voice_replay_button")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = voiceCopy.replayResponse,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = voiceState.assistantReply,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Multilingual Selector Chips with honest TTS availability dot
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = prefs.languageCode == lang.code
                        val availability = voiceState.ttsAvailability[lang.code]
                        val dotColor = when (availability?.ttsStatus) {
                            TtsLanguageStatus.INSTALLED -> LifeEmerald
                            TtsLanguageStatus.MISSING_DATA, TtsLanguageStatus.NOT_SUPPORTED -> LifeAmber
                            else -> MaterialTheme.colorScheme.outline
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onLanguageChange(lang.code) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(dotColor, CircleShape)
                                )
                            },
                            label = {
                                Text(
                                    text = lang.nativeLabel,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("voice_lang_${lang.code}")
                        )
                    }
                }

                // Privacy & Phase 06 Boundary Notice
                Text(
                    text = "${voiceCopy.privacyFooter}\n${voiceCopy.phaseBoundaryNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(4.dp))
            }

            // 3. Bottom Primary Controls & Text Fallback
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Left action: Voice Settings
                    OutlinedButton(
                        onClick = { showSettingsSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("voice_bottom_settings")
                    ) {
                        Icon(Icons.Rounded.Settings, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(copy.preferences, maxLines = 1)
                    }

                    // Center Primary Mic / Stop Orb Button
                    val micActive = voiceState.engineState == VoiceEngineState.LISTENING
                    val speakingActive = voiceState.engineState == VoiceEngineState.SPEAKING
                    val processingActive = voiceState.engineState == VoiceEngineState.PROCESSING
                    val micBgBrush = when {
                        micActive -> Brush.linearGradient(listOf(LifeCoral, Color(0xFFFF7A59)))
                        speakingActive -> Brush.linearGradient(listOf(LifeEmerald, LifeCyanAccent))
                        processingActive -> Brush.linearGradient(listOf(LifeViolet, LifeBluePrimary))
                        else -> Brush.linearGradient(listOf(LifeBlueDeep, LifeBluePrimary, LifeCyanAccent))
                    }
                    val micContentDesc = when {
                        micActive -> voiceCopy.tapToStop
                        speakingActive -> voiceCopy.stopPlayback
                        else -> voiceCopy.tapToSpeak
                    }

                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(micBgBrush)
                            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .semantics { contentDescription = micContentDesc }
                            .clickable(enabled = !processingActive) {
                                when {
                                    micActive -> onStopListeningAndSubmit()
                                    speakingActive -> onStopPlayback()
                                    !hasMicPermission -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    else -> onStartConversation()
                                }
                            }
                            .testTag("voice_primary_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                micActive || speakingActive -> Icons.Rounded.Stop
                                !voiceState.sttServiceAvailable -> Icons.Rounded.MicOff
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    // Right action: Cancel (when active) or View Chat
                    if (voiceState.engineState == VoiceEngineState.LISTENING ||
                        voiceState.engineState == VoiceEngineState.PROCESSING ||
                        voiceState.engineState == VoiceEngineState.SPEAKING
                    ) {
                        OutlinedButton(
                            onClick = onCancelSession,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LifeCoral),
                            modifier = Modifier.testTag("voice_cancel_button")
                        ) {
                            Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(voiceCopy.cancel, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenChat,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("voice_open_chat_button")
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(voiceCopy.chatHistoryButton, maxLines = 1)
                        }
                    }
                }

                // Text Fallback Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = textFallback,
                        onValueChange = { textFallback = it },
                        placeholder = { Text(voiceCopy.textFallbackHint, maxLines = 1) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_text_fallback_input")
                    )
                    IconButton(
                        onClick = {
                            val toSend = textFallback.trim()
                            if (toSend.isNotEmpty()) {
                                textFallback = ""
                                onSendTextFallback(toSend)
                            }
                        },
                        enabled = textFallback.isNotBlank() && !voiceState.isRequestInFlight,
                        modifier = Modifier.testTag("voice_text_fallback_send")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = voiceCopy.sendText,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. Voice Settings Modal Sheet
        if (showSettingsSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val langAvailability = voiceState.ttsAvailability[prefs.languageCode]
            val voices = langAvailability?.voices.orEmpty()

            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = voiceCopy.voiceSettingsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(onClick = openTtsSettings) {
                            Text(voiceCopy.openTtsSettings)
                        }
                    }

                    // TTS Output Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = voiceCopy.voiceOutputToggle,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = prefs.voiceEnabled,
                            onCheckedChange = onVoiceEnabledChange,
                            modifier = Modifier.testTag("voice_tts_toggle")
                        )
                    }

                    // Optional Foreground-Only Continuous Turn Loop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = voiceCopy.continuousTurnTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = voiceCopy.continuousTurnDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = voiceState.continuousTurnEnabled,
                            onCheckedChange = onContinuousTurnChange,
                            modifier = Modifier.testTag("voice_continuous_toggle")
                        )
                    }

                    // Preferred Voice Gender
                    Text(copy.voiceGender, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.voiceGender == VoiceGender.FEMALE.name,
                            onClick = {
                                onSelectInstalledVoice(null)
                                onVoiceGenderChange(VoiceGender.FEMALE.name)
                            },
                            label = { Text(copy.femaleVoice) }
                        )
                        FilterChip(
                            selected = prefs.voiceGender == VoiceGender.MALE.name,
                            onClick = {
                                onSelectInstalledVoice(null)
                                onVoiceGenderChange(VoiceGender.MALE.name)
                            },
                            label = { Text(copy.maleVoice) }
                        )
                    }

                    // Real Device-Installed Voices (honest listing)
                    val activeStatusText = when (langAvailability?.ttsStatus) {
                        TtsLanguageStatus.INSTALLED -> voiceCopy.statusInstalled
                        TtsLanguageStatus.MISSING_DATA -> voiceCopy.statusMissingPack
                        TtsLanguageStatus.NOT_SUPPORTED -> voiceCopy.statusUnsupported
                        else -> voiceCopy.statusChecking
                    }
                    Text(
                        text = "${voiceCopy.deviceVoicesLabel} ($activeStatusText)",
                        style = MaterialTheme.typography.labelLarge
                    )

                    if (voices.isEmpty()) {
                        Surface(
                            color = LifeAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = voiceCopy.noVoicesInstalled,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            voices.take(8).forEach { opt ->
                                val isSelected = voiceState.selectedVoiceName == opt.name
                                Surface(
                                    onClick = { onSelectInstalledVoice(opt.name) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) LifeBluePrimary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = opt.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Speed Slider
                    Text("${copy.voiceSpeed}: ${"%.2f".format(prefs.ttsSpeed)}x", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = prefs.ttsSpeed,
                        onValueChange = onVoiceSpeedChange,
                        valueRange = 0.6f..1.5f
                    )

                    // Pitch Slider
                    Text("${copy.voicePitch}: ${"%.2f".format(prefs.ttsPitch)}x", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = prefs.ttsPitch,
                        onValueChange = onVoicePitchChange,
                        valueRange = 0.7f..1.4f
                    )

                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_sheet_test_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(copy.testVoice)
                    }
                }
            }
        }
    }
}

@Composable
private fun AriaVoiceAvatarHub(
    state: VoiceEngineState,
    rmsLevel: Float,
    accent: Color,
    isDark: Boolean
) {
    val smoothRms by animateFloatAsState(
        targetValue = if (state == VoiceEngineState.LISTENING) rmsLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "smoothRms"
    )
    val transition = rememberInfiniteTransition(label = "ariaAvatar")
    val spinAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1_400, easing = LinearEasing)),
        label = "processingSpin"
    )
    val speakPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "speakPulse"
    )

    val outerScale = when (state) {
        VoiceEngineState.LISTENING -> 1f + smoothRms * 0.24f
        VoiceEngineState.SPEAKING -> 1f + speakPulse * 0.08f
        else -> 1f
    }

    Box(
        modifier = Modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.34f

            // Ambient radial halo (inspired by attached orb screenshot)
            val haloAlpha = when (state) {
                VoiceEngineState.LISTENING -> 0.25f + smoothRms * 0.30f
                VoiceEngineState.SPEAKING -> 0.22f + speakPulse * 0.16f
                VoiceEngineState.PROCESSING -> 0.22f
                VoiceEngineState.ERROR -> 0.20f
                VoiceEngineState.UNAVAILABLE -> 0.10f
                VoiceEngineState.IDLE -> if (isDark) 0.16f else 0.10f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = haloAlpha), Color.Transparent),
                    center = center,
                    radius = baseRadius * 1.48f * outerScale
                ),
                radius = baseRadius * 1.48f * outerScale,
                center = center
            )

            // Outer ring
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.85f),
                        LifeViolet.copy(alpha = if (state == VoiceEngineState.LISTENING) 0.75f else 0.35f),
                        LifeCyanAccent.copy(alpha = 0.85f),
                        accent.copy(alpha = 0.85f)
                    ),
                    center = center
                ),
                radius = baseRadius * 1.18f * outerScale,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )

            // Active processing arc
            if (state == VoiceEngineState.PROCESSING) {
                drawArc(
                    color = LifeCyanAccent,
                    startAngle = spinAngle,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 1.30f, center.y - baseRadius * 1.30f),
                    size = Size(baseRadius * 2.60f, baseRadius * 2.60f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Core ARIA Avatar Emblem
        Box(
            modifier = Modifier
                .size(134.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0E3377), Color(0xFF07142B))
                    )
                )
                .border(2.5.dp, accent.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.life_ai_icon_1798184428551),
                contentDescription = "ARIA Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun VoiceWaveformVisualizer(
    state: VoiceEngineState,
    rmsHistory: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "speakPhase"
    )

    Canvas(modifier = modifier) {
        val barCount = rmsHistory.size.coerceAtLeast(16)
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val midY = size.height / 2f
        val maxHeight = size.height * 0.90f
        val minHeight = 4.dp.toPx()

        for (i in 0 until barCount) {
            val amplitude = when (state) {
                // Real microphone RMS samples strictly during LISTENING
                VoiceEngineState.LISTENING -> rmsHistory.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                // Active TTS output indicator (not microphone capture)
                VoiceEngineState.SPEAKING -> ((sin(phase + i * 0.45f) + 1f) / 2f) * 0.72f + 0.14f
                // Calm low wave during processing
                VoiceEngineState.PROCESSING -> ((sin(phase * 0.7f + i * 0.35f) + 1f) / 2f) * 0.25f + 0.08f
                // Flat honest baseline when idle, error, or unavailable
                else -> 0f
            }
            val barHeight = (minHeight + amplitude * (maxHeight - minHeight)).coerceAtLeast(minHeight)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (amplitude > 0.01f) accent.copy(alpha = 0.45f + amplitude * 0.55f)
                else accent.copy(alpha = 0.22f),
                topLeft = Offset(x, midY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
