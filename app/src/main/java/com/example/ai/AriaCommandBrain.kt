package com.example.ai

import com.example.calling.CallCommandUtils
import com.example.memory.MemoryCommand
import com.example.memory.MemoryCommandParser
import com.example.data.AppLanguage
import com.example.data.MessagingApp
import com.example.data.TaskCategory
import com.example.data.TaskEntity
import com.example.data.TaskPriority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface CallVoiceIntent {
    data object ConfirmDone : CallVoiceIntent
    data class Snooze(val minutes: Int) : CallVoiceIntent
    data class Reschedule(val minutes: Int) : CallVoiceIntent
    data object Tomorrow : CallVoiceIntent
    data object Dismiss : CallVoiceIntent
    data object Unknown : CallVoiceIntent
}

data class HealthAdjustmentProposal(
    val conditionSummary: String,
    val fixedTasks: List<TaskEntity>,
    val flexibleTasks: List<TaskEntity>,
    val shiftMinutes: Int = 120,
    val restTitle: String,
    val disclaimer: String
)

sealed interface AriaLocalAction {
    data class DirectReply(val responseText: String, val speak: Boolean = true) : AriaLocalAction
    data class ProposeHealthAdjustment(val proposal: HealthAdjustmentProposal) : AriaLocalAction
    data class PrepareMessage(
        val app: MessagingApp,
        val recipientQuery: String,
        val messageBody: String
    ) : AriaLocalAction

    data class InitiateCallQuery(val rawQuery: String) : AriaLocalAction
    data class MemoryAction(val command: MemoryCommand) : AriaLocalAction
    data class CreateQuickTask(val title: String, val category: TaskCategory) : AriaLocalAction
    data class CreateQuickNote(val title: String, val body: String) : AriaLocalAction
    data object FallbackToAi : AriaLocalAction
}

object AriaCommandBrain {

    private val HEALTH_KEYWORDS = listOf(
        "sick", "ill", "fever", "tired", "exhausted", "fatigue", "headache",
        "didn't sleep", "did not sleep", "not feeling well", "unwell", "pain",
        "অসুস্থ", "জ্বর", "ক্লান্ত", "ঘুম হয়নি", "ভালো লাগছে না", "মাথাব্যথা",
        "مريض", "متعب", "حمى", "صداع", "لم أنم", "تعبان"
    )

    private val TASK_QUERY_KEYWORDS = listOf(
        "today's task", "todays task", "today task", "my tasks", "pending task",
        "what's next", "whats next", "my schedule", "today schedule",
        "আজকের কাজ", "বাকি কাজ", "পরবর্তী কাজ", "আমার রুটিন",
        "مهام اليوم", "المهام", "جدولي"
    )

    fun parseCallReply(spoken: String): CallVoiceIntent {
        val text = spoken.trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return CallVoiceIntent.Unknown

        if (listOf("tomorrow", "next day", "আগামীকাল", "কাল", "غدا", "بكرة").any { it in text }) {
            return CallVoiceIntent.Tomorrow
        }
        if (listOf("hour", "delay", "reschedule", "postpone", "ঘণ্টা", "পরিবর্তন", "পিছিয়ে", "ساعة", "تأجيل").any { it in text }) {
            return CallVoiceIntent.Reschedule(60)
        }
        if (listOf("snooze", "later", "wait", "10 min", "ten min", "পরে", "১০ মিনিট", "অপেক্ষা", "غفوة", "لاحقا", "دقائق").any { it in text }) {
            return CallVoiceIntent.Snooze(10)
        }
        if (listOf("yes", "yeah", "yep", "ok", "okay", "sure", "done", "do it", "now", "start",
                "হ্যাঁ", "জি", "করব", "শুরু", "হয়েছে", "ঠিক আছে",
                "نعم", "أجل", "حسنا", "موافق", "الآن", "تم").any { it in text }) {
            return CallVoiceIntent.ConfirmDone
        }
        if (listOf("no", "cancel", "dismiss", "skip", "stop", "না", "বাদ", "বন্ধ", "لا", "إلغاء", "توقف").any { it in text }) {
            return CallVoiceIntent.Dismiss
        }
        return CallVoiceIntent.Unknown
    }

    fun processUserInput(
        input: String,
        tasks: List<TaskEntity>,
        languageCode: String
    ): AriaLocalAction {
        val clean = input.trim()
        val lower = clean.lowercase(Locale.ROOT)
        val lang = AppLanguage.safeParse(languageCode)

        // 1. Messaging prep intent (WhatsApp / Messenger / IMO)
        parseMessagingCommand(clean, lower)?.let { return it }

        // 1B. Local AI-assisted calling command (bn/en/ar) — never sends contact names to cloud LLM
        CallCommandUtils.extractCallTarget(clean)?.let { target ->
            return AriaLocalAction.InitiateCallQuery(target)
        }

        // 1C. Local Personal Memory commands (bn/en/ar) — user approval & privacy checks enforced
        val memoryCmd = MemoryCommandParser.parse(clean)
        if (memoryCmd !is MemoryCommand.None) {
            return AriaLocalAction.MemoryAction(memoryCmd)
        }

        // 2. Health / Fatigue / Sleep-loss schedule adaptation
        if (HEALTH_KEYWORDS.any { it in lower }) {
            val pending = tasks.filter { !it.completed && !it.deleted }
            val fixed = pending.filter {
                it.category == TaskCategory.PRAYER.name || it.priority == TaskPriority.URGENT.name
            }
            val flexible = pending.filter { it !in fixed }
            val restTitle = when (lang) {
                AppLanguage.BENGALI -> "বিশ্রাম, পানি পান ও হালকা রিকভারি"
                AppLanguage.ARABIC -> "راحة وشرب الماء والتعافي"
                AppLanguage.ENGLISH -> "Rest, hydration & recovery break"
            }
            val disclaimer = when (lang) {
                AppLanguage.BENGALI -> "দ্রষ্টব্য: ARIA কেবল আপনার সময়সূচি সাজাতে সাহায্য করে, এটি কোনো চিকিৎসা পরামর্শ নয়। প্রয়োজনে চিকিৎসকের পরামর্শ নিন।"
                AppLanguage.ARABIC -> "ملاحظة: تساعد ARIA في تعديل جدولك فقط ولا تقدم نصائح طبية. استشر طبيبًا عند الحاجة."
                AppLanguage.ENGLISH -> "Note: ARIA adjusts your schedule only and does not provide medical advice. Consult a doctor if needed."
            }
            return AriaLocalAction.ProposeHealthAdjustment(
                HealthAdjustmentProposal(
                    conditionSummary = clean,
                    fixedTasks = fixed,
                    flexibleTasks = flexible,
                    shiftMinutes = 120,
                    restTitle = restTitle,
                    disclaimer = disclaimer
                )
            )
        }

        // 3. Offline Today / Pending Task Query
        if (TASK_QUERY_KEYWORDS.any { it in lower }) {
            val pending = tasks.filter { !it.completed && !it.deleted }.sortedBy { it.scheduledEpochMs }
            val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
            val reply = if (pending.isEmpty()) {
                when (lang) {
                    AppLanguage.BENGALI -> "আপনার আজকের সব কাজ সম্পন্ন হয়েছে!"
                    AppLanguage.ARABIC -> "أحسنت! تم إنجاز جميع مهامك المجدولة."
                    AppLanguage.ENGLISH -> "All your scheduled tasks are completed!"
                }
            } else {
                val preview = pending.take(4).joinToString("\n") {
                    "• ${it.title} (${timeFmt.format(Date(it.scheduledEpochMs))})"
                }
                when (lang) {
                    AppLanguage.BENGALI -> "আপনার ${pending.size}টি কাজ বাকি আছে:\n$preview"
                    AppLanguage.ARABIC -> "لديك ${pending.size} مهام قيد الانتظار:\n$preview"
                    AppLanguage.ENGLISH -> "You have ${pending.size} pending tasks:\n$preview"
                }
            }
            return AriaLocalAction.DirectReply(reply)
        }

        // 4. Quick Offline Note Creation
        val notePrefixes = listOf("save note ", "take a note ", "note: ", "নোট: ", "নোট সেভ ")
        for (prefix in notePrefixes) {
            if (lower.startsWith(prefix)) {
                val body = clean.drop(prefix.length).trim()
                if (body.isNotEmpty()) {
                    return AriaLocalAction.CreateQuickNote(
                        title = body.take(42),
                        body = body
                    )
                }
            }
        }

        // 5. Quick Offline Task Creation
        val taskPrefixes = listOf("add task ", "create task ", "remind me to ", "নতুন কাজ ", "কাজ যোগ ")
        for (prefix in taskPrefixes) {
            if (lower.startsWith(prefix)) {
                val title = clean.drop(prefix.length).trim()
                if (title.isNotEmpty()) {
                    val cat = if (lower.contains("prayer") || lower.contains("namaz") || lower.contains("নামাজ")) {
                        TaskCategory.PRAYER
                    } else if (lower.contains("study") || lower.contains("read") || lower.contains("পড়া")) {
                        TaskCategory.STUDY
                    } else {
                        TaskCategory.PERSONAL
                    }
                    return AriaLocalAction.CreateQuickTask(title = title.take(120), category = cat)
                }
            }
        }

        return AriaLocalAction.FallbackToAi
    }

    private fun parseMessagingCommand(clean: String, lower: String): AriaLocalAction.PrepareMessage? {
        val app = when {
            lower.contains("whatsapp") || lower.contains("হোয়াটসঅ্যাপ") || lower.contains("واتساب") -> MessagingApp.WHATSAPP
            lower.contains("messenger") || lower.contains("মেসেঞ্জার") || lower.contains("ماسنجر") -> MessagingApp.MESSENGER
            lower.contains(" imo") || lower.startsWith("imo ") || lower.contains("ইমো") -> MessagingApp.IMO
            else -> null
        } ?: return null

        val hasActionVerb = listOf(
            "send", "message", "text", "msg", "write", "tell",
            "মেসেজ", "পাঠাও", "লিখো", "أرسل", "رسالة"
        ).any { it in lower }
        if (!hasActionVerb) return null

        // Pattern: "... to <recipient> saying/that/: <body...>"
        val toRegex = Regex(
            """(?i)\bto\s+([^:]+?)\s+(?:saying|that|msg|message|:)\s+(.+)$"""
        )
        val match = toRegex.find(clean)
        if (match != null) {
            val recipient = match.groupValues[1]
                .replace(Regex("(?i)\\b(on|via|in)\\s+(whatsapp|messenger|imo)\\b"), "")
                .trim()
            val body = match.groupValues[2].trim()
            if (recipient.isNotBlank() && body.isNotBlank()) {
                return AriaLocalAction.PrepareMessage(app, recipient, body)
            }
        }

        // Pattern: "send whatsapp to <recipient>: <body>" or fallback body
        val simpleTo = Regex("""(?i)\bto\s+([A-Za-z0-9\u0980-\u09FF\u0600-\u06FF ._-]{2,32})""")
            .find(clean)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        val colonSplit = clean.split(":", limit = 2)
        val body = if (colonSplit.size == 2 && colonSplit[1].isNotBlank()) {
            colonSplit[1].trim()
        } else {
            clean
        }
        return AriaLocalAction.PrepareMessage(app, simpleTo, body)
    }
}
