package com.example

import com.example.ai.AriaCommandBrain
import com.example.ai.AriaLocalAction
import com.example.ai.CallVoiceIntent
import com.example.data.BackupManager
import com.example.data.EventEntity
import com.example.data.HabitEntity
import com.example.data.MessagingApp
import com.example.data.NoteEntity
import com.example.data.PreferencesEntity
import com.example.data.RoutineEntity
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AriaUnitTest {

    @Test
    fun `parseCallReply handles EN BN AR responses`() {
        assertEquals(CallVoiceIntent.ConfirmDone, AriaCommandBrain.parseCallReply("Yes, I'll do it now"))
        assertEquals(CallVoiceIntent.ConfirmDone, AriaCommandBrain.parseCallReply("হ্যাঁ করব"))
        assertEquals(CallVoiceIntent.Snooze(10), AriaCommandBrain.parseCallReply("Snooze 10 minutes"))
        assertEquals(CallVoiceIntent.Reschedule(60), AriaCommandBrain.parseCallReply("Delay 1 hour"))
        assertEquals(CallVoiceIntent.Tomorrow, AriaCommandBrain.parseCallReply("আগামীকাল"))
        assertEquals(CallVoiceIntent.Dismiss, AriaCommandBrain.parseCallReply("No, dismiss"))
    }

    @Test
    fun `health routine adaptation preserves prayer and urgent tasks`() {
        val tasks = listOf(
            TaskEntity(id = "t1", title = "Fajr Prayer", category = TaskCategory.PRAYER.name, priority = TaskPriority.URGENT.name, scheduledEpochMs = 1000L),
            TaskEntity(id = "t2", title = "Deep Work", category = TaskCategory.WORK.name, priority = TaskPriority.MEDIUM.name, scheduledEpochMs = 2000L)
        )
        val result = AriaCommandBrain.processUserInput("I am sick and didn't sleep well", tasks, "en")
        assertTrue(result is AriaLocalAction.ProposeHealthAdjustment)
        val proposal = (result as AriaLocalAction.ProposeHealthAdjustment).proposal
        assertEquals(1, proposal.fixedTasks.size)
        assertEquals("t1", proposal.fixedTasks.first().id)
        assertEquals(1, proposal.flexibleTasks.size)
        assertTrue(proposal.disclaimer.contains("medical", ignoreCase = true))
    }

    @Test
    fun `messaging command extracts WhatsApp recipient and message`() {
        val result = AriaCommandBrain.processUserInput(
            "Send a WhatsApp message to Rahim saying I will be 10 minutes late",
            emptyList(),
            "en"
        )
        assertTrue(result is AriaLocalAction.PrepareMessage)
        val prep = result as AriaLocalAction.PrepareMessage
        assertEquals(MessagingApp.WHATSAPP, prep.app)
        assertEquals("Rahim", prep.recipientQuery)
        assertEquals("I will be 10 minutes late", prep.messageBody)
    }

    @Test
    fun `snoozeEntityId normalizes repeated snoozes`() {
        assertEquals("task_1_snooze", com.example.reminder.AlarmScheduler.snoozeEntityId("task_1"))
        assertEquals("task_1_snooze", com.example.reminder.AlarmScheduler.snoozeEntityId("task_1_snooze"))
    }

    @Test
    fun `computeNextRoutineTriggerMs returns future timestamp for valid mask and null for zero`() {
        assertEquals(null, com.example.reminder.AlarmScheduler.computeNextRoutineTriggerMs(6, 0, 0))
        val next = com.example.reminder.AlarmScheduler.computeNextRoutineTriggerMs(6, 0, 127)
        assertTrue(next != null && next > System.currentTimeMillis())
    }

    @Test
    fun `filterTasksForReportPeriod separates daily weekly and monthly windows`() {
        val now = 1_750_000_000_000L
        val dayMs = 86_400_000L
        val tToday = TaskEntity(id = "today", title = "Today", scheduledEpochMs = now)
        val tWeek = TaskEntity(id = "week", title = "Five days ago", scheduledEpochMs = now - 5 * dayMs)
        val tMonth = TaskEntity(id = "month", title = "Fifteen days ago", scheduledEpochMs = now - 15 * dayMs)
        val tOld = TaskEntity(id = "old", title = "Forty five days ago", scheduledEpochMs = now - 45 * dayMs)
        val all = listOf(tToday, tWeek, tMonth, tOld)

        val daily = com.example.ui.screens.filterTasksForReportPeriod(all, period = 0, nowMs = now)
        val weekly = com.example.ui.screens.filterTasksForReportPeriod(all, period = 1, nowMs = now)
        val monthly = com.example.ui.screens.filterTasksForReportPeriod(all, period = 2, nowMs = now)

        assertEquals(listOf("today"), daily.map { it.id })
        assertEquals(listOf("today", "week"), weekly.map { it.id })
        assertEquals(listOf("today", "week", "month"), monthly.map { it.id })
    }

    @Test
    fun `aria command brain handles quick task note and today summary offline`() {
        val taskRes = AriaCommandBrain.processUserInput("add task Drink water", emptyList(), "en")
        assertTrue(taskRes is AriaLocalAction.CreateQuickTask)
        assertEquals("Drink water", (taskRes as AriaLocalAction.CreateQuickTask).title)

        val noteRes = AriaCommandBrain.processUserInput("save note Buy dates and milk", emptyList(), "en")
        assertTrue(noteRes is AriaLocalAction.CreateQuickNote)

        val tasks = listOf(TaskEntity(id = "1", title = "Fajr", scheduledEpochMs = 1_000L, completed = false))
        val summaryRes = AriaCommandBrain.processUserInput("today's tasks", tasks, "en")
        assertTrue(summaryRes is AriaLocalAction.DirectReply)
        assertTrue((summaryRes as AriaLocalAction.DirectReply).responseText.contains("Fajr"))
    }
}
