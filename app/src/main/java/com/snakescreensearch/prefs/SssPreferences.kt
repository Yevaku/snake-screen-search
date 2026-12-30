package com.snakescreensearch.prefs

import android.content.Context
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.search.SearchProvider
import org.json.JSONArray

/** Entrada del historial local de búsquedas (nunca sale del dispositivo). */
data class HistoryEntry(
    val type: String,
    val query: String,
    val timestamp: Long,
)

/**
 * Preferencias locales de SSS. Todo se guarda en el dispositivo; nada se envía fuera.
 */
class SssPreferences(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var capsulePosition: CapsulePosition
        get() {
            val name = prefs.getString(KEY_POSITION, null) ?: return CapsulePosition.RIGHT
            return runCatching { CapsulePosition.valueOf(name) }.getOrDefault(CapsulePosition.RIGHT)
        }
        set(value) = prefs.edit().putString(KEY_POSITION, value.name).apply()

    var holdTimeMs: Int
        get() = prefs.getInt(KEY_HOLD_TIME, DEFAULT_HOLD_TIME_MS)
        set(value) = prefs.edit()
            .putInt(KEY_HOLD_TIME, value.coerceIn(MIN_HOLD_TIME_MS, MAX_HOLD_TIME_MS))
            .apply()

    var searchProvider: SearchProvider
        get() = SearchProvider.fromName(prefs.getString(KEY_PROVIDER, null))
        set(value) = prefs.edit().putString(KEY_PROVIDER, value.name).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    // ------------------------------------------------------------- historial

    fun addHistory(type: String, query: String) {
        val clean = query.replace('\n', ' ').replace(HISTORY_SEP, " ").trim()
        if (clean.isEmpty()) return
        val list = historyEntries().toMutableList()
        list.removeAll { it.type == type && it.query.equals(clean, ignoreCase = true) }
        list.add(0, HistoryEntry(type, clean, System.currentTimeMillis()))
        while (list.size > MAX_HISTORY) list.removeAt(list.size - 1)
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put("${entry.type}$HISTORY_SEP${entry.query}$HISTORY_SEP${entry.timestamp}")
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun historyEntries(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val parts = arr.getString(i).split(HISTORY_SEP)
                    if (parts.size >= 3) {
                        add(
                            HistoryEntry(
                                type = parts[0],
                                query = parts.drop(1).dropLast(1).joinToString(HISTORY_SEP),
                                timestamp = parts.last().toLongOrNull() ?: 0L,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    companion object {
        private const val PREFS_NAME = "sss_prefs"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_POSITION = "capsule_position"
        private const val KEY_HOLD_TIME = "hold_time_ms"
        private const val KEY_PROVIDER = "search_provider"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_HISTORY = "search_history"
        private const val HISTORY_SEP = "\u001F"
        private const val MAX_HISTORY = 30

        const val DEFAULT_HOLD_TIME_MS = 600
        const val MIN_HOLD_TIME_MS = 300
        const val MAX_HOLD_TIME_MS = 2000
    }
}
