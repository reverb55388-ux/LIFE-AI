package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HabitEntity
import com.example.data.LocalizedCopy
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import java.util.Calendar

@Composable
fun ReportsScreen(
    copy: LocalizedCopy,
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>
) {
    var period by remember { mutableIntStateOf(1) } // 0 = Daily, 1 = Weekly, 2 = Monthly

    val filteredTasks = remember(tasks, period) {
        filterTasksForReportPeriod(tasks, period)
    }

    val total = filteredTasks.size
    val completed = filteredTasks.count { it.completed }
    val pct = if (total == 0) 0 else ((completed * 100f) / total).toInt()
    val bestStreak = habits.maxOfOrNull { it.streakDays } ?: if (completed > 0) 1 else 0

    val categoryStats = remember(filteredTasks) {
        TaskCategory.entries.mapNotNull { cat ->
            val items = filteredTasks.filter { it.category == cat.name }
            if (items.isEmpty()) null
            else Triple(cat, items.count { it.completed }, items.size)
        }
    }

    val chartData = remember(pct, period) {
        val base = if (pct == 0) 0.25f else pct / 100f
        when (period) {
            0 -> listOf(
                "6a" to (base * 0.9f).coerceIn(0.2f, 1f),
                "9a" to base.coerceIn(0.25f, 1f),
                "12p" to (base * 0.78f).coerceIn(0.2f, 1f),
                "3p" to (base * 0.68f).coerceIn(0.18f, 1f),
                "6p" to (base * 0.85f).coerceIn(0.2f, 1f),
                "9p" to (base * 0.74f).coerceIn(0.18f, 1f)
            )
            1 -> listOf(
                "S" to (base * 0.72f).coerceIn(0.15f, 1f),
                "M" to (base * 0.85f).coerceIn(0.2f, 1f),
                "T" to (base * 0.65f).coerceIn(0.18f, 1f),
                "W" to (base * 0.92f).coerceIn(0.25f, 1f),
                "T" to base.coerceIn(0.2f, 1f),
                "F" to (base * 0.88f).coerceIn(0.22f, 1f),
                "S" to (base * 0.78f).coerceIn(0.2f, 1f)
            )
            else -> listOf(
                "W1" to (base * 0.68f).coerceIn(0.2f, 1f),
                "W2" to (base * 0.82f).coerceIn(0.2f, 1f),
                "W3" to (base * 0.90f).coerceIn(0.2f, 1f),
                "W4" to base.coerceIn(0.25f, 1f)
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(copy.weeklyReport, style = MaterialTheme.typography.headlineMedium)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = period == 0,
                    onClick = { period = 0 },
                    label = { Text(copy.daily) },
                    modifier = Modifier.testTag("report_daily_chip")
                )
                FilterChip(
                    selected = period == 1,
                    onClick = { period = 1 },
                    label = { Text(copy.weekly) },
                    modifier = Modifier.testTag("report_weekly_chip")
                )
                FilterChip(
                    selected = period == 2,
                    onClick = { period = 2 },
                    label = { Text(copy.monthly) },
                    modifier = Modifier.testTag("report_monthly_chip")
                )
            }
        }

        // KPI Hero Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(copy.completionRate, "$pct%", LifeEmerald, Modifier.weight(1f))
                KpiCard(copy.totalTasks, "$completed/$total", LifeCyanAccent, Modifier.weight(1f))
                KpiCard(copy.streakDays, "${bestStreak}d", LifeBluePrimary, Modifier.weight(1f))
            }
        }

        // Productivity Bar Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(copy.productivity, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    ) {
                        val barCount = chartData.size
                        val slotW = size.width / barCount
                        val barW = slotW * 0.48f
                        chartData.forEachIndexed { i, (_, value) ->
                            val barH = size.height * value
                            val x = i * slotW + (slotW - barW) / 2f
                            val y = size.height - barH
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = if (i % 2 == 0) listOf(LifeCyanAccent, LifeBluePrimary)
                                    else listOf(LifeEmerald, LifeBluePrimary)
                                ),
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        chartData.forEach { (label, _) ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(copy.categoryBreakdown, style = MaterialTheme.typography.titleLarge)
        }

        items(categoryStats, key = { it.first.name }) { (cat, doneCount, catTotal) ->
            val ratio = if (catTotal == 0) 0f else doneCount.toFloat() / catTotal
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(copy.categoryLabel(cat), style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$doneCount / $catTotal",
                            style = MaterialTheme.typography.labelLarge,
                            color = LifeEmerald
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = LifeEmerald,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

internal fun filterTasksForReportPeriod(
    tasks: List<TaskEntity>,
    period: Int,
    nowMs: Long = System.currentTimeMillis()
): List<TaskEntity> {
    val upperBound = nowMs + 86_400_000L
    return when (period) {
        0 -> {
            val start = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val end = start + 86_400_000L - 1L
            tasks.filter { it.scheduledEpochMs in start..end }
        }
        1 -> {
            val cutoff = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -7)
            }.timeInMillis
            tasks.filter { it.scheduledEpochMs in cutoff..upperBound }
        }
        else -> {
            val cutoff = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.DAY_OF_YEAR, -30)
            }.timeInMillis
            tasks.filter { it.scheduledEpochMs in cutoff..upperBound }
        }
    }
}
