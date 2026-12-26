package com.example.reminder

import android.Manifest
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
 * Foreground microphone service providing opt-in background Voice Activity Detection (VAD)
 * + wake-word checking for "ARIA" using free OS APIs (AudioRecord + SpeechRecognizer).
 *
 * Honest OS/OEM Constraints:
 * - On Android 14+ (API 34+), microphone foreground services must be started from a visible
 *   user interaction (cannot auto-start silently from BOOT_COMPLETED).
 * - Aggressive OEM battery managers (Samsung Sleeping Apps, Xiaomi MIUI, Oppo/Vivo) may pause
 *   background listening unless the user exempts the app in Device Battery Settings.
 */
class AriaVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var vadJob: Job? = null
    private var voiceManager: VoiceAssistantManager? = null
    @Volatile
    private var isCheckingWakeWord = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        voiceManager = VoiceAssistantManager(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            Log.w("AriaVoiceService", "RECORD_AUDIO not granted; stopping service.")
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification("Listening for 'ARIA' (tap to speak)")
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
            Log.e("AriaVoiceService", "Cannot start microphone foreground service", e)
            stopSelf()
            return START_NOT_STICKY
        }

        startVadLoop()
        return START_STICKY
    }

    private fun startVadLoop() {
        if (vadJob?.isActive == true) return
        vadJob = serviceScope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w("AriaVoiceService", "AudioRecord failed to initialize")
                    return@launch
                }
                recorder.startRecording()
                val buffer = ShortArray(minBuf / 2)
                var consecutiveLoudFrames = 0

                while (isActive) {
                    if (isCheckingWakeWord) {
                        delay(400)
                        continue
                    }
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumAbs = 0L
                        for (i in 0 until read) sumAbs += abs(buffer[i].toInt())
                        val avgAmplitude = sumAbs / read
                        if (avgAmplitude > VAD_AMPLITUDE_THRESHOLD) {
                            consecutiveLoudFrames++
                        } else {
                            consecutiveLoudFrames = 0
                        }
                        if (consecutiveLoudFrames >= 3) {
                            consecutiveLoudFrames = 0
                            isCheckingWakeWord = true
                            try {
                                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                                    recorder.stop()
                                }
                            } catch (e: IllegalStateException) {
                                Log.w("AriaVoiceService", "AudioRecord stop skipped", e)
                            }
                            checkPhraseWithRecognizer()
                            // Wait briefly for recognizer completion before resuming VAD
                            delay(4_500)
                            isCheckingWakeWord = false
                            if (isActive && recorder.state == AudioRecord.STATE_INITIALIZED) {
                                try {
                                    if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                                        recorder.startRecording()
                                    }
                                } catch (e: IllegalStateException) {
                                    Log.w("AriaVoiceService", "AudioRecord resume failed", e)
                                    break
                                }
                            }
                        }
                    } else {
                        delay(150)
                    }
                }
            } catch (se: SecurityException) {
                Log.e("AriaVoiceService", "Microphone access revoked", se)
                stopSelf()
            } catch (e: Exception) {
                Log.e("AriaVoiceService", "VAD loop error", e)
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun checkPhraseWithRecognizer() {
        serviceScope.launch(Dispatchers.IO) {
            val prefs = LifeAiDatabase.getInstance(this@AriaVoiceService)
                .lifeAiDao()
                .getPreferencesOnce()
            val lang = prefs?.languageCode ?: "bn"
            val voiceGender = prefs?.voiceGender ?: "FEMALE"
            val speed = prefs?.ttsSpeed ?: 0.96f
            val pitch = prefs?.ttsPitch ?: 1.0f

            voiceManager?.startListening(
                languageCode = lang,
                onResult = { phrase ->
                    val lower = phrase.lowercase()
                    val isWakeWord = lower.contains("aria") ||
                        lower.contains("আরিয়া") ||
                        lower.contains("আরিয়া") ||
                        lower.contains("آريا") ||
                        lower.contains("أريا")
                    if (isWakeWord) {
                        val copy = copyForLanguage(lang)
                        voiceManager?.speak(
                            text = copy.ariaWakeReply,
                            languageCode = lang,
                            voiceGender = voiceGender,
                            speed = speed,
                            pitch = pitch
                        )
                        val launch = Intent(this@AriaVoiceService, MainActivity::class.java).apply {
                            action = ACTION_OPEN_ARIA
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(launch)
                    }
                    isCheckingWakeWord = false
                },
                onError = {
                    isCheckingWakeWord = false
                }
            )
        }
    }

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
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_ARIA
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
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
            .setContentIntent(openIntent)
            .addAction(0, "Talk to ARIA", openIntent)
            .addAction(0, "Pause", stopIntent)
            .build()
    }

    override fun onDestroy() {
        vadJob?.cancel()
        serviceScope.cancel()
        voiceManager?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "life_ai_aria_voice_service"
        private const val NOTIFICATION_ID = 9001
        private const val VAD_AMPLITUDE_THRESHOLD = 1400
        const val ACTION_STOP = "com.aistudio.lifeai.ACTION_STOP_ARIA_SERVICE"
        const val ACTION_OPEN_ARIA = "com.aistudio.lifeai.ACTION_OPEN_ARIA"

        fun start(context: Context) {
            val intent = Intent(context, AriaVoiceService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AriaVoiceService::class.java))
        }
    }
}
