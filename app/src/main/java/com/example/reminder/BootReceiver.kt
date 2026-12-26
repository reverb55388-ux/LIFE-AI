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
            } finally {
                pendingResult.finish()
            }
        }
    }
}
