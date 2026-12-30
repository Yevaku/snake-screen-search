package com.snakescreensearch.translation

/** Idioma al que se traduce en pantalla. */
enum class TranslationTarget(val label: String) {
    AUTO("Automático"),
    SPANISH("Español"),
    ENGLISH("Inglés");

    companion object {
        fun fromName(name: String?, fallback: TranslationTarget): TranslationTarget =
            runCatching { valueOf(name ?: "") }.getOrDefault(fallback)

        /** La interfaz de SSS está en español: por defecto se traduce a español. */
        fun defaultTarget(): TranslationTarget = SPANISH
    }
}
