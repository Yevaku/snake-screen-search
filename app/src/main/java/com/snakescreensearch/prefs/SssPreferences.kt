package com.snakescreensearch.prefs

import android.content.Context
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationSource
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.ThemeMode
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

    /** Muestra la burbuja flotante. Si es false, SSS solo se activa con Inicio/gestos/Assist. */
    var floatingCapsuleVisible: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_VISIBLE, true)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_VISIBLE, value).apply()

    var capsulePosition: CapsulePosition
        get() {
            val name = prefs.getString(KEY_POSITION, null) ?: return CapsulePosition.BOTTOM
            return runCatching { CapsulePosition.valueOf(name) }.getOrDefault(CapsulePosition.BOTTOM)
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

    var imageProvider: ImageProvider
        get() = ImageProvider.fromName(prefs.getString(KEY_IMAGE_PROVIDER, null))
        set(value) = prefs.edit().putString(KEY_IMAGE_PROVIDER, value.name).apply()

    var ocrLanguage: OcrLanguage
        get() = OcrLanguage.fromName(
            prefs.getString(KEY_OCR_LANGUAGE, null),
            OcrLanguage.defaultForLocale(),
        )
        set(value) = prefs.edit().putString(KEY_OCR_LANGUAGE, value.name).apply()

    var translationSource: TranslationSource
        get() = TranslationSource.fromName(prefs.getString(KEY_TRANSLATION_SOURCE, null))
        set(value) = prefs.edit().putString(KEY_TRANSLATION_SOURCE, value.code ?: "auto").apply()

    var translationTarget: TranslationTarget
        get() = TranslationTarget.fromName(
            prefs.getString(KEY_TRANSLATION_TARGET, null),
            TranslationTarget.defaultTarget(),
        )
        set(value) = prefs.edit().putString(KEY_TRANSLATION_TARGET, value.code ?: "auto").apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    /** Idioma de la interfaz: "system" o código de idioma (p. ej. "en", "es", "fr"). */
    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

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
        private const val KEY_FLOATING_VISIBLE = "floating_capsule_visible"
        private const val KEY_POSITION = "capsule_position"
        private const val KEY_HOLD_TIME = "hold_time_ms"
        private const val KEY_PROVIDER = "search_provider"
        private const val KEY_IMAGE_PROVIDER = "image_provider"
        private const val KEY_OCR_LANGUAGE = "ocr_language"
        private const val KEY_TRANSLATION_SOURCE = "translation_source"
        private const val KEY_TRANSLATION_TARGET = "translation_target"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_HISTORY = "search_history"
        private const val HISTORY_SEP = "\u001F"
        private const val MAX_HISTORY = 30

        const val DEFAULT_HOLD_TIME_MS = 600
        const val MIN_HOLD_TIME_MS = 300
        const val MAX_HOLD_TIME_MS = 2000
    }
}
