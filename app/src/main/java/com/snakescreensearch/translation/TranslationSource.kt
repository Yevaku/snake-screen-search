package com.snakescreensearch.translation

/** Idioma original elegido por el usuario para traducir (o detección automática). */
enum class TranslationSource(val label: String, val code: String?) {
    AUTO("Auto", null),
    SPANISH("Español", "es"),
    ENGLISH("Inglés", "en");

    companion object {
        fun fromName(name: String?): TranslationSource =
            runCatching { valueOf(name ?: "") }.getOrDefault(AUTO)
    }
}
