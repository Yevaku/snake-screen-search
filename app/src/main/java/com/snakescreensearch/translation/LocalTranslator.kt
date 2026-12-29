package com.snakescreensearch.translation

/**
 * Traductor 100% local y offline (sin red, sin servicios de Google).
 *
 * De momento usa un diccionario integrado ES<->EN como base funcional.
 * El punto de extensión para un modelo neuronal libre (p. ej. Marian/ONNX
 * empaquetado en assets) sería sustituir [translate] por la inferencia local.
 */
class LocalTranslator {

    fun translate(text: String): String {
        val input = text.trim()
        if (input.isEmpty()) return ""

        PHRASES[input.lowercase()]?.let { return it }

        val words = Regex("[\\p{L}]+").findAll(input).map { it.value }.toList()
        val esHits = words.count { it.lowercase() in ES_EN }
        val enHits = words.count { it.lowercase() in EN_ES }
        if (esHits == 0 && enHits == 0) return input

        val dict = if (esHits >= enHits) ES_EN else EN_ES
        return Regex("[\\p{L}]+|[^\\p{L}]+").findAll(input).joinToString("") { m ->
            val token = m.value
            val hit = dict[token.lowercase()]
            if (hit == null) token else matchCase(token, hit)
        }
    }

    private fun matchCase(original: String, hit: String): String = when {
        original.all { it.isUpperCase() } -> hit.uppercase()
        original.first().isUpperCase() -> hit.replaceFirstChar { it.uppercase() }
        else -> hit
    }

    private companion object {
        val PHRASES = mapOf(
            "hola" to "hello",
            "adiós" to "goodbye",
            "buenos días" to "good morning",
            "buenas noches" to "good night",
            "gracias" to "thank you",
            "por favor" to "please",
            "de nada" to "you're welcome",
            "hello" to "hola",
            "goodbye" to "adiós",
            "good morning" to "buenos días",
            "good night" to "buenas noches",
            "thank you" to "gracias",
            "please" to "por favor",
        )

        val ES_EN = mapOf(
            "el" to "the", "la" to "the", "los" to "the", "las" to "the",
            "un" to "a", "una" to "a", "y" to "and", "o" to "or", "de" to "of",
            "en" to "in", "a" to "to", "con" to "with", "por" to "for",
            "para" to "for", "es" to "is", "son" to "are", "está" to "is",
            "este" to "this", "esta" to "this", "que" to "that", "no" to "not",
            "sí" to "yes", "sistema" to "system", "operativo" to "operating",
            "móvil" to "mobile", "pantalla" to "screen", "texto" to "text",
            "buscar" to "search", "copiar" to "copy", "traducir" to "translate",
            "ajustes" to "settings", "idioma" to "language", "imagen" to "image",
            "agua" to "water", "casa" to "house", "perro" to "dog", "gato" to "cat",
            "libro" to "book", "tiempo" to "time", "día" to "day", "noche" to "night",
            "hoy" to "today", "mañana" to "tomorrow", "persona" to "person",
            "mundo" to "world", "vida" to "life", "amor" to "love", "amigo" to "friend",
            "trabajo" to "work", "ciudad" to "city", "país" to "country",
            "nuevo" to "new", "nueva" to "new", "bueno" to "good", "buena" to "good",
            "grande" to "big", "pequeño" to "small", "abierto" to "open",
            "cerrado" to "closed", "bien" to "well", "gracias" to "thanks",
            "por" to "by", "favor" to "favor", "hola" to "hi", "adiós" to "bye",
            "abrir" to "open", "cerrar" to "close", "salir" to "exit",
            "entrar" to "enter", "ver" to "see", "hacer" to "do", "tener" to "have",
            "poder" to "can", "querer" to "want", "saber" to "know", "decir" to "say",
            "ir" to "go", "venir" to "come", "dar" to "give", "poner" to "put",
            "antes" to "before", "después" to "after", "aquí" to "here", "allí" to "there",
            "todo" to "all", "nada" to "nothing", "más" to "more", "menos" to "less",
            "muy" to "very", "también" to "also", "pero" to "but", "porque" to "because",
        )

        val EN_ES = ES_EN.entries.associate { (es, en) -> en to es }
    }
}
