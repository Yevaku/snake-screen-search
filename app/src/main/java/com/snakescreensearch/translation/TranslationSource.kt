package com.snakescreensearch.translation

import com.snakescreensearch.i18n.LANGUAGE_CATALOG
import java.util.Locale

/** Idioma original elegido por el usuario para traducir (o detección automática). */
data class TranslationSource(val code: String?, val label: String) {
    companion object {
        val AUTO = TranslationSource(null, "Auto")
        val SPANISH = TranslationSource("es", "Español")
        val ENGLISH = TranslationSource("en", "Inglés")

        val entries: List<TranslationSource> = buildList {
            add(AUTO)
            LANGUAGE_CATALOG.forEach { item ->
                val pretty = item.label.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
                add(TranslationSource(item.code, pretty))
            }
        }.distinctBy { it.code }

        fun fromName(name: String?): TranslationSource {
            if (name.isNullOrBlank()) return AUTO
            return when (name.uppercase(Locale.ROOT)) {
                "AUTO" -> AUTO
                "SPANISH" -> SPANISH
                "ENGLISH" -> ENGLISH
                else -> entries.firstOrNull { it.code.equals(name, ignoreCase = true) } ?: AUTO
            }
        }

        fun byCode(code: String?): TranslationSource? =
            if (code == null) AUTO else entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}
