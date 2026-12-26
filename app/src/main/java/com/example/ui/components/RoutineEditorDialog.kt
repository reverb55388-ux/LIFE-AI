package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.LocalizedCopy
import com.example.data.ReminderType
import com.example.data.RoutineCadence
import com.example.data.RoutineEntity
import com.example.data.TaskCategory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineEditorDialog(
    initialRoutine: RoutineEntity?,
    copy: LocalizedCopy,
    onDismiss: () -> Unit,
    onSave: (RoutineEntity) -> Unit,
    onDelete: ((RoutineEntity) -> Unit)? = null
) {
    var title by remember { mutableStateOf(initialRoutine?.title.orEmpty()) }
    var cadence by remember { mutableStateOf(RoutineCadence.safeParse(initialRoutine?.cadence)) }
    var category by remember { mutableStateOf(TaskCategory.safeParse(initialRoutine?.category)) }
    var reminderType by remember { mutableStateOf(ReminderType.safeParse(initialRoutine?.reminderType)) }
    var hour by remember { mutableIntStateOf(initialRoutine?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(initialRoutine?.minute ?: 0) }
    var daysMask by remember { mutableIntStateOf(initialRoutine?.daysMask ?: 127) }

    val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.addRoutine, style = MaterialTheme.typography.titleLarge) },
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
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cadence == RoutineCadence.DAILY,
                        onClick = {
                            cadence = RoutineCadence.DAILY
                            daysMask = 127
                        },
                        label = { Text(copy.daily) }
                    )
                    FilterChip(
                        selected = cadence == RoutineCadence.WEEKLY,
                        onClick = { cadence = RoutineCadence.WEEKLY },
                        label = { Text(copy.weekly) }
                    )
                }
                Text(
                    text = "${copy.time}: %02d:%02d".format(hour, minute),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayLabels.forEachIndexed { idx, label ->
                        val bit = 1 shl idx
                        val selected = (daysMask and bit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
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
                        ReminderType.CALL_STYLE to copy.phoneCallReminder
                    ).forEach { (rt, label) ->
                        FilterChip(
                            selected = reminderType == rt,
                            onClick = { reminderType = rt },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (initialRoutine != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(initialRoutine) },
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
                    onSave(
                        RoutineEntity(
                            id = initialRoutine?.id.orEmpty(),
                            title = title.trim().ifEmpty { "Daily Routine" },
                            cadence = cadence.name,
                            hour = hour,
                            minute = minute,
                            daysMask = if (daysMask == 0) 127 else daysMask,
                            category = category.name,
                            active = initialRoutine?.active ?: true,
                            reminderType = reminderType.name
                        )
                    )
                },
                enabled = title.isNotBlank()
            ) {
                Text(copy.save)
            }
        }
    )
}
