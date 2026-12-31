package com.snakescreensearch.search

import android.net.Uri

/** Proveedores de búsqueda de texto soportados (sin perfilado, sin telemetría). */
enum class SearchProvider(val label: String, val badge: String) {
    DUCKDUCKGO("DuckDuckGo", "D"),
    WIKIPEDIA("Wikipedia", "W");

    fun next(): SearchProvider = entries[(ordinal + 1) % entries.size]

    fun textSearchUrl(query: String): String {
        val q = Uri.encode(query.trim())
        return when (this) {
            DUCKDUCKGO -> "https://duckduckgo.com/?q=$q"
            WIKIPEDIA -> "https://es.wikipedia.org/w/index.php?search=$q"
        }
    }

    companion object {
        fun fromName(name: String?): SearchProvider =
            runCatching { valueOf(name ?: "") }.getOrDefault(DUCKDUCKGO)
    }
}

/** Proveedores de búsqueda de imágenes (resultados en la cápsula y navegador, sin SDK propietario). */
enum class ImageProvider(val label: String, val badge: String) {
    DUCKDUCKGO("DuckDuckGo", "D"),
    YANDEX("Yandex", "Y"),
    BING("Bing", "B");

    fun next(): ImageProvider = entries[(ordinal + 1) % entries.size]

    fun imageSearchUrl(query: String): String {
        val q = Uri.encode(query.trim())
        return when (this) {
            DUCKDUCKGO -> "https://duckduckgo.com/?q=$q&iax=images&ia=images"
            YANDEX -> "https://yandex.com/images/search?text=$q"
            BING -> "https://www.bing.com/images/search?q=$q"
        }
    }

    companion object {
        fun fromName(name: String?): ImageProvider =
            runCatching { valueOf(name ?: "") }.getOrDefault(DUCKDUCKGO)
    }
}
