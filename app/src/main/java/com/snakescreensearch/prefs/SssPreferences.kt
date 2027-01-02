package com.snakescreensearch.prefs

import android.content.Context
import android.graphics.Bitmap
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationSource
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/** Entrada del historial local de búsquedas (nunca sale del dispositivo). */
data class HistoryEntry(
    val type: String,
    val query: String,
    val timestamp: Long,
    /** Nombre de archivo dentro de filesDir/history para búsquedas por imagen. */
    val imageFile: String? = null,
)

/**
 * Preferencias locales de SSS. Todo se guarda en el dispositivo; nada se envía fuera.
 */
class SssPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var autostart: Boolean
        get() = prefs.getBoolean(KEY_AUTOSTART, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTOSTART, value).apply()

    var lastVersionCode: Int
        get() = prefs.getInt(KEY_LAST_VERSION_CODE, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_VERSION_CODE, value).apply()

    var accessibilityWasEnabled: Boolean
        get() = prefs.getBoolean(KEY_ACCESSIBILITY_WAS_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ACCESSIBILITY_WAS_ENABLED, value).apply()

    var accessibilityNoticeDismissedVersion: Int
        get() = prefs.getInt(KEY_ACCESSIBILITY_NOTICE_DISMISSED_VERSION, -1)
        set(value) = prefs.edit().putInt(KEY_ACCESSIBILITY_NOTICE_DISMISSED_VERSION, value).apply()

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
        get() {
            migrateProviderDefaults()
            return ImageProvider.fromName(prefs.getString(KEY_IMAGE_PROVIDER, null))
        }
        set(value) = prefs.edit().putString(KEY_IMAGE_PROVIDER, value.name).apply()

    private fun migrateProviderDefaults() {
        if (prefs.getInt(KEY_PROVIDER_SCHEMA, 0) >= 1) return
        val oldImage = prefs.getString(KEY_IMAGE_PROVIDER, null)
        val text = SearchProvider.fromName(prefs.getString(KEY_PROVIDER, null))
        val migrated = ImageProvider.matching(text)
            ?: ImageProvider.fromName(oldImage)
        prefs.edit()
            .putString(KEY_IMAGE_PROVIDER, migrated.name)
            .putInt(KEY_PROVIDER_SCHEMA, 1)
            .apply()
    }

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

    /** Guarda una copia pequeña del recorte buscado para mostrarla en el historial local. */
    fun saveHistoryImage(bitmap: Bitmap): String? {
        return runCatching {
            val dir = historyDir()
            val maxSide = 720
            val maxDim = maxOf(bitmap.width, bitmap.height)
            val scaled = if (maxDim > maxSide) {
                val ratio = maxSide.toFloat() / maxDim
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val bytes = ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                out.toByteArray()
            }
            if (scaled !== bitmap) scaled.recycle()
            if (bytes.isEmpty()) return@runCatching null
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }
                .take(24)
            val name = "history_$hash.jpg"
            val file = File(dir, name)
            file.outputStream().use { it.write(bytes) }
            name
        }.getOrNull()
    }

    fun historyImageFile(name: String?): File? {
        if (name.isNullOrBlank()) return null
        return File(historyDir(), File(name).name)
    }

    fun addHistory(type: String, query: String, imageFile: String? = null) {
        val clean = query.replace('\n', ' ').replace(HISTORY_SEP, " ").trim()
        if (clean.isEmpty()) return
        val list = historyEntries().toMutableList()
        if (imageFile == null) {
            list.removeAll {
                it.type == type && it.query.equals(clean, ignoreCase = true) && it.imageFile == null
            }
        } else {
            list.removeAll { it.imageFile == imageFile }
        }
        list.add(0, HistoryEntry(type, clean, System.currentTimeMillis(), imageFile))
        while (list.size > MAX_HISTORY) list.removeAt(list.size - 1)
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("type", entry.type)
                    put("query", entry.query)
                    put("timestamp", entry.timestamp)
                    if (!entry.imageFile.isNullOrBlank()) put("image", entry.imageFile)
                },
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
        cleanupHistoryFiles(list)
    }

    fun historyEntries(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    when (item) {
                        is JSONObject -> {
                            val type = item.optString("type").trim()
                            val query = item.optString("query").trim()
                            if (type.isNotEmpty() || query.isNotEmpty()) {
                                add(
                                    HistoryEntry(
                                        type = type,
                                        query = query,
                                        timestamp = item.optLong("timestamp", 0L),
                                        imageFile = item.optString("image").takeIf { it.isNotBlank() },
                                    ),
                                )
                            }
                        }
                        is String -> {
                            if (item.trimStart().startsWith("{")) {
                                val obj = runCatching { JSONObject(item) }.getOrNull() ?: continue
                                val type = obj.optString("type").trim()
                                val query = obj.optString("query").trim()
                                if (type.isNotEmpty() || query.isNotEmpty()) {
                                    add(
                                        HistoryEntry(
                                            type = type,
                                            query = query,
                                            timestamp = obj.optLong("timestamp", 0L),
                                            imageFile = obj.optString("image").takeIf { it.isNotBlank() },
                                        ),
                                    )
                                }
                            } else {
                                val parts = item.split(HISTORY_SEP)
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
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
        runCatching {
            historyDir().listFiles()?.forEach { it.delete() }
        }
    }

    private fun historyDir(): File = File(appContext.filesDir, "history").apply { mkdirs() }

    private fun cleanupHistoryFiles(entries: List<HistoryEntry>) {
        runCatching {
            val referenced = entries.mapNotNull { it.imageFile }.toSet()
            File(appContext.filesDir, "history").listFiles()?.forEach { file ->
                if (file.name !in referenced) file.delete()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "sss_prefs"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_AUTOSTART = "autostart"
        private const val KEY_LAST_VERSION_CODE = "last_version_code"
        private const val KEY_ACCESSIBILITY_WAS_ENABLED = "accessibility_was_enabled"
        private const val KEY_ACCESSIBILITY_NOTICE_DISMISSED_VERSION = "accessibility_notice_dismissed_version"
        private const val KEY_FLOATING_VISIBLE = "floating_capsule_visible"
        private const val KEY_POSITION = "capsule_position"
        private const val KEY_HOLD_TIME = "hold_time_ms"
        private const val KEY_PROVIDER = "search_provider"
        private const val KEY_IMAGE_PROVIDER = "image_provider"
        private const val KEY_PROVIDER_SCHEMA = "provider_schema"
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
