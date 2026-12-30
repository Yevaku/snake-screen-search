package com.snakescreensearch.ocr

/** Idiomas de OCR empaquetados en assets/tessdata (Tesseract fast). */
enum class OcrLanguage(val label: String, val tessLanguages: String) {
    SPANISH_ENGLISH("Español + Inglés", "spa+eng"),
    SPANISH("Español", "spa"),
    ENGLISH("Inglés", "eng"),
    FRENCH("Francés", "fra"),
    GERMAN("Alemán", "deu"),
    PORTUGUESE("Portugués", "por"),
    ITALIAN("Italiano", "ita"),
    RUSSIAN("Ruso", "rus");

    companion object {
        fun fromName(name: String?): OcrLanguage =
            runCatching { valueOf(name ?: "") }.getOrDefault(SPANISH_ENGLISH)
    }
}
