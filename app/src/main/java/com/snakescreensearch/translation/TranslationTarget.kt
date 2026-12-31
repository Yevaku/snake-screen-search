package com.snakescreensearch.translation

import java.util.Locale

/** Idioma al que se traduce en pantalla. */
enum class TranslationTarget(val label: String) {
    AUTO("Automático"),
    SPANISH("Español"),
    ENGLISH("Inglés");

    companion object {
        fun fromName(name: String?, fallback: TranslationTarget): TranslationTarget =
            runCatching { valueOf(name ?: "") }.getOrDefault(fallback)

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
