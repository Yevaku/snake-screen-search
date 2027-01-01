package com.snakescreensearch.translation

import com.snakescreensearch.i18n.LANGUAGE_CATALOG
import java.util.Locale

/**
 * Idioma destino de la traducción. Se listan todos los idiomas disponibles de la app;
 * el traductor local offline cubre español↔inglés con diccionario completo.
 */
data class TranslationTarget(val code: String?, val label: String) {
    companion object {
        val AUTO = TranslationTarget(null, "Sistema")
        val SPANISH = TranslationTarget("es", "Español")
        val ENGLISH = TranslationTarget("en", "Inglés")

        val entries: List<TranslationTarget> = buildList {
            add(AUTO)
            LANGUAGE_CATALOG.forEach { item ->
                val pretty = item.label.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
                add(TranslationTarget(item.code, pretty))
            }
        }.distinctBy { it.code }

        fun fromName(name: String?, fallback: TranslationTarget = AUTO): TranslationTarget {
            if (name.isNullOrBlank()) return fallback
            return when (name.uppercase(Locale.ROOT)) {
                "AUTO" -> AUTO
                "SPANISH" -> SPANISH
                "ENGLISH" -> ENGLISH
                else -> entries.firstOrNull { it.code.equals(name, ignoreCase = true) } ?: fallback
            }
        }

        fun byCode(code: String?): TranslationTarget? =
            if (code == null) AUTO else entries.firstOrNull { it.code.equals(code, ignoreCase = true) }

        /**
         * Idioma destino por defecto según el idioma del sistema: español o inglés si
         * coincide con los idiomas del traductor offline; para el resto, automático.
         */
        fun defaultTarget(locale: Locale = Locale.getDefault()): TranslationTarget =
            when (locale.language) {
                "es" -> SPANISH
                "en" -> ENGLISH
                else -> AUTO
            }
    }
}
