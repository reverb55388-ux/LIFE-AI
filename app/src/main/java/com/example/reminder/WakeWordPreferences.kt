package com.example.reminder

import android.content.Context

/**
 * Lightweight local-only preferences for Phase 07 wake-word controls.
 * Stores toggles and sensitivity strictly on device without bumping Room schema version.
 * Never stores audio recordings or analytics.
 */
object WakeWordPreferences {
    private const val PREFS_NAME = "life_ai_wake_word_prefs"
    private const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"
    private const val KEY_BACKGROUND_LISTENING_ENABLED = "background_listening_enabled"
    private const val KEY_SENSITIVITY = "wake_sensitivity"
    private const val KEY_LAST_ACTIVATION_MS = "last_activation_ms"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isWakeWordEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WAKE_WORD_ENABLED, false)

    fun setWakeWordEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WAKE_WORD_ENABLED, enabled).apply()
    }

    fun isBackgroundListeningEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BACKGROUND_LISTENING_ENABLED, false)

    fun setBackgroundListeningEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BACKGROUND_LISTENING_ENABLED, enabled).apply()
    }

    fun getSensitivity(context: Context): Float =
        prefs(context).getFloat(KEY_SENSITIVITY, WakeWordMatcher.DEFAULT_SENSITIVITY).coerceIn(0.1f, 1.0f)

    fun setSensitivity(context: Context, sensitivity: Float) {
        prefs(context).edit().putFloat(KEY_SENSITIVITY, sensitivity.coerceIn(0.1f, 1.0f)).apply()
    }

    fun getLastActivationMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_ACTIVATION_MS, 0L)

    fun setLastActivationMs(context: Context, epochMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_ACTIVATION_MS, epochMs).apply()
    }
}
