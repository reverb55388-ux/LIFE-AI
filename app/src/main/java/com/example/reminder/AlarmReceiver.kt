package com.example.reminder

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LifeAiDatabase
import com.example.data.ReminderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.ensureChannels(context)
        val entityId = intent.getStringExtra(AlarmScheduler.EXTRA_ENTITY_ID) ?: return
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "LIFE AI Reminder"
        val subtitle = intent.getStringExtra(AlarmScheduler.EXTRA_SUBTITLE).orEmpty()
        val reminderType = intent.getStringExtra(AlarmScheduler.EXTRA_REMINDER_TYPE)
            ?: ReminderType.NOTIFICATION.name
        val isRoutine = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_ROUTINE, false)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notificationId = entityId.hashCode()

        when (intent.action) {
            AlarmScheduler.ACTION_MARK_DONE -> {
                nm.cancel(notificationId)
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = LifeAiDatabase.getInstance(context).lifeAiDao()
                        val cleanId = entityId.removeSuffix("_snooze")
                        val task = dao.getTaskById(cleanId)
                        if (task != null) {
                            dao.upsertTask(
                                task.copy(
                                    completed = true,
                                    clientUpdatedAtMs = System.currentTimeMillis(),
                                    pendingSync = true
                                )
                            )
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            AlarmScheduler.ACTION_SNOOZE -> {
                nm.cancel(notificationId)
                AlarmScheduler.scheduleSnooze(context, entityId, title, subtitle, reminderType, 10)
            }

            AlarmScheduler.ACTION_FIRE_REMINDER -> {
                showReminderNotification(
                    context = context,
                    nm = nm,
                    notificationId = notificationId,
                    entityId = entityId,
                    title = title,
                    subtitle = subtitle,
                    reminderType = reminderType
                )
                if (isRoutine) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val dao = LifeAiDatabase.getInstance(context).lifeAiDao()
                            val routine = dao.getRoutineById(entityId)
                            if (routine != null && routine.active && !routine.deleted) {
                                AlarmScheduler.scheduleRoutine(context, routine)
                            }
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        nm: NotificationManager,
        notificationId: Int,
        entityId: String,
        title: String,
        subtitle: String,
        reminderType: String
    ) {
        val isCallOrAlarm = reminderType == ReminderType.CALL_STYLE.name ||
            reminderType == ReminderType.ALARM.name
        val channelId = if (isCallOrAlarm) AlarmScheduler.CHANNEL_ALARM else AlarmScheduler.CHANNEL_GENERAL

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmScheduler.ACTION_MARK_DONE
            putExtra(AlarmScheduler.EXTRA_ENTITY_ID, entityId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmScheduler.ACTION_SNOOZE
            putExtra(AlarmScheduler.EXTRA_ENTITY_ID, entityId)
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_SUBTITLE, subtitle)
            putExtra(AlarmScheduler.EXTRA_REMINDER_TYPE, reminderType)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle.ifBlank { "LIFE AI Reminder" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (reminderType == ReminderType.CALL_STYLE.name) NotificationCompat.CATEGORY_CALL else NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Done", donePending)
            .addAction(0, "Snooze 10m", snoozePending)

        if (reminderType == ReminderType.CALL_STYLE.name) {
            val callIntent = Intent(context, CallReminderActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AlarmScheduler.EXTRA_ENTITY_ID, entityId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_SUBTITLE, subtitle)
            }
            val callPending = PendingIntent.getActivity(
                context,
                notificationId + 3,
                callIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(callPending, true)
            builder.setOngoing(true)
        }

        nm.notify(notificationId, builder.build())
    }
}
