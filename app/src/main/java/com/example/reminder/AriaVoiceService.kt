package com.example.reminder

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LifeAiDatabase
import com.example.data.copyForLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Foreground microphone service for Phase 07 opt-in Wake Word ("আরিয়া!") and
 * Background Listening.
 *
 * Honest Engine & OS Constraints:
 * - Uses local-only AudioRecord PCM energy VAD (Voice Activity Detection) with user-configurable
 *   sensitivity and triggers short-window Android SpeechRecognizer phrase verification ONLY
 *   when sustained speech energy is detected. No audio files are stored and no continuous
 *   cloud audio stream is ever opened.
 * - This is NOT a dedicated ultra-low-power neural DSP wake-word chip. True always-on Bengali
 *   KWS requires a trained custom model (e.g., quantized sherpa-onnx Zipformer KWS; see
 *   docs/LIFE_AI_WAKE_WORD_MODEL_REPORT.md).
 * - On Android 14+ (API 34+), microphone foreground services cannot be started silently from
 *   BOOT_COMPLETED and require a visible user action + active RECORD_AUDIO permission.
 * - Samsung Galaxy A54 (One UI) battery optimization may pause the service unless the user
 *   selects Unrestricted battery mode for LIFE AI — ARIA.
 */
class AriaVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var vadJob: Job? = null
    private var voiceManager: VoiceAssistantManager? = null

    @Volatile
    private var isCheckingWakeWord = false

    @Volatile
    private var pausedForActiveTurn = false

    @Volatile
    private var stoppedWithError = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        voiceManager = VoiceAssistantManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                WakeWordPreferences.setBackgroundListeningEnabled(this, false)
                WakeWordController.update {
                    it.copy(backgroundListeningEnabled = false, serviceRunning = false)
                }
                WakeWordController.markStopped(clearError = true)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PAUSE_FOR_TURN -> {
                pausedForActiveTurn = true
                voiceManager?.cancelListening()
                updateNotification("ARIA active — handling your command...")
                return START_STICKY
            }

            ACTION_RESUME_AFTER_TURN -> {
                pausedForActiveTurn = false
                if (hasMicPermission()) {
                    val sensitivity = WakeWordPreferences.getSensitivity(this)
                    WakeWordController.markListening(sensitivity)
                    updateNotification("Listening for \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\"")
                } else {
                    stopForPermissionRevoked()
                    return START_NOT_STICKY
                }
                return START_STICKY
            }
        }

        val wakeEnabled = WakeWordPreferences.isWakeWordEnabled(this)
        val bgEnabled = WakeWordPreferences.isBackgroundListeningEnabled(this)
        val sensitivity = WakeWordPreferences.getSensitivity(this)
        val micGranted = hasMicPermission()

        if (!micGranted) {
            stoppedWithError = true
            WakeWordController.update {
                it.copy(
                    wakeWordEnabled = wakeEnabled,
                    backgroundListeningEnabled = bgEnabled,
                    sensitivity = sensitivity
                )
            }
            WakeWordController.markPermissionRequired(
                "Microphone permission is required to listen for \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\"."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (!wakeEnabled && !bgEnabled) {
            WakeWordController.markStopped(clearError = true)
            stopSelf()
            return START_NOT_STICKY
        }

        stoppedWithError = false
        WakeWordController.markStarting(
            wakeWordEnabled = wakeEnabled,
            backgroundListeningEnabled = bgEnabled,
            sensitivity = sensitivity,
            micGranted = true
        )

        val notification = buildNotification("Starting listener for \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\"...")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            val isRestricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException
            val msg = when {
                isRestricted -> "Android blocked starting the microphone service from the background. Open LIFE AI to start listening."
                e is SecurityException -> "Android denied microphone foreground access. Check Microphone permission in App Settings."
                else -> e.localizedMessage ?: "Unable to start microphone foreground service."
            }
            Log.e(TAG, msg, e)
            stoppedWithError = true
            WakeWordController.markError(msg)
            stopSelf()
            return START_NOT_STICKY
        }

        startVadLoop()
        return START_STICKY
    }

    private fun startVadLoop() {
        if (vadJob?.isActive == true) return
        vadJob = serviceScope.launch {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2_048)

            var recorder: AudioRecord? = null
            var lastRmsPublishMs = 0L

            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    stoppedWithError = true
                    WakeWordController.markError("Microphone hardware failed to initialize AudioRecord.")
                    stopForegroundCompat()
                    stopSelf()
                    return@launch
                }

                recorder.startRecording()
                val initialSensitivity = WakeWordPreferences.getSensitivity(this@AriaVoiceService)
                WakeWordController.markListening(initialSensitivity)
                updateNotification("Listening for \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\"")

                val buffer = ShortArray(minBuf / 2)
                var consecutiveLoudFrames = 0

                while (isActive) {
                    // Immediate runtime check in case user revoked RECORD_AUDIO from system settings
                    if (!hasMicPermission()) {
                        stopForPermissionRevoked()
                        return@launch
                    }

                    // Release microphone temporarily while Phase 06 VoiceAssistantScreen owns the active turn
                    if (pausedForActiveTurn || isCheckingWakeWord) {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            try {
                                recorder.stop()
                            } catch (_: IllegalStateException) {
                            }
                        }
                        WakeWordController.updateRms(0f)
                        delay(250L)
                        continue
                    }

                    if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                        try {
                            recorder.startRecording()
                            val sens = WakeWordPreferences.getSensitivity(this@AriaVoiceService)
                            WakeWordController.markListening(sens)
                        } catch (se: SecurityException) {
                            stopForPermissionRevoked()
                            return@launch
                        } catch (e: IllegalStateException) {
                            Log.w(TAG, "AudioRecord resume failed", e)
                            stoppedWithError = true
                            WakeWordController.markError("Audio capture interrupted. Tap Start Listening to resume.")
                            stopForegroundCompat()
                            stopSelf()
                            return@launch
                        }
                    }

                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumAbs = 0L
                        for (i in 0 until read) sumAbs += abs(buffer[i].toInt())
                        val avgAmplitude = (sumAbs / read).toInt()
                        val sensitivity = WakeWordPreferences.getSensitivity(this@AriaVoiceService)
                        val threshold = WakeWordMatcher.computeVadThreshold(sensitivity)

                        val now = System.currentTimeMillis()
                        if (now - lastRmsPublishMs >= 180L) {
                            lastRmsPublishMs = now
                            WakeWordController.updateRms(WakeWordMatcher.normalizePcmAmplitude(avgAmplitude))
                        }

                        if (avgAmplitude > threshold) {
                            consecutiveLoudFrames++
                        } else {
                            consecutiveLoudFrames = 0
                        }

                        val wakeEnabled = WakeWordPreferences.isWakeWordEnabled(this@AriaVoiceService)
                        if (wakeEnabled && consecutiveLoudFrames >= 3) {
                            consecutiveLoudFrames = 0
                            val lastActivation = WakeWordPreferences.getLastActivationMs(this@AriaVoiceService)
                            if (WakeWordMatcher.isCooldownActive(now, lastActivation)) {
                                continue
                            }

                            isCheckingWakeWord = true
                            try {
                                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                                    recorder.stop()
                                }
                            } catch (_: IllegalStateException) {
                            }
                            WakeWordController.updateRms(0f)
                            checkPhraseWithRecognizer()
                            // Short bounded pause for SpeechRecognizer window (auto-resumes if not triggered)
                            delay(4_200L)
                            if (!pausedForActiveTurn) {
                                isCheckingWakeWord = false
                            }
                        }
                    } else {
                        delay(120L)
                    }
                }
            } catch (se: SecurityException) {
                Log.e(TAG, "Microphone permission revoked during listening", se)
                stopForPermissionRevoked()
            } catch (e: Exception) {
                if (isActive) {
                    Log.e(TAG, "VAD loop error", e)
                    stoppedWithError = true
                    WakeWordController.markError(e.localizedMessage ?: "Background listening interrupted.")
                    stopForegroundCompat()
                    stopSelf()
                }
            } finally {
                try {
                    if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun checkPhraseWithRecognizer() {
        val manager = voiceManager ?: run {
            isCheckingWakeWord = false
            return
        }
        if (!manager.isSpeechRecognitionAvailable()) {
            isCheckingWakeWord = false
            stoppedWithError = true
            WakeWordController.markError("Speech recognition service is unavailable on this device.")
            updateNotification("Speech service unavailable — tap to open ARIA")
            return
        }

        serviceScope.launch(Dispatchers.IO) {
            val prefs = try {
                LifeAiDatabase.getInstance(this@AriaVoiceService)
                    .lifeAiDao()
                    .getPreferencesOnce()
            } catch (_: Exception) {
                null
            }
            val lang = prefs?.languageCode ?: "bn"
            val voiceGender = prefs?.voiceGender ?: "FEMALE"
            val speed = prefs?.ttsSpeed ?: 0.96f
            val pitch = prefs?.ttsPitch ?: 1.0f

            manager.startListening(
                languageCode = lang,
                onResult = { phrase ->
                    val now = System.currentTimeMillis()
                    val lastActivation = WakeWordPreferences.getLastActivationMs(this@AriaVoiceService)
                    val matched = WakeWordMatcher.matchesWakePhrase(phrase)
                    if (matched && !WakeWordMatcher.isCooldownActive(now, lastActivation)) {
                        handleWakeWordMatched(
                            phrase = phrase,
                            lang = lang,
                            voiceGender = voiceGender,
                            speed = speed,
                            pitch = pitch,
                            nowMs = now
                        )
                    } else {
                        isCheckingWakeWord = false
                    }
                },
                onError = {
                    isCheckingWakeWord = false
                }
            )
        }
    }

    private fun handleWakeWordMatched(
        phrase: String,
        lang: String,
        voiceGender: String,
        speed: Float,
        pitch: Float,
        nowMs: Long
    ) {
        WakeWordPreferences.setLastActivationMs(this, nowMs)
        pausedForActiveTurn = true
        isCheckingWakeWord = false
        WakeWordController.markWakeWordDetected(phrase = phrase, nowMs = nowMs)

        val copy = copyForLanguage(lang)
        val wakeReply = copy.ariaWakeReply
        updateNotification(wakeReply)
        postWakeFallbackNotification(wakeReply)

        // Speak exact requested wake response ("জি, বলুন। আমি শুনছি।" for Bengali)
        voiceManager?.speak(
            text = wakeReply,
            languageCode = lang,
            voiceGender = voiceGender,
            speed = speed,
            pitch = pitch
        )

        val launch = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_ARIA
            putExtra(EXTRA_WAKE_WORD_TRIGGERED, true)
            putExtra(EXTRA_WAKE_REPLY_SPOKEN, true)
            putExtra(EXTRA_WAKE_PHRASE, phrase)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        try {
            startActivity(launch)
        } catch (e: Exception) {
            Log.w(TAG, "Background activity launch blocked; fallback notification posted.", e)
        }
    }

    private fun stopForPermissionRevoked() {
        stoppedWithError = true
        WakeWordPreferences.setBackgroundListeningEnabled(this, false)
        WakeWordController.markPermissionRequired(
            "Microphone permission was revoked. Background listening stopped immediately."
        )
        stopForegroundCompat()
        stopSelf()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val ch = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_aria_service_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_aria_service_desc)
        }
        nm.createNotificationChannel(ch)

        val alertCh = NotificationChannel(
            WAKE_ALERT_CHANNEL_ID,
            "ARIA Wake Activation",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Quick tap fallback when Android blocks automatic screen launch after wake word."
        }
        nm.createNotificationChannel(alertCh)
    }

    private fun updateNotification(statusText: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(statusText))
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_ARIA
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, AriaVoiceService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("LIFE AI — ARIA")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .addAction(0, "Talk to ARIA", openIntent)
            .addAction(0, "Stop Listening", stopIntent)
            .build()
    }

    private fun postWakeFallbackNotification(replyText: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val openIntent = PendingIntent.getActivity(
            this,
            103,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_ARIA
                putExtra(EXTRA_WAKE_WORD_TRIGGERED, true)
                putExtra(EXTRA_WAKE_REPLY_SPOKEN, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alert = NotificationCompat.Builder(this, WAKE_ALERT_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ARIA — \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\"")
            .setContentText("$replyText Tap to continue speaking.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .build()
        nm.notify(WAKE_ALERT_NOTIFICATION_ID, alert)
    }

    private fun stopForegroundCompat() {
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        vadJob?.cancel()
        serviceScope.cancel()
        voiceManager?.shutdown()
        if (!stoppedWithError && WakeWordController.state.value.state != WakeWordState.PERMISSION_REQUIRED) {
            WakeWordController.markStopped(clearError = true)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "AriaVoiceService"
        private const val CHANNEL_ID = "life_ai_aria_voice_service"
        private const val WAKE_ALERT_CHANNEL_ID = "life_ai_aria_wake_alert"
        private const val NOTIFICATION_ID = 9001
        private const val WAKE_ALERT_NOTIFICATION_ID = 9002

        const val ACTION_STOP = "com.aistudio.lifeai.ACTION_STOP_ARIA_SERVICE"
        const val ACTION_PAUSE_FOR_TURN = "com.aistudio.lifeai.ACTION_PAUSE_FOR_TURN"
        const val ACTION_RESUME_AFTER_TURN = "com.aistudio.lifeai.ACTION_RESUME_AFTER_TURN"
        const val ACTION_OPEN_ARIA = "com.aistudio.lifeai.ACTION_OPEN_ARIA"

        const val EXTRA_WAKE_WORD_TRIGGERED = "extra_wake_word_triggered"
        const val EXTRA_WAKE_REPLY_SPOKEN = "extra_wake_reply_spoken"
        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"

        fun start(context: Context) {
            val intent = Intent(context, AriaVoiceService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unable to start AriaVoiceService", e)
                WakeWordController.markError(
                    e.localizedMessage ?: "Android restricted starting background listening right now."
                )
            }
        }

        fun pauseForActiveTurn(context: Context) {
            if (!WakeWordController.state.value.serviceRunning) return
            try {
                context.startService(
                    Intent(context, AriaVoiceService::class.java).apply {
                        action = ACTION_PAUSE_FOR_TURN
                    }
                )
            } catch (_: Exception) {
            }
        }

        fun resumeAfterActiveTurn(context: Context) {
            if (!WakeWordController.state.value.serviceRunning) return
            if (!WakeWordPreferences.isBackgroundListeningEnabled(context)) return
            try {
                context.startService(
                    Intent(context, AriaVoiceService::class.java).apply {
                        action = ACTION_RESUME_AFTER_TURN
                    }
                )
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            WakeWordController.markStopped(clearError = true)
            context.stopService(Intent(context, AriaVoiceService::class.java))
        }

        /**
         * Posts a non-intrusive reminder notification after device reboot because Android 14+
         * forbids silent microphone foreground service auto-starts from BOOT_COMPLETED.
         */
        fun postRebootResumeNotice(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val ch = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_aria_service_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
            val openIntent = PendingIntent.getActivity(
                context,
                104,
                Intent(context, MainActivity::class.java).apply {
                    action = ACTION_OPEN_ARIA
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val note = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("LIFE AI — ARIA")
                .setContentText("Device restarted. Tap to resume \"${WakeWordMatcher.WAKE_PHRASE_DISPLAY}\" listening.")
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
            nm.notify(NOTIFICATION_ID, note)
        }
    }
}
