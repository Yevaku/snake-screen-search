package com.snakescreensearch.ocr

import java.util.Locale

/** Idiomas de OCR empaquetados en assets/tessdata (Tesseract fast). */
enum class OcrLanguage(val label: String, val tessLanguages: String, val shortLabel: String) {
    SPANISH_ENGLISH("Español + Inglés", "spa+eng", "ES+EN"),
    SPANISH("Español", "spa", "ES"),
    ENGLISH("Inglés", "eng", "EN"),
    FRENCH("Francés", "fra", "FR"),
    GERMAN("Alemán", "deu", "DE"),
    PORTUGUESE("Portugués", "por", "PT"),
    ITALIAN("Italiano", "ita", "IT"),
    RUSSIAN("Ruso", "rus", "RU");

    companion object {
        fun fromName(name: String?, fallback: OcrLanguage = defaultForLocale()): OcrLanguage =
            runCatching { valueOf(name ?: "") }.getOrDefault(fallback)

        /** Idioma OCR por defecto según el idioma del sistema. */
        fun defaultForLocale(locale: Locale = Locale.getDefault()): OcrLanguage =
            when (locale.language) {
                "es" -> SPANISH
                "en" -> ENGLISH
                "fr" -> FRENCH
                "de" -> GERMAN
                "pt" -> PORTUGUESE
                "it" -> ITALIAN
                "ru" -> RUSSIAN
                else -> SPANISH_ENGLISH
            }

        /** Nombre en español del idioma del sistema, para mostrarlo en Ajustes. */
        fun systemLanguageLabel(locale: Locale = Locale.getDefault()): String =
            when (locale.language) {
                "es" -> "Español"
                "en" -> "Inglés"
                "fr" -> "Francés"
                "de" -> "Alemán"
                "pt" -> "Portugués"
                "it" -> "Italiano"
                "ru" -> "Ruso"
                else -> locale.displayLanguage.takeIf { it.isNotBlank() } ?: "Español + Inglés"
            }
    }
}
