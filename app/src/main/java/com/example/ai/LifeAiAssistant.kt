package com.example.ai

import android.util.Log
import com.example.data.AppLanguage
import com.example.data.ReminderType
import com.example.data.SmartScheduleSuggestion
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "LifeAiAssistant"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class LifeAiAssistant {

    private fun systemInstructionFor(languageCode: String): Content {
        val lang = AppLanguage.safeParse(languageCode)
        return content {
            text(
                "You are LIFE AI, a warm, concise, practical personal productivity assistant. " +
                    "Always reply in ${lang.nativeLabel} (${lang.code}) unless the user writes in another language. " +
                    "Help the user plan daily/weekly routines, manage tasks, stay consistent with prayers/health/work/study, " +
                    "and give actionable advice. Keep replies crisp and easy to read on mobile."
            )
        }
    }

    private val smartPlanSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Brief 1-sentence encouragement and plan overview."),
            "items" to Schema.array(
                description = "Ordered list of scheduled routine blocks for the day.",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short task title (max 6 words)."),
                        "description" to Schema.string(description = "Brief actionable note."),
                        "category" to Schema.enumeration(
                            values = TaskCategory.entries.map { it.name },
                            description = "Task category"
                        ),
                        "priority" to Schema.enumeration(
                            values = TaskPriority.entries.map { it.name },
                            description = "Task priority"
                        ),
                        "hour" to Schema.integer(description = "Start hour in 24h format (0-23)."),
                        "minute" to Schema.integer(description = "Start minute (0-59)."),
                        "durationMinutes" to Schema.integer(description = "Duration in minutes (15-180)."),
                        "reminderType" to Schema.enumeration(
                            values = ReminderType.entries.map { it.name },
                            description = "Reminder mode"
                        )
                    )
                )
            )
        )
    )

    private fun buildChatModel(modelName: String, level: ThinkingLevel, languageCode: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemInstructionFor(languageCode),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun buildPlannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryPlanner by lazy {
        buildPlannerModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackPlanner by lazy {
        buildPlannerModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        history: List<Pair<String, String>>,
        languageCode: String,
        taskContextSummary: String,
        memoryContext: String = "",
        onChunk: (String) -> Unit
    ): String {
        val primary = buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, languageCode)
        val fallback = buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, languageCode)
        val chatHistory = history.takeLast(8).map { (role, text) ->
            content(if (role == "model") "model" else "user") { text(text) }
        }
        val contextualPrompt = buildString {
            append("Current schedule context: ")
            append(taskContextSummary)
            if (memoryContext.isNotBlank()) {
                append("\n\n")
                append(memoryContext)
            }
            append("\n\nUser request: ")
            append(prompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun generateSmartSchedule(
        goalPrompt: String,
        languageCode: String
    ): Pair<String, List<SmartScheduleSuggestion>> {
        val lang = AppLanguage.safeParse(languageCode)
        val prompt = "Create a realistic daily schedule (5 to 8 blocks) matching this goal in ${lang.nativeLabel} (${lang.code}): $goalPrompt. " +
            "Return valid JSON conforming to the schema. Keep titles concise and times non-overlapping."

        val jsonText = runWithFallback(primaryPlanner, fallbackPlanner) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(jsonText.isNotBlank()) { "AI returned an empty schedule." }

        val root = JSONObject(jsonText)
        val summary = root.optString("summary", "")
        val itemsArr = root.optJSONArray("items") ?: throw IllegalStateException("Missing schedule items")
        val suggestions = buildList {
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.getJSONObject(i)
                add(
                    SmartScheduleSuggestion(
                        title = obj.getString("title").take(160),
                        description = obj.optString("description", "").take(300),
                        category = TaskCategory.safeParse(obj.optString("category")),
                        priority = TaskPriority.safeParse(obj.optString("priority")),
                        hour = obj.optInt("hour", 8).coerceIn(0, 23),
                        minute = obj.optInt("minute", 0).coerceIn(0, 59),
                        durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(15, 180),
                        reminderType = ReminderType.safeParse(obj.optString("reminderType"))
                    )
                )
            }
        }
        return summary to suggestions
    }
}
