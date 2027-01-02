package com.snakescreensearch.search

import android.net.Uri

/** Proveedores de búsqueda de texto soportados (sin perfilado, sin telemetría). */
enum class SearchProvider(val label: String, val badge: String) {
    GOOGLE("Google", "G"),
    DUCKDUCKGO("DuckDuckGo", "D"),
    WIKIPEDIA("Wikipedia", "W"),
    BING("Bing", "B"),
    YANDEX("Yandex", "Y"),
    BRAVE("Brave", "Br"),
    MOJEEK("Mojeek", "M"),
    STARTPAGE("Startpage", "S");

    fun next(): SearchProvider = entries[(ordinal + 1) % entries.size]

    fun textSearchUrl(query: String): String {
        val q = Uri.encode(query.trim())
        return when (this) {
            GOOGLE -> "https://www.google.com/search?q=$q"
            DUCKDUCKGO -> "https://duckduckgo.com/?q=$q"
            WIKIPEDIA -> "https://es.wikipedia.org/w/index.php?search=$q"
            BING -> "https://www.bing.com/search?q=$q"
            YANDEX -> "https://yandex.com/search/?text=$q"
            BRAVE -> "https://search.brave.com/search?q=$q"
            MOJEEK -> "https://www.mojeek.com/search?q=$q"
            STARTPAGE -> "https://www.startpage.com/sp/search?query=$q"
        }
    }

    val supportsPagination: Boolean
        get() = this != YANDEX

    companion object {
        fun fromName(name: String?): SearchProvider =
            runCatching { valueOf(name ?: "") }.getOrDefault(DUCKDUCKGO)
    }
}

/** Proveedores de búsqueda de imágenes (resultados en la cápsula y navegador, sin SDK propietario). */
enum class ImageProvider(
    val label: String,
    val badge: String,
    val supportsImageUpload: Boolean = false,
) {
    GOOGLE("Google", "G", supportsImageUpload = true),
    DUCKDUCKGO("DuckDuckGo", "D"),
    BING("Bing", "B"),
    YANDEX("Yandex", "Y", supportsImageUpload = true),
    OPENVERSE("Openverse", "O"),
    WIKIMEDIA("Wikimedia", "W");

    fun next(): ImageProvider = entries[(ordinal + 1) % entries.size]

    fun imageSearchUrl(query: String): String {
        val q = Uri.encode(query.trim())
        return when (this) {
            GOOGLE -> "https://www.google.com/search?tbm=isch&q=$q"
            DUCKDUCKGO -> "https://duckduckgo.com/?q=$q&iax=images&ia=images"
            YANDEX -> "https://yandex.com/images/search?text=$q"
            BING -> "https://www.bing.com/images/search?q=$q"
            OPENVERSE -> "https://openverse.org/search/image?q=$q"
            WIKIMEDIA -> "https://commons.wikimedia.org/w/index.php?search=$q"
        }
    }

    val supportsPagination: Boolean
        get() = this != YANDEX

    fun toSearchProvider(): SearchProvider? = when (this) {
        GOOGLE -> SearchProvider.GOOGLE
        DUCKDUCKGO -> SearchProvider.DUCKDUCKGO
        BING -> SearchProvider.BING
        YANDEX -> SearchProvider.YANDEX
        OPENVERSE, WIKIMEDIA -> null
    }

    companion object {
        fun fromName(name: String?): ImageProvider =
            runCatching { valueOf(name ?: "") }.getOrDefault(DUCKDUCKGO)

        fun matching(provider: SearchProvider): ImageProvider? = when (provider) {
            SearchProvider.GOOGLE -> GOOGLE
            SearchProvider.DUCKDUCKGO -> DUCKDUCKGO
            SearchProvider.BING -> BING
            SearchProvider.YANDEX -> YANDEX
            else -> null
        }
    }
}
