package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.LocalizedCopy
import com.example.data.ReminderType
import com.example.data.RepeatRule
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
    initialTask: TaskEntity?,
    defaultDateMs: Long,
    copy: LocalizedCopy,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onDelete: ((TaskEntity) -> Unit)? = null
) {
    val initCal = remember(initialTask, defaultDateMs) {
        Calendar.getInstance().apply {
            timeInMillis = initialTask?.scheduledEpochMs ?: defaultDateMs
        }
    }
    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description.orEmpty()) }
    var category by remember { mutableStateOf(TaskCategory.safeParse(initialTask?.category)) }
    var priority by remember { mutableStateOf(TaskPriority.safeParse(initialTask?.priority)) }
    var reminderType by remember { mutableStateOf(ReminderType.safeParse(initialTask?.reminderType)) }
    var repeatRule by remember { mutableStateOf(RepeatRule.safeParse(initialTask?.repeatRule)) }
    var hour by remember { mutableIntStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }
    var duration by remember { mutableIntStateOf(initialTask?.durationMinutes ?: 30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTask == null) copy.addTask else copy.editTask,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 160) title = it },
                    label = { Text(copy.taskTitle) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 1000) description = it },
                    label = { Text(copy.taskNotes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "${copy.time}: %02d:%02d".format(hour, minute),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Slider(
                        value = hour.toFloat(),
                        onValueChange = { hour = it.toInt().coerceIn(0, 23) },
                        valueRange = 0f..23f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = minute.toFloat(),
                        onValueChange = { minute = (it.toInt() / 5 * 5).coerceIn(0, 55) },
                        valueRange = 0f..55f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "${copy.durationMin}: $duration",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = duration.toFloat(),
                    onValueChange = { duration = (it.toInt() / 15 * 15).coerceIn(15, 180) },
                    valueRange = 15f..180f
                )

                Text(copy.category, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(copy.categoryLabel(cat), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text(copy.reminderMode, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ReminderType.NOTIFICATION to copy.notificationReminder,
                        ReminderType.ALARM to copy.alarmReminder,
                        ReminderType.CALL_STYLE to copy.phoneCallReminder,
                        ReminderType.NONE to "Off"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = reminderType == type,
                            onClick = { reminderType = type },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text(copy.priority, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text(copy.repeat, style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RepeatRule.entries.forEach { r ->
                        FilterChip(
                            selected = repeatRule == r,
                            onClick = { repeatRule = r },
                            label = { Text(r.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (initialTask != null && onDelete != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onDelete(initialTask) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(copy.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.cancel) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = (initCal.clone() as Calendar).apply {
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSave(
                        TaskEntity(
                            id = initialTask?.id.orEmpty(),
                            title = title.trim().ifEmpty { "New Task" },
                            description = description.trim(),
                            category = category.name,
                            priority = priority.name,
                            scheduledEpochMs = cal.timeInMillis,
                            durationMinutes = duration,
                            completed = initialTask?.completed ?: false,
                            reminderType = reminderType.name,
                            repeatRule = repeatRule.name
                        )
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("task_save_button")
            ) {
                Text(copy.save)
            }
        }
    )
}
