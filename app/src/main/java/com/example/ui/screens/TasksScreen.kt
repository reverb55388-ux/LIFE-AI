package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.HabitEntity
import com.example.data.LocalizedCopy
import com.example.data.NoteEntity
import com.example.data.ReminderType
import com.example.data.RoutineEntity
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TasksScreen(
    copy: LocalizedCopy,
    tasks: List<TaskEntity>,
    routines: List<RoutineEntity>,
    habits: List<HabitEntity>,
    notes: List<NoteEntity>,
    events: List<EventEntity>,
    initialSection: Int = 0,
    focusTotalSeconds: Int,
    focusRemainingSeconds: Int,
    focusRunning: Boolean,
    focusBreakMode: Boolean,
    onToggleTask: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onAddTask: () -> Unit,
    onToggleRoutine: (RoutineEntity) -> Unit,
    onEditRoutine: (RoutineEntity) -> Unit,
    onAddRoutine: () -> Unit,
    onAddHabit: (String, Int) -> Unit,
    onIncrementHabit: (HabitEntity) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onSelectFocusPreset: (Int, Boolean) -> Unit,
    onToggleFocus: () -> Unit,
    onResetFocus: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddEvent: (String, EventType, Long) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    var section by remember { mutableIntStateOf(initialSection) } // 0=Tasks, 1=Routines, 2=Habits, 3=Focus, 4=Notes/Events
    LaunchedEffect(initialSection) {
        section = initialSection
    }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Active, 2=Done
    var query by remember { mutableStateOf("") }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    val filteredTasks = remember(tasks, filterMode, query) {
        tasks.filter { task ->
            val matchesFilter = when (filterMode) {
                1 -> !task.completed
                2 -> task.completed
                else -> true
            }
            val matchesQuery = query.isBlank() ||
                task.title.contains(query, ignoreCase = true) ||
                task.description.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val heading = when (section) {
                    0 -> copy.navTasks
                    1 -> copy.routines
                    2 -> copy.habits
                    3 -> copy.focusMode
                    else -> copy.notes
                }
                Text(text = heading, style = MaterialTheme.typography.headlineMedium)
                if (section == 0 || section == 1) {
                    Button(
                        onClick = { if (section == 0) onAddTask() else onAddRoutine() },
                        modifier = Modifier.testTag("tasks_screen_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Text(if (section == 0) copy.addTask else copy.addRoutine)
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = section == 0,
                        onClick = { section = 0 },
                        label = { Text("${copy.navTasks} (${tasks.size})") },
                        modifier = Modifier.testTag("segment_tasks")
                    )
                }
                item {
                    FilterChip(
                        selected = section == 1,
                        onClick = { section = 1 },
                        label = { Text("${copy.routines} (${routines.size})") },
                        modifier = Modifier.testTag("segment_routines")
                    )
                }
                item {
                    FilterChip(
                        selected = section == 2,
                        onClick = { section = 2 },
                        label = { Text("${copy.habits} (${habits.size})") },
                        modifier = Modifier.testTag("segment_habits")
                    )
                }
                item {
                    FilterChip(
                        selected = section == 3,
                        onClick = { section = 3 },
                        label = { Text(copy.focusMode) },
                        modifier = Modifier.testTag("segment_focus")
                    )
                }
                item {
                    FilterChip(
                        selected = section == 4,
                        onClick = { section = 4 },
                        label = { Text("${copy.notes} & ${copy.events}") },
                        modifier = Modifier.testTag("segment_notes")
                    )
                }
            }
        }

        when (section) {
            0 -> {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        placeholder = { Text(copy.allTasks + "...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tasks_search_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, label = { Text(copy.allTasks) })
                        FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, label = { Text(copy.active) })
                        FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, label = { Text(copy.done) })
                    }
                }

                if (filteredTasks.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(copy.noTasksTitle, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    copy.noTasksHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredTasks, key = { it.id }) { task ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onEditTask(task) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleTask(task) }) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = task.title,
                                        tint = if (task.completed) LifeEmerald else LifeAmber
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = copy.categoryLabel(TaskCategory.safeParse(task.category)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = "${timeFmt.format(Date(task.scheduledEpochMs))} • ${task.durationMinutes}m",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val rt = ReminderType.safeParse(task.reminderType)
                                if (rt != ReminderType.NONE) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.padding(end = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (rt) {
                                                ReminderType.CALL_STYLE -> Icons.Rounded.Call
                                                ReminderType.ALARM -> Icons.Rounded.Alarm
                                                else -> Icons.Rounded.NotificationsActive
                                            },
                                            contentDescription = rt.name,
                                            tint = if (rt == ReminderType.CALL_STYLE) LifeEmerald else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(6.dp).size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                items(routines, key = { it.id }) { routine ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onEditRoutine(routine) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(routine.title, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${routine.cadence} • %02d:%02d".format(routine.hour, routine.minute),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = copy.categoryLabel(TaskCategory.safeParse(routine.category)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(checked = routine.active, onCheckedChange = { onToggleRoutine(routine) })
                        }
                    }
                }
            }

            2 -> habitsSection(copy, habits, onAddHabit, onIncrementHabit, onDeleteHabit)

            3 -> item {
                FocusTimerCard(
                    copy = copy,
                    totalSeconds = focusTotalSeconds,
                    remainingSeconds = focusRemainingSeconds,
                    isRunning = focusRunning,
                    isBreakMode = focusBreakMode,
                    onSelectPreset = onSelectFocusPreset,
                    onToggle = onToggleFocus,
                    onReset = onResetFocus
                )
            }

            else -> notesAndEventsSection(copy, notes, events, onAddNote, onDeleteNote, onAddEvent, onDeleteEvent)
        }
    }
}
