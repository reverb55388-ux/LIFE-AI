package com.example.calling

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local, app-specific call history store.
 * Avoids requesting the restricted system READ_CALL_LOG permission and keeps zero data in the cloud.
 */
object CallHistoryStore {
    private const val PREFS_NAME = "life_ai_call_history"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 50

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): List<CallHistoryEntry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null).orEmpty()
        return deserialize(raw)
    }

    fun append(
        context: Context,
        contactName: String,
        phoneNumber: String,
        status: String,
        method: String,
        simLabel: String? = null,
        note: String? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): List<CallHistoryEntry> {
        val entry = CallHistoryEntry(
            id = UUID.randomUUID().toString(),
            contactName = contactName.ifBlank { phoneNumber },
            phoneNumber = phoneNumber,
            timestampMs = timestampMs,
            status = status,
            method = method,
            simLabel = simLabel,
            note = note
        )
        val updated = (listOf(entry) + load(context)).take(MAX_ENTRIES)
        prefs(context).edit().putString(KEY_ENTRIES, serialize(updated)).apply()
        return updated
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_ENTRIES).apply()
    }

    fun serialize(entries: List<CallHistoryEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            val obj = JSONObject().apply {
                put("id", e.id)
                put("contactName", e.contactName)
                put("phoneNumber", e.phoneNumber)
                put("timestampMs", e.timestampMs)
                put("status", e.status)
                put("method", e.method)
                if (e.simLabel != null) put("simLabel", e.simLabel)
                if (e.note != null) put("note", e.note)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserialize(raw: String): List<CallHistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val number = o.optString("phoneNumber").trim()
                    if (number.isEmpty()) continue
                    add(
                        CallHistoryEntry(
                            id = o.optString("id").ifBlank { "hist_$i" },
                            contactName = o.optString("contactName").ifBlank { number },
                            phoneNumber = number,
                            timestampMs = o.optLong("timestampMs", 0L),
                            status = o.optString("status", "UNKNOWN"),
                            method = o.optString("method", CallLaunchMethod.ACTION_DIAL.label),
                            simLabel = o.optString("simLabel").takeIf { it.isNotBlank() },
                            note = o.optString("note").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
