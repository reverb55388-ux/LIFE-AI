package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.HabitEntity
import com.example.data.LocalizedCopy
import com.example.data.NoteEntity
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.habitsSection(
    copy: LocalizedCopy,
    habits: List<HabitEntity>,
    onAddHabit: (String, Int) -> Unit,
    onIncrementHabit: (HabitEntity) -> Unit,
    onDeleteHabit: (String) -> Unit
) {
    item {
        var newHabitTitle by remember { mutableStateOf("") }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(copy.habits, style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newHabitTitle,
                        onValueChange = { newHabitTitle = it },
                        placeholder = { Text("e.g. Drink 8 glasses of water") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newHabitTitle.isNotBlank()) {
                                onAddHabit(newHabitTitle.trim(), 1)
                                newHabitTitle = ""
                            }
                        },
                        modifier = Modifier.testTag("add_habit_button")
                    ) {
                        Icon(Icons.Rounded.Add, null)
                    }
                }
            }
        }
    }

    items(habits, key = { it.id }) { habit ->
        val ratio = if (habit.targetPerDay <= 0) 0f
        else (habit.todayCount.toFloat() / habit.targetPerDay).coerceIn(0f, 1f)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.title, style = MaterialTheme.typography.titleMedium)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = LifeAmber, modifier = Modifier.size(16.dp))
                            Text(
                                "${habit.streakDays}d streak • ${habit.todayCount}/${habit.targetPerDay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onIncrementHabit(habit) },
                            modifier = Modifier.testTag("habit_inc_${habit.id}")
                        ) {
                            Text("+1")
                        }
                        IconButton(onClick = { onDeleteHabit(habit.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = copy.delete)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    color = LifeEmerald,
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
fun FocusTimerCard(
    copy: LocalizedCopy,
    totalSeconds: Int,
    remainingSeconds: Int,
    isRunning: Boolean,
    isBreakMode: Boolean,
    onSelectPreset: (Int, Boolean) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    val progress = if (totalSeconds <= 0) 0f else remainingSeconds.toFloat() / totalSeconds
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isBreakMode) "${copy.focusMode} • Break" else "${copy.focusMode} • Deep Work",
                style = MaterialTheme.typography.titleLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isBreakMode && totalSeconds == 25 * 60,
                    onClick = { onSelectPreset(25, false) },
                    label = { Text("25m Focus") }
                )
                FilterChip(
                    selected = !isBreakMode && totalSeconds == 45 * 60,
                    onClick = { onSelectPreset(45, false) },
                    label = { Text("45m Deep") }
                )
                FilterChip(
                    selected = isBreakMode,
                    onClick = { onSelectPreset(5, true) },
                    label = { Text("5m Break") }
                )
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                Canvas(modifier = Modifier.size(180.dp)) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = if (isBreakMode) LifeEmerald else LifeCyanAccent,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onToggle,
                    modifier = Modifier.testTag("focus_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "Pause" else "Start")
                }
                OutlinedButton(onClick = onReset, modifier = Modifier.testTag("focus_reset_button")) {
                    Icon(Icons.Rounded.Refresh, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
            }
        }
    }
}

fun LazyListScope.notesAndEventsSection(
    copy: LocalizedCopy,
    notes: List<NoteEntity>,
    events: List<EventEntity>,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddEvent: (String, EventType, Long) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    item {
        var noteTitle by remember { mutableStateOf("") }
        var noteBody by remember { mutableStateOf("") }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(copy.notes, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    label = { Text("Note details") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                            onAddNote(noteTitle.ifBlank { noteBody.take(30) }, noteBody)
                            noteTitle = ""
                            noteBody = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_note_button")
                ) {
                    Text(copy.save)
                }
            }
        }
    }

    items(notes, key = { it.id }) { note ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (note.body.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(note.body, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = { onDeleteNote(note.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = copy.delete)
                }
            }
        }
    }

    item {
        var evtTitle by remember { mutableStateOf("") }
        var evtType by remember { mutableStateOf(EventType.BIRTHDAY) }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Cake, null, tint = LifeCyanAccent)
                    Text(copy.events, style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    value = evtTitle,
                    onValueChange = { evtTitle = it },
                    placeholder = { Text("e.g. Mom's Birthday / Doctor Visit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventType.entries.take(3).forEach { type ->
                        FilterChip(
                            selected = evtType == type,
                            onClick = { evtType = type },
                            label = { Text(type.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Button(
                    onClick = {
                        if (evtTitle.isNotBlank()) {
                            onAddEvent(evtTitle.trim(), evtType, System.currentTimeMillis() + 86_400_000L)
                            evtTitle = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_event_button")
                ) {
                    Text(copy.save)
                }
            }
        }
    }

    items(events, key = { it.id }) { evt ->
        val locale = LocalLocale.current.platformLocale
        val dateText = SimpleDateFormat("dd MMM yyyy", locale).format(Date(evt.eventEpochMs))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(evt.title, style = MaterialTheme.typography.titleSmall)
                    Surface(
                        color = LifeBluePrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "${evt.eventType} • $dateText",
                            style = MaterialTheme.typography.labelSmall,
                            color = LifeCyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(onClick = { onDeleteEvent(evt.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = copy.delete)
                }
            }
        }
    }
}
