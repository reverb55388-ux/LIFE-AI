package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LocalizedCopy
import com.example.data.ReminderType
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBlueDeep
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    copy: LocalizedCopy,
    tasks: List<TaskEntity>,
    displayName: String,
    isDark: Boolean,
    isSignedIn: Boolean,
    pendingSyncCount: Int,
    onToggleTheme: () -> Unit,
    onOpenAiChat: () -> Unit,
    onOpenSmartScheduler: () -> Unit,
    onAddTask: () -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onViewAllTasks: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onPreviewCallReminder: () -> Unit,
    onOpenVoiceAssistant: () -> Unit = onOpenAiChat,
    onOpenAiCalling: () -> Unit = {},
    onOpenMemory: () -> Unit = {}
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val locale = LocalLocale.current.platformLocale
    val timeFmt = remember(locale) { SimpleDateFormat("hh:mm a", locale) }
    val dateFmt = remember(locale) { SimpleDateFormat("EEEE, d MMM yyyy", locale) }
    val completedCount = tasks.count { it.completed }
    val totalCount = tasks.size
    val progress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
    val nextTask = tasks.filter { !it.completed }.minByOrNull { it.scheduledEpochMs }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Brand & Greeting Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(
                                Brush.linearGradient(listOf(LifeBluePrimary, LifeCyanAccent)),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (displayName.ifBlank { "LA" }).take(2).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Column {
                        Text(
                            text = copy.greeting,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = copy.greetingSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = copy.appearance,
                            tint = if (isDark) LifeAmber else LifeBlueDeep
                        )
                    }
                    IconButton(
                        onClick = onPreviewCallReminder,
                        modifier = Modifier.testTag("call_preview_bell")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = copy.testCallReminder,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 2. Hero Live Clock & Date Card (Blue Gradient matching banner)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0B46C6), Color(0xFF1E78FF), Color(0xFF06A8E8))
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = copy.cloudSync,
                                tint = if (isSignedIn) Color(0xFF90FFBA) else Color(0xFFD6E9FF),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dateFmt.format(Date(nowMs)),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE3F2FF)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = timeFmt.format(Date(nowMs)),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (pendingSyncCount > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = copy.pendingChanges(pendingSyncCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFE082)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(Color.White.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = "Today",
                            tint = LifeAmber,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }

        // 3. Bento Stats Row: Progress Ring + Next Task Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Progress Ring Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                            val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            Canvas(modifier = Modifier.size(84.dp)) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = LifeEmerald,
                                    startAngle = -90f,
                                    sweepAngle = progress * 360f,
                                    useCenter = false,
                                    style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = copy.todayProgress,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = copy.tasksCompletedRatio(completedCount, totalCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Next Task Highlight Card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { if (nextTask != null) onEditTask(nextTask) else onAddTask() },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E53D9)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (nextTask?.category == TaskCategory.PRAYER.name) {
                                    Icons.Rounded.Mosque
                                } else {
                                    Icons.Rounded.Schedule
                                },
                                contentDescription = copy.nextTask,
                                tint = LifeCyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = copy.nextTask,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFD6E9FF)
                            )
                        }
                        Column {
                            Text(
                                text = nextTask?.title ?: copy.noUpcomingTask,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (nextTask != null) timeFmt.format(Date(nextTask.scheduledEpochMs))
                                else copy.addTask,
                                style = MaterialTheme.typography.labelLarge,
                                color = LifeCyanAccent
                            )
                        }
                    }
                }
            }
        }

        // 4. Quick Actions Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Mic,
                        label = "ARIA Voice",
                        accent = LifeCyanAccent,
                        tag = "quick_voice_assistant",
                        onClick = onOpenVoiceAssistant
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Call,
                        label = "AI Call",
                        accent = LifeEmerald,
                        tag = "quick_ai_call",
                        onClick = onOpenAiCalling
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Psychology,
                        label = "Memory",
                        accent = LifeCyanAccent,
                        tag = "quick_memory",
                        onClick = onOpenMemory
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = copy.aiAssistant,
                        accent = LifeBluePrimary,
                        tag = "quick_ai_chat",
                        onClick = onOpenAiChat
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Schedule,
                        label = copy.smartScheduler,
                        accent = LifeBluePrimary,
                        tag = "quick_smart_scheduler",
                        onClick = onOpenSmartScheduler
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Call,
                        label = copy.phoneCallReminder,
                        accent = LifeEmerald,
                        tag = "quick_call_preview",
                        onClick = onPreviewCallReminder
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Add,
                        label = copy.addTask,
                        accent = LifeAmber,
                        tag = "quick_add_task",
                        onClick = onAddTask
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.NotificationsActive,
                        label = copy.focusMode,
                        accent = LifeCyanAccent,
                        tag = "quick_focus_mode",
                        onClick = onOpenFocusMode
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.CheckCircle,
                        label = copy.habits,
                        accent = LifeEmerald,
                        tag = "quick_habits",
                        onClick = onOpenHabits
                    )
                }
            }
        }

        // 5. Today's Schedule Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = copy.todaySchedule,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onViewAllTasks) {
                    Text(copy.viewAll, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }

        // 6. Task Rows
        if (tasks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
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
            items(tasks.take(6), key = { it.id }) { task ->
                DashboardTaskRow(
                    task = task,
                    timeText = timeFmt.format(Date(task.scheduledEpochMs)),
                    completedLabel = copy.completed,
                    onToggle = { onToggleTask(task) },
                    onEdit = { onEditTask(task) }
                )
            }
        }

        // 7. Trust Badges (matching bottom strip of LIFE AI banner)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrustChip(Icons.Rounded.AutoAwesome, copy.freeFirstTag, Modifier.weight(1f))
                TrustChip(Icons.Rounded.CloudOff, copy.offlineFirstBadge, Modifier.weight(1f))
                TrustChip(Icons.Rounded.Security, copy.secureDataTag, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(accent.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DashboardTaskRow(
    task: TaskEntity,
    timeText: String,
    completedLabel: String,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val reminderIcon = when (ReminderType.safeParse(task.reminderType)) {
        ReminderType.CALL_STYLE -> Icons.Rounded.Call
        ReminderType.ALARM -> Icons.Rounded.Alarm
        ReminderType.NOTIFICATION -> Icons.Rounded.NotificationsActive
        ReminderType.NONE -> null
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("toggle_task_${task.id}")
            ) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = task.title,
                    tint = if (task.completed) LifeEmerald else LifeAmber,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (task.completed) {
                    Text(
                        text = completedLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = LifeEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (reminderIcon != null && !task.completed) {
                    Icon(
                        imageVector = reminderIcon,
                        contentDescription = task.reminderType,
                        tint = if (task.reminderType == ReminderType.CALL_STYLE.name) LifeEmerald else LifeAmber,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
        }
    }
}

@Composable
private fun TrustChip(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
