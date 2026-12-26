package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.LifeAiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED
            )
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmScheduler.ensureChannels(context)
                val dao = LifeAiDatabase.getInstance(context).lifeAiDao()
                dao.getAllTasksIncludingDeleted()
                    .filter { !it.deleted && !it.completed }
                    .forEach { AlarmScheduler.scheduleTask(context, it) }
                dao.getAllRoutinesIncludingDeleted()
                    .filter { !it.deleted && it.active }
                    .forEach { AlarmScheduler.scheduleRoutine(context, it) }

                // Android 14+ forbids silent microphone foreground service starts from BOOT_COMPLETED.
                // Post a helpful tap-to-resume notification if the user previously opted into background listening.
                if (action == Intent.ACTION_BOOT_COMPLETED &&
                    WakeWordPreferences.isBackgroundListeningEnabled(context)
                ) {
                    WakeWordController.markStopped(clearError = true)
                    AriaVoiceService.postRebootResumeNotice(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
