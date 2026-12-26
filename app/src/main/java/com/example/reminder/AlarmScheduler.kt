package com.example.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ReminderType
import com.example.data.RoutineEntity
import com.example.data.TaskEntity
import java.util.Calendar

object AlarmScheduler {
    const val CHANNEL_GENERAL = "life_ai_general_reminders"
    const val CHANNEL_ALARM = "life_ai_alarm_call_reminders"

    const val ACTION_FIRE_REMINDER = "com.aistudio.lifeai.ACTION_FIRE_REMINDER"
    const val ACTION_MARK_DONE = "com.aistudio.lifeai.ACTION_MARK_DONE"
    const val ACTION_SNOOZE = "com.aistudio.lifeai.ACTION_SNOOZE"

    const val EXTRA_ENTITY_ID = "extra_entity_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_SUBTITLE = "extra_subtitle"
    const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
    const val EXTRA_IS_ROUTINE = "extra_is_routine"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val general = NotificationChannel(
            CHANNEL_GENERAL,
            context.getString(R.string.notification_channel_general_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_general_desc)
            enableVibration(true)
        }

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarm = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.notification_channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alarm_desc)
            enableVibration(true)
            setBypassDnd(false)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }

        nm.createNotificationChannel(general)
        nm.createNotificationChannel(alarm)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun canUseFullScreenIntent(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun scheduleTask(context: Context, task: TaskEntity) {
        if (task.deleted || task.completed || task.reminderType == ReminderType.NONE.name) {
            cancelById(context, task.id)
            return
        }
        val now = System.currentTimeMillis()
        if (task.scheduledEpochMs <= now) return
        scheduleInternal(
            context = context,
            entityId = task.id,
            title = task.title,
            subtitle = task.description.ifBlank { task.category },
            reminderType = task.reminderType,
            triggerAtMs = task.scheduledEpochMs,
            isRoutine = false
        )
    }

    fun scheduleRoutine(context: Context, routine: RoutineEntity) {
        if (routine.deleted || !routine.active || routine.reminderType == ReminderType.NONE.name) {
            cancelById(context, routine.id)
            return
        }
        val nextTriggerMs = computeNextRoutineTriggerMs(routine.hour, routine.minute, routine.daysMask)
            ?: return
        scheduleInternal(
            context = context,
            entityId = routine.id,
            title = routine.title,
            subtitle = routine.category,
            reminderType = routine.reminderType,
            triggerAtMs = nextTriggerMs,
            isRoutine = true
        )
    }

    fun snoozeEntityId(entityId: String): String = "${entityId.removeSuffix("_snooze")}_snooze"

    fun scheduleSnooze(
        context: Context,
        entityId: String,
        title: String,
        subtitle: String,
        reminderType: String,
        minutes: Int = 10
    ) {
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        scheduleInternal(
            context = context,
            entityId = snoozeEntityId(entityId),
            title = title,
            subtitle = subtitle,
            reminderType = reminderType,
            triggerAtMs = triggerAt,
            isRoutine = false
        )
    }

    private fun scheduleInternal(
        context: Context,
        entityId: String,
        title: String,
        subtitle: String,
        reminderType: String,
        triggerAtMs: Long,
        isRoutine: Boolean
    ) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_ENTITY_ID, entityId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_REMINDER_TYPE, reminderType)
            putExtra(EXTRA_IS_ROUTINE, isRoutine)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            entityId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val useExact = canScheduleExactAlarms(context)
            when {
                useExact && (reminderType == ReminderType.ALARM.name || reminderType == ReminderType.CALL_STYLE.name) -> {
                    val info = AlarmManager.AlarmClockInfo(triggerAtMs, pending)
                    am.setAlarmClock(info, pending)
                }
                useExact -> {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
                }
                else -> {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
                }
            }
        } catch (se: SecurityException) {
            Log.w("AlarmScheduler", "Exact alarm not permitted, falling back to inexact: ${se.message}")
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        }
    }

    fun cancelById(context: Context, entityId: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
        }
        val pending = PendingIntent.getBroadcast(
            context,
            entityId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pending)
        pending.cancel()
    }

    fun computeNextRoutineTriggerMs(hour: Int, minute: Int, daysMask: Int): Long? {
        if (daysMask == 0) return null
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (offset in 0..7) {
            val check = candidate.clone() as Calendar
            check.add(Calendar.DAY_OF_YEAR, offset)
            val dayBit = 1 shl (check.get(Calendar.DAY_OF_WEEK) - 1)
            val matchesDay = (daysMask and dayBit) != 0
            if (matchesDay && check.timeInMillis > now.timeInMillis + 1_000L) {
                return check.timeInMillis
            }
        }
        return null
    }
}
