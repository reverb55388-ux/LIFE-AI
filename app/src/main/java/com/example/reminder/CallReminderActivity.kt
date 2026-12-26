package com.example.reminder

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.ai.AriaCommandBrain
import com.example.ai.CallVoiceIntent
import com.example.data.AppLanguage
import com.example.data.LifeAiDatabase
import com.example.data.PreferencesEntity
import com.example.data.ReminderType
import com.example.data.copyForLanguage
import com.example.ui.theme.LifeAiTheme
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import com.example.ui.theme.NavyVoid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallReminderActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var voiceManager: VoiceAssistantManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val entityId = intent.getStringExtra(AlarmScheduler.EXTRA_ENTITY_ID) ?: "preview"
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "ফজরের নামাজ"
        val subtitle = intent.getStringExtra(AlarmScheduler.EXTRA_SUBTITLE) ?: "LIFE AI — ARIA Smart Call"

        startAlertFeedback()

        setContent {
            var prefs by remember { mutableStateOf(PreferencesEntity()) }
            var answered by remember { mutableStateOf(false) }
            var ariaSpeaking by remember { mutableStateOf(false) }
            var userListening by remember { mutableStateOf(false) }
            var spokenTranscript by remember { mutableStateOf("") }
            var statusMessage by remember { mutableStateOf("") }

            LaunchedEffect(Unit) {
                prefs = withContext(Dispatchers.IO) {
                    LifeAiDatabase.getInstance(this@CallReminderActivity)
                        .lifeAiDao()
                        .getPreferencesOnce() ?: PreferencesEntity()
                }
            }

            val copy = remember(prefs.languageCode) { copyForLanguage(prefs.languageCode) }

            val handleMarkDone = {
                stopAlertFeedback()
                cancelNotification(entityId)
                lifecycleScope.launch(Dispatchers.IO) {
                    val dao = LifeAiDatabase.getInstance(this@CallReminderActivity).lifeAiDao()
                    val task = dao.getTaskById(entityId.removeSuffix("_snooze"))
                    if (task != null) {
                        dao.upsertTask(
                            task.copy(
                                completed = true,
                                clientUpdatedAtMs = System.currentTimeMillis(),
                                pendingSync = true
                            )
                        )
                    }
                }
                val confirmText = when (AppLanguage.safeParse(prefs.languageCode)) {
                    AppLanguage.BENGALI -> "মাশাআল্লাহ! কাজটি সম্পন্ন হিসেবে চিহ্নিত করা হয়েছে।"
                    AppLanguage.ARABIC -> "ممتاز! تم تسجيل المهمة كمكتملة."
                    AppLanguage.ENGLISH -> "Great! Marked as completed."
                }
                voiceManager?.speak(confirmText, prefs.languageCode, prefs.voiceGender, prefs.ttsSpeed, prefs.ttsPitch) {
                    finish()
                } ?: finish()
            }

            val handleSnooze: (Int) -> Unit = { mins ->
                stopAlertFeedback()
                cancelNotification(entityId)
                AlarmScheduler.scheduleSnooze(
                    this,
                    entityId,
                    title,
                    subtitle,
                    ReminderType.CALL_STYLE.name,
                    mins
                )
                lifecycleScope.launch(Dispatchers.IO) {
                    val dao = LifeAiDatabase.getInstance(this@CallReminderActivity).lifeAiDao()
                    val task = dao.getTaskById(entityId.removeSuffix("_snooze"))
                    if (task != null && mins >= 60) {
                        dao.upsertTask(
                            task.copy(
                                scheduledEpochMs = System.currentTimeMillis() + mins * 60_000L,
                                clientUpdatedAtMs = System.currentTimeMillis(),
                                pendingSync = true
                            )
                        )
                    }
                }
                val confirmText = when (AppLanguage.safeParse(prefs.languageCode)) {
                    AppLanguage.BENGALI -> "ঠিক আছে, $mins মিনিট পর আবার কল করব।"
                    AppLanguage.ARABIC -> "حسنًا، سأذكرك بعد $mins دقيقة."
                    AppLanguage.ENGLISH -> "Okay, I will remind you in $mins minutes."
                }
                voiceManager?.speak(confirmText, prefs.languageCode, prefs.voiceGender, prefs.ttsSpeed, prefs.ttsPitch) {
                    finish()
                } ?: finish()
            }

            val handleTomorrow = {
                stopAlertFeedback()
                cancelNotification(entityId)
                lifecycleScope.launch(Dispatchers.IO) {
                    val dao = LifeAiDatabase.getInstance(this@CallReminderActivity).lifeAiDao()
                    val task = dao.getTaskById(entityId.removeSuffix("_snooze"))
                    if (task != null) {
                        val updated = task.copy(
                            scheduledEpochMs = task.scheduledEpochMs + 24L * 60L * 60_000L,
                            clientUpdatedAtMs = System.currentTimeMillis(),
                            pendingSync = true
                        )
                        dao.upsertTask(updated)
                        AlarmScheduler.scheduleTask(this@CallReminderActivity, updated)
                    }
                }
                val confirmText = when (AppLanguage.safeParse(prefs.languageCode)) {
                    AppLanguage.BENGALI -> "কাজটি আগামীকালের জন্য নির্ধারণ করা হয়েছে।"
                    AppLanguage.ARABIC -> "تم تأجيل المهمة إلى الغد."
                    AppLanguage.ENGLISH -> "Rescheduled this task for tomorrow."
                }
                voiceManager?.speak(confirmText, prefs.languageCode, prefs.voiceGender, prefs.ttsSpeed, prefs.ttsPitch) {
                    finish()
                } ?: finish()
            }

            val startVoiceReplyCapture: () -> Unit = {
                if (ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    userListening = true
                    statusMessage = when (AppLanguage.safeParse(prefs.languageCode)) {
                        AppLanguage.BENGALI -> "ARIA শুনছে... বলুন: হ্যাঁ / ১০ মিনিট পর / ১ ঘণ্টা পর"
                        AppLanguage.ARABIC -> "ARIA تستمع... قل: نعم / غفوة / تأجيل"
                        AppLanguage.ENGLISH -> "ARIA listening... Say: Yes / Snooze 10m / Delay 1h"
                    }
                    voiceManager?.startListening(
                        languageCode = prefs.languageCode,
                        onResult = { phrase ->
                            userListening = false
                            spokenTranscript = phrase
                            when (AriaCommandBrain.parseCallReply(phrase)) {
                                CallVoiceIntent.ConfirmDone -> handleMarkDone()
                                is CallVoiceIntent.Snooze -> handleSnooze(10)
                                is CallVoiceIntent.Reschedule -> handleSnooze(60)
                                CallVoiceIntent.Tomorrow -> handleTomorrow()
                                CallVoiceIntent.Dismiss -> {
                                    stopAlertFeedback()
                                    cancelNotification(entityId)
                                    finish()
                                }
                                CallVoiceIntent.Unknown -> {
                                    statusMessage = "Heard \"$phrase\". Tap a button or Mic to retry."
                                }
                            }
                        },
                        onError = { err ->
                            userListening = false
                            statusMessage = err
                        }
                    )
                }
            }

            val micLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) startVoiceReplyCapture()
            }

            val onAnswerCall: () -> Unit = {
                stopAlertFeedback()
                answered = true
                ariaSpeaking = true
                val prompt = copy.ariaCallGreeting(title)
                statusMessage = prompt
                voiceManager?.speak(
                    text = prompt,
                    languageCode = prefs.languageCode,
                    voiceGender = prefs.voiceGender,
                    speed = prefs.ttsSpeed,
                    pitch = prefs.ttsPitch,
                    onComplete = {
                        ariaSpeaking = false
                        startVoiceReplyCapture()
                    }
                )
            }

            LifeAiTheme(themeMode = "DARK", languageCode = prefs.languageCode) {
                CallReminderScreen(
                    badge = copy.incomingReminder,
                    title = title,
                    subtitle = subtitle,
                    answered = answered,
                    ariaSpeaking = ariaSpeaking,
                    userListening = userListening,
                    statusMessage = statusMessage,
                    spokenTranscript = spokenTranscript,
                    answerLabel = copy.answerCall,
                    acceptLabel = copy.acceptComplete,
                    snoozeLabel = copy.snooze10Min,
                    rescheduleLabel = copy.reschedule1Hour,
                    dismissLabel = copy.dismiss,
                    onAnswer = onAnswerCall,
                    onMarkDone = handleMarkDone,
                    onSnooze10 = { handleSnooze(10) },
                    onDelay1Hour = { handleSnooze(60) },
                    onTomorrow = handleTomorrow,
                    onTapMic = {
                        if (ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            startVoiceReplyCapture()
                        } else {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onDismiss = {
                        stopAlertFeedback()
                        cancelNotification(entityId)
                        finish()
                    }
                )
            }
        }
    }

    private fun startAlertFeedback() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply { play() }
        } catch (_: Exception) {
        }
        try {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val pattern = longArrayOf(0, 600, 400, 600, 400)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
        voiceManager = VoiceAssistantManager(this)
    }

    private fun stopAlertFeedback() {
        try { ringtone?.stop() } catch (_: Exception) {}
        try { vibrator?.cancel() } catch (_: Exception) {}
    }

    private fun cancelNotification(entityId: String) {
        getSystemService(NotificationManager::class.java)?.cancel(entityId.hashCode())
    }

    override fun onDestroy() {
        stopAlertFeedback()
        voiceManager?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun CallReminderScreen(
    badge: String,
    title: String,
    subtitle: String,
    answered: Boolean,
    ariaSpeaking: Boolean,
    userListening: Boolean,
    statusMessage: String,
    spokenTranscript: String,
    answerLabel: String,
    acceptLabel: String,
    snoozeLabel: String,
    rescheduleLabel: String,
    dismissLabel: String,
    onAnswer: () -> Unit,
    onMarkDone: () -> Unit,
    onSnooze10: () -> Unit,
    onDelay1Hour: () -> Unit,
    onTomorrow: () -> Unit,
    onTapMic: () -> Unit,
    onDismiss: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "callPulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (ariaSpeaking || userListening || !answered) 1.28f else 1.06f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ringScale"
    )
    val locale = LocalLocale.current.platformLocale
    val nowTime = SimpleDateFormat("hh:mm a", locale).format(Date())

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A2458), NavyVoid, Color(0xFF040C1C))
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (answered) "LIFE AI — ARIA ACTIVE CALL" else badge,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (answered) LifeEmerald else LifeCyanAccent,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = nowTime,
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(164.dp)) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .scale(ringScale)
                            .background(
                                (if (userListening) LifeEmerald else LifeBluePrimary).copy(alpha = 0.28f),
                                CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .background(
                                Brush.linearGradient(
                                    if (answered) listOf(LifeEmerald, LifeCyanAccent)
                                    else listOf(LifeBluePrimary, LifeCyanAccent)
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (userListening) Icons.Rounded.Mic else Icons.Rounded.NotificationsActive,
                            contentDescription = badge,
                            tint = Color.White,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (answered && statusMessage.isNotBlank()) statusMessage else subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFB3C7E6),
                    textAlign = TextAlign.Center
                )
                if (spokenTranscript.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "\"$spokenTranscript\"",
                            color = LifeCyanAccent,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (!answered) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallActionButton(
                        icon = Icons.Rounded.CallEnd,
                        label = dismissLabel,
                        containerColor = LifeCoral,
                        tag = "call_dismiss_button",
                        onClick = onDismiss
                    )
                    CallActionButton(
                        icon = Icons.Rounded.Snooze,
                        label = snoozeLabel,
                        containerColor = LifeAmber,
                        tag = "call_snooze_button",
                        onClick = onSnooze10
                    )
                    CallActionButton(
                        icon = Icons.Rounded.Call,
                        label = answerLabel,
                        containerColor = LifeEmerald,
                        tag = "call_accept_button",
                        onClick = onAnswer
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onMarkDone,
                            colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                            modifier = Modifier.weight(1f).testTag("call_done_button")
                        ) {
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(acceptLabel)
                        }
                        Button(
                            onClick = onTapMic,
                            colors = ButtonDefaults.buttonColors(containerColor = LifeBluePrimary),
                            modifier = Modifier.weight(1f).testTag("call_voice_reply_button")
                        ) {
                            Icon(Icons.Rounded.Mic, null, Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (userListening) "Listening..." else "Speak")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onSnooze10, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Snooze, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(snoozeLabel, maxLines = 1)
                        }
                        OutlinedButton(onClick = onDelay1Hour, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(rescheduleLabel, maxLines = 1)
                        }
                        OutlinedButton(onClick = onTomorrow, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.EventRepeat, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Tomorrow", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(68.dp)
                .background(containerColor, CircleShape)
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}
