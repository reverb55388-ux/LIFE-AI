package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val tasks: List<TaskEntity>,
    val routines: List<RoutineEntity>,
    val habits: List<HabitEntity>,
    val notes: List<NoteEntity>,
    val events: List<EventEntity>,
    val preferences: PreferencesEntity?
)

object BackupManager {
    private const val SCHEMA_VERSION = 2

    fun serialize(
        tasks: List<TaskEntity>,
        routines: List<RoutineEntity>,
        habits: List<HabitEntity> = emptyList(),
        notes: List<NoteEntity> = emptyList(),
        events: List<EventEntity> = emptyList(),
        prefs: PreferencesEntity?
    ): String {
        val root = JSONObject()
        root.put("app", "LIFE_AI")
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMs", System.currentTimeMillis())

        val tasksArr = JSONArray()
        tasks.forEach { t ->
            tasksArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("description", t.description)
                    put("category", t.category)
                    put("priority", t.priority)
                    put("scheduledEpochMs", t.scheduledEpochMs)
                    put("durationMinutes", t.durationMinutes)
                    put("completed", t.completed)
                    put("reminderType", t.reminderType)
                    put("repeatRule", t.repeatRule)
                    put("clientUpdatedAtMs", t.clientUpdatedAtMs)
                    put("deleted", t.deleted)
                }
            )
        }
        root.put("tasks", tasksArr)

        val routinesArr = JSONArray()
        routines.forEach { r ->
            routinesArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("cadence", r.cadence)
                    put("hour", r.hour)
                    put("minute", r.minute)
                    put("daysMask", r.daysMask)
                    put("category", r.category)
                    put("active", r.active)
                    put("reminderType", r.reminderType)
                    put("clientUpdatedAtMs", r.clientUpdatedAtMs)
                    put("deleted", r.deleted)
                }
            )
        }
        root.put("routines", routinesArr)

        val habitsArr = JSONArray()
        habits.forEach { h ->
            habitsArr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("title", h.title)
                    put("targetPerDay", h.targetPerDay)
                    put("todayCount", h.todayCount)
                    put("streakDays", h.streakDays)
                    put("lastCompletedDate", h.lastCompletedDate)
                    put("category", h.category)
                    put("clientUpdatedAtMs", h.clientUpdatedAtMs)
                }
            )
        }
        root.put("habits", habitsArr)

        val notesArr = JSONArray()
        notes.forEach { n ->
            notesArr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("body", n.body)
                    put("pinned", n.pinned)
                    put("updatedAtMs", n.updatedAtMs)
                }
            )
        }
        root.put("notes", notesArr)

        val eventsArr = JSONArray()
        events.forEach { ev ->
            eventsArr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("title", ev.title)
                    put("eventType", ev.eventType)
                    put("eventEpochMs", ev.eventEpochMs)
                    put("notes", ev.notes)
                    put("yearlyRepeat", ev.yearlyRepeat)
                }
            )
        }
        root.put("events", eventsArr)

        if (prefs != null) {
            root.put(
                "preferences",
                JSONObject().apply {
                    put("displayName", prefs.displayName)
                    put("languageCode", prefs.languageCode)
                    put("themeMode", prefs.themeMode)
                    put("voiceGender", prefs.voiceGender)
                    put("voiceEnabled", prefs.voiceEnabled)
                    put("ttsSpeed", prefs.ttsSpeed.toDouble())
                    put("ttsPitch", prefs.ttsPitch.toDouble())
                    put("notificationsEnabled", prefs.notificationsEnabled)
                    put("callRemindersEnabled", prefs.callRemindersEnabled)
                    put("clientUpdatedAtMs", prefs.clientUpdatedAtMs)
                }
            )
        }

        return root.toString(2)
    }

    fun deserialize(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        require(root.optString("app") == "LIFE_AI") { "Invalid LIFE AI backup file." }

        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        val tasks = buildList {
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.getJSONObject(i)
                add(
                    TaskEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title").take(160),
                        description = obj.optString("description", "").take(1000),
                        category = TaskCategory.safeParse(obj.optString("category")).name,
                        priority = TaskPriority.safeParse(obj.optString("priority")).name,
                        scheduledEpochMs = obj.optLong("scheduledEpochMs", System.currentTimeMillis()),
                        durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(5, 1440),
                        completed = obj.optBoolean("completed", false),
                        reminderType = ReminderType.safeParse(obj.optString("reminderType")).name,
                        repeatRule = RepeatRule.safeParse(obj.optString("repeatRule")).name,
                        clientUpdatedAtMs = obj.optLong("clientUpdatedAtMs", System.currentTimeMillis()),
                        deleted = obj.optBoolean("deleted", false),
                        pendingSync = true
                    )
                )
            }
        }

        val routinesArr = root.optJSONArray("routines") ?: JSONArray()
        val routines = buildList {
            for (i in 0 until routinesArr.length()) {
                val obj = routinesArr.getJSONObject(i)
                add(
                    RoutineEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title").take(160),
                        cadence = RoutineCadence.safeParse(obj.optString("cadence")).name,
                        hour = obj.optInt("hour", 6).coerceIn(0, 23),
                        minute = obj.optInt("minute", 0).coerceIn(0, 59),
                        daysMask = obj.optInt("daysMask", 127).coerceIn(0, 127),
                        category = TaskCategory.safeParse(obj.optString("category")).name,
                        active = obj.optBoolean("active", true),
                        reminderType = ReminderType.safeParse(obj.optString("reminderType")).name,
                        clientUpdatedAtMs = obj.optLong("clientUpdatedAtMs", System.currentTimeMillis()),
                        deleted = obj.optBoolean("deleted", false),
                        pendingSync = true
                    )
                )
            }
        }

        val habitsArr = root.optJSONArray("habits") ?: JSONArray()
        val habits = buildList {
            for (i in 0 until habitsArr.length()) {
                val obj = habitsArr.getJSONObject(i)
                add(
                    HabitEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title").take(120),
                        targetPerDay = obj.optInt("targetPerDay", 1).coerceIn(1, 20),
                        todayCount = obj.optInt("todayCount", 0).coerceAtLeast(0),
                        streakDays = obj.optInt("streakDays", 0).coerceAtLeast(0),
                        lastCompletedDate = obj.optString("lastCompletedDate", ""),
                        category = TaskCategory.safeParse(obj.optString("category")).name,
                        clientUpdatedAtMs = obj.optLong("clientUpdatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val notesArr = root.optJSONArray("notes") ?: JSONArray()
        val notes = buildList {
            for (i in 0 until notesArr.length()) {
                val obj = notesArr.getJSONObject(i)
                add(
                    NoteEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title").take(120),
                        body = obj.optString("body", "").take(2000),
                        pinned = obj.optBoolean("pinned", false),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val eventsArr = root.optJSONArray("events") ?: JSONArray()
        val events = buildList {
            for (i in 0 until eventsArr.length()) {
                val obj = eventsArr.getJSONObject(i)
                add(
                    EventEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title").take(120),
                        eventType = EventType.safeParse(obj.optString("eventType")).name,
                        eventEpochMs = obj.optLong("eventEpochMs", System.currentTimeMillis()),
                        notes = obj.optString("notes", "").take(500),
                        yearlyRepeat = obj.optBoolean("yearlyRepeat", true)
                    )
                )
            }
        }

        val prefsObj = root.optJSONObject("preferences")
        val prefs = prefsObj?.let {
            PreferencesEntity(
                id = "settings",
                displayName = it.optString("displayName", "").take(80),
                languageCode = AppLanguage.safeParse(it.optString("languageCode")).code,
                themeMode = ThemeMode.safeParse(it.optString("themeMode")).name,
                voiceGender = VoiceGender.safeParse(it.optString("voiceGender")).name,
                voiceEnabled = it.optBoolean("voiceEnabled", true),
                ttsSpeed = it.optDouble("ttsSpeed", 0.96).toFloat().coerceIn(0.6f, 1.8f),
                ttsPitch = it.optDouble("ttsPitch", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                notificationsEnabled = it.optBoolean("notificationsEnabled", true),
                callRemindersEnabled = it.optBoolean("callRemindersEnabled", true),
                syncEnabled = false,
                clientUpdatedAtMs = it.optLong("clientUpdatedAtMs", System.currentTimeMillis())
            )
        }

        BackupPayload(
            tasks = tasks,
            routines = routines,
            habits = habits,
            notes = notes,
            events = events,
            preferences = prefs
        )
    }
}
