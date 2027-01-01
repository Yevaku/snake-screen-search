package com.snakescreensearch.translation

import android.content.Context
import java.util.Locale

/**
 * Traductor 100 % local y offline (sin red, sin servicios de Google).
 *
 * Usa un diccionario ES↔EN ampliado empaquetado en assets/dict (miles de palabras y
 * frases) combinado con el diccionario base. No realiza ninguna petición de red.
 */
class LocalTranslator(context: Context? = null) {

    private val appContext = context?.applicationContext

    private val extraEnEs: Map<String, String> by lazy { loadDictionary("dict/en_es.tsv") }
    private val extraEsEn: Map<String, String> by lazy { loadDictionary("dict/es_en.tsv") }
    private val enEs: Map<String, String> by lazy { extraEnEs + EN_ES }
    private val esEn: Map<String, String> by lazy { extraEsEn + ES_EN }
    private val enEsPhrases: List<Pair<String, String>> by lazy {
        phraseList(extraEnEs) + EN_ES_PHRASES.entries.sortedByDescending { it.key.length }
            .map { it.key to it.value }
    }
    private val esEnPhrases: List<Pair<String, String>> by lazy {
        phraseList(extraEsEn) + ES_EN_PHRASES.entries.sortedByDescending { it.key.length }
            .map { it.key to it.value }
    }

    private data class DictPack(
        val dict: Map<String, String>,
        val phrases: Map<String, String>,
        val regex: Regex,
    )

    private val enEsPack: DictPack by lazy { buildPack(enEs, enEsPhrases) }
    private val esEnPack: DictPack by lazy { buildPack(esEn, esEnPhrases) }

    private fun buildPack(
        dict: Map<String, String>,
        phrases: List<Pair<String, String>>,
    ): DictPack {
        val word = "[\\p{L}]+(?:['’][\\p{L}]+)?"
        val phraseAlt = if (phrases.isEmpty()) "" else phrases.joinToString("|") { (key, _) ->
            "(?<![\\p{L}])" + Regex.escape(key) + "(?![\\p{L}])"
        }
        val pattern = if (phraseAlt.isBlank()) word else "(?:$phraseAlt)|$word"
        return DictPack(dict, phrases.toMap(), Regex(pattern, RegexOption.IGNORE_CASE))
    }

    fun translate(text: String, target: TranslationTarget = TranslationTarget.AUTO): String =
        translate(text, source = null, target = target)

    fun translate(
        text: String,
        source: TranslationSource,
        target: TranslationTarget,
    ): String = translate(text, source.code, target)

    fun translate(text: String, source: String?, target: TranslationTarget): String {
        val input = text.trim()
        if (input.isEmpty()) return ""
        if (input.none { it.isLetter() }) return input

        val sourceCode = source ?: detectLanguage(input) ?: run {
            when (target.code) {
                "es" -> "en"
                "en" -> "es"
                else -> "en"
            }
        }
        val destCode = target.code ?: run {
            val system = TranslationTarget.defaultTarget().code
            system ?: if (sourceCode == "es") "en" else "es"
        }
        if (sourceCode == destCode) return input

        return when {
            sourceCode == "en" && destCode == "es" -> translateWith(input, enEsPack)
            sourceCode == "es" && destCode == "en" -> translateWith(input, esEnPack)
            else -> input
        }
    }

    private fun translateWith(input: String, pack: DictPack): String {
        val lowerInput = input.lowercase(Locale.ROOT)
        val exact = pack.dict[lowerInput] ?: pack.phrases[lowerInput]
        if (exact != null) return matchCase(input, exact)
        return pack.regex.replace(input) { m ->
            val token = m.value
            val key = token.lowercase(Locale.ROOT)
            val hit = pack.phrases[key] ?: pack.dict[key]
            if (hit == null) token else matchCase(token, hit)
        }
    }

    private fun loadDictionary(assetPath: String): Map<String, String> {
        val ctx = appContext ?: return emptyMap()
        return runCatching {
            val map = HashMap<String, String>(4096)
            ctx.assets.open(assetPath).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val key = line.substring(0, tab).trim().lowercase(Locale.ROOT)
                        val value = line.substring(tab + 1).trim()
                        if (key.isNotEmpty() && value.isNotEmpty()) map[key] = value
                    }
                }
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun phraseList(map: Map<String, String>): List<Pair<String, String>> =
        map.entries
            .filter { it.key.contains(' ') }
            .sortedByDescending { it.key.length }
            .map { it.key to it.value }

    /**
     * Detección aproximada del idioma: "es", "en" o null si no hay pistas.
     * Usa palabras funcionales, signos del español y vocabulario del diccionario.
     */
    fun detectLanguage(text: String): String? {
        val lower = text.lowercase(Locale.ROOT)
        val words = WORD_REGEX.findAll(lower).map { it.value }.toList()
        if (words.isEmpty()) return null

        var score = 0
        score += words.count { it in ES_STOPWORDS } * 2
        score -= words.count { it in EN_STOPWORDS } * 2
        score += lower.count { it in "ñáéíóúü¿¡" } * 3
        score += words.count { it in ES_EN && it !in AMBIGUOUS_ES_EN }
        score -= words.count { it in EN_ES && it !in AMBIGUOUS_ES_EN }

        return when {
            score > 0 -> "es"
            score < 0 -> "en"
            else -> null
        }
    }

    private fun matchCase(original: String, hit: String): String = when {
        original.all { !it.isLetter() || it.isUpperCase() } -> hit.uppercase(Locale.ROOT)
        original.first().isUpperCase() -> hit.replaceFirstChar { it.uppercase(Locale.ROOT) }
        else -> hit
    }

    private companion object {
        val WORD_REGEX = Regex("[\\p{L}]+")
        val AMBIGUOUS_ES_EN: Set<String> by lazy { ES_EN.keys.intersect(EN_ES.keys) }

        val ES_STOPWORDS = setOf(
            "el", "la", "los", "las", "un", "una", "unos", "unas", "de", "del", "al",
            "a", "en", "con", "por", "para", "que", "y", "o", "u", "es", "son",
            "está", "están", "era", "fue", "se", "su", "sus", "lo", "le", "les",
            "como", "más", "pero", "si", "no", "sí", "este", "esta", "estos",
            "estas", "ese", "esa", "hay", "muy", "también", "cuando", "donde",
            "porque", "todo", "todos", "toda", "todas", "entre", "sobre", "desde",
            "hasta", "sin", "ya", "puede", "pueden", "tiene", "tienen", "hacer",
            "hace", "ser", "estar", "nos", "me", "te", "mi", "tu", "hola",
            "gracias", "adiós", "buenos", "días", "buenas", "noches", "favor",
        )

        val EN_STOPWORDS = setOf(
            "the", "a", "an", "of", "to", "in", "on", "at", "for", "with", "from",
            "by", "and", "or", "but", "is", "are", "was", "were", "be", "been",
            "being", "have", "has", "had", "do", "does", "did", "will", "would",
            "can", "could", "should", "this", "that", "these", "those", "it", "its",
            "they", "their", "them", "we", "our", "you", "your", "he", "she", "his",
            "her", "i", "my", "me", "not", "yes", "all", "any", "some", "many",
            "more", "most", "other", "such", "only", "also", "very", "too", "just",
            "than", "then", "when", "where", "why", "how", "what", "which", "who",
            "there", "here", "search", "sign", "log", "download", "share", "contact",
            "privacy", "settings", "language", "image", "video", "news", "results",
            "open", "close", "copy", "translate", "about", "help", "home", "page",
            "today", "now", "less", "offers", "help", "plan", "protect", "future",
        )

        val ES_EN_PHRASES = mapOf(
            "hola" to "hello",
            "adiós" to "goodbye",
            "buenos días" to "good morning",
            "buenas noches" to "good night",
            "gracias" to "thank you",
            "por favor" to "please",
            "de nada" to "you're welcome",
            "buscar en internet" to "search the web",
            "traducir" to "translate",
        )

        val EN_ES_PHRASES = mapOf(
            "hello" to "hola",
            "goodbye" to "adiós",
            "good morning" to "buenos días",
            "good night" to "buenas noches",
            "thank you" to "gracias",
            "thanks" to "gracias",
            "please" to "por favor",
            "you're welcome" to "de nada",
            "search the web" to "buscar en internet",
            "translate" to "traducir",
        )

        val ES_EN = mapOf(
            // función y gramática
            "el" to "the", "la" to "the", "los" to "the", "las" to "the",
            "un" to "a", "una" to "a", "unos" to "some", "unas" to "some",
            "de" to "of", "del" to "of the", "al" to "to the", "a" to "to",
            "en" to "in", "con" to "with", "por" to "for", "para" to "to",
            "que" to "that", "y" to "and", "o" to "or", "u" to "or",
            "es" to "is", "son" to "are", "está" to "is", "están" to "are",
            "era" to "was", "fue" to "was", "ser" to "be", "estar" to "be",
            "se" to "itself", "su" to "its", "sus" to "its", "lo" to "it",
            "le" to "him", "les" to "them", "como" to "as", "más" to "more",
            "menos" to "less", "pero" to "but", "si" to "if", "no" to "not",
            "sí" to "yes", "este" to "this", "esta" to "this", "estos" to "these",
            "estas" to "these", "ese" to "that", "esa" to "that", "hay" to "there is",
            "muy" to "very", "también" to "also", "cuando" to "when",
            "donde" to "where", "porque" to "because", "todo" to "all",
            "todos" to "all", "toda" to "all", "todas" to "all", "entre" to "between",
            "sobre" to "on", "desde" to "from", "hasta" to "until", "sin" to "without",
            "ya" to "already", "aquí" to "here", "allí" to "there",
            "antes" to "before", "después" to "after", "ahora" to "now",
            "siempre" to "always", "nunca" to "never", "quizás" to "maybe",
            "puede" to "can", "pueden" to "can", "tiene" to "has", "tienen" to "have",
            "hacer" to "do", "hace" to "does", "tener" to "have", "poder" to "can",
            "querer" to "want", "saber" to "know", "decir" to "say", "ir" to "go",
            "venir" to "come", "dar" to "give", "poner" to "put", "ver" to "see",
            "ofrece" to "offers", "ofrecen" to "offer", "incluye" to "includes",
            "incluyen" to "include", "resume" to "summarizes", "mueve" to "moves",
            "desarrollar" to "develop", "contribuyan" to "contribute",
            "mejorar" to "improve", "creando" to "creating",
            // sustantivos frecuentes
            "sistema" to "system", "operativo" to "operating", "móvil" to "mobile",
            "pantalla" to "screen", "texto" to "text", "palabra" to "word",
            "buscar" to "search", "búsqueda" to "search", "copiar" to "copy",
            "traducir" to "translate", "traducción" to "translation", "idioma" to "language",
            "ajustes" to "settings", "configuración" to "settings",
            "imagen" to "image", "imágenes" to "images", "vídeo" to "video",
            "vídeos" to "videos", "noticias" to "news", "mapa" to "map",
            "agua" to "water", "casa" to "house", "perro" to "dog", "gato" to "cat",
            "libro" to "book", "tiempo" to "time", "día" to "day", "noche" to "night",
            "mañana" to "morning", "tarde" to "afternoon", "hoy" to "today",
            "persona" to "person", "personas" to "people", "mundo" to "world",
            "vida" to "life", "amor" to "love", "amigo" to "friend", "amiga" to "friend",
            "trabajo" to "work", "trabajar" to "work", "ciudad" to "city",
            "país" to "country", "lugar" to "place", "lugares" to "places",
            "cosa" to "thing", "cosas" to "things", "camino" to "way", "forma" to "way",
            "calidad" to "quality", "bienestar" to "wellbeing", "salud" to "health",
            "dinero" to "money", "precio" to "price", "producto" to "product",
            "productos" to "products", "servicio" to "service", "servicios" to "services",
            "empresa" to "company", "usuario" to "user", "usuarios" to "users",
            "cuenta" to "account", "contraseña" to "password", "correo" to "email",
            "teléfono" to "phone", "computadora" to "computer", "ordenador" to "computer",
            "página" to "page", "inicio" to "home", "resultado" to "result",
            "resultados" to "results", "pregunta" to "question", "respuesta" to "answer",
            "problema" to "problem", "solución" to "solution", "idea" to "idea",
            "historia" to "history", "favorito" to "favorite", "compartir" to "share",
            "descargar" to "download", "abrir" to "open", "cerrar" to "close",
            "guardar" to "save", "borrar" to "delete", "eliminar" to "delete",
            "cancelar" to "cancel", "aceptar" to "accept", "continuar" to "continue",
            "siguiente" to "next", "anterior" to "previous", "atrás" to "back",
            "ayuda" to "help", "acerca" to "about", "privacidad" to "privacy",
            "seguridad" to "security", "permiso" to "permission", "permisos" to "permissions",
            "activo" to "active", "concedido" to "granted", "notificación" to "notification",
            "notificaciones" to "notifications", "captura" to "screenshot",
            "selección" to "selection", "seleccionar" to "select",
            "traductor" to "translator", "proveedor" to "provider", "historial" to "history",
            "cámara" to "camera", "foto" to "photo", "fotos" to "photos",
            "música" to "music", "película" to "movie", "juego" to "game",
            "comida" to "food", "café" to "coffee", "coche" to "car", "casa" to "home",
            "familia" to "family", "niño" to "child", "hombre" to "man", "mujer" to "woman",
            "escuela" to "school", "universidad" to "university", "estudiante" to "student",
            // adjetivos y adverbios
            "nuevo" to "new", "nueva" to "new", "nuevos" to "new", "nuevas" to "new",
            "viejo" to "old", "vieja" to "old", "bueno" to "good", "buena" to "good",
            "malo" to "bad", "mala" to "bad", "mejor" to "better", "peor" to "worse",
            "grande" to "big", "gran" to "great", "pequeño" to "small",
            "pequeña" to "small", "alto" to "high", "bajo" to "low",
            "abierto" to "open", "cerrado" to "closed", "bien" to "well",
            "mal" to "badly", "fácil" to "easy", "difícil" to "hard",
            "importante" to "important", "posible" to "possible", "real" to "real",
            "verdadero" to "true", "falso" to "false", "correcto" to "right",
            "incorrecto" to "wrong", "mismo" to "same", "misma" to "same",
            "diferente" to "different", "diferentes" to "different",
            "primero" to "first", "último" to "last", "próximo" to "next",
            "solo" to "only", "sólo" to "only", "también" to "also", "tampoco" to "either",
            "mucho" to "much", "mucha" to "much", "muchos" to "many", "muchas" to "many",
            "poco" to "little", "poca" to "little", "pocos" to "few", "pocas" to "few",
            "feliz" to "happy", "contento" to "happy", "triste" to "sad",
            "libre" to "free", "gratis" to "free", "privado" to "private",
            "local" to "local", "rápido" to "fast", "lento" to "slow",
            "online" to "online", "offline" to "offline",
            // números y fechas básicas
            "uno" to "one", "dos" to "two", "tres" to "three", "cuatro" to "four",
            "cinco" to "five", "seis" to "six", "siete" to "seven", "ocho" to "eight",
            "nueve" to "nine", "diez" to "ten", "primera" to "first",
            "lunes" to "monday", "martes" to "tuesday", "miércoles" to "wednesday",
            "jueves" to "thursday", "viernes" to "friday", "sábado" to "saturday",
            "domingo" to "sunday", "enero" to "january", "febrero" to "february",
            "marzo" to "march", "abril" to "april", "mayo" to "may", "junio" to "june",
            "julio" to "july", "agosto" to "august", "septiembre" to "september",
            "octubre" to "october", "noviembre" to "november", "diciembre" to "december",
        )

        val EN_ES = mapOf(
            // function words and grammar
            "the" to "el", "a" to "un", "an" to "un", "of" to "de", "to" to "a",
            "in" to "en", "on" to "en", "at" to "en", "for" to "para",
            "with" to "con", "from" to "de", "by" to "por", "and" to "y",
            "or" to "o", "but" to "pero", "is" to "es", "are" to "son",
            "was" to "era", "were" to "eran", "be" to "ser", "been" to "sido",
            "being" to "siendo", "have" to "tener", "has" to "tiene",
            "had" to "tenía", "do" to "hacer", "does" to "hace", "did" to "hizo",
            "will" to "será", "would" to "sería", "can" to "puede",
            "could" to "podría", "should" to "debería", "this" to "este",
            "that" to "que", "these" to "estos", "those" to "esos",
            "it" to "ello", "its" to "su", "they" to "ellos", "their" to "su",
            "them" to "ellos", "we" to "nosotros", "our" to "nuestro",
            "you" to "tú", "your" to "tu", "he" to "él", "she" to "ella",
            "his" to "su", "her" to "su", "i" to "yo", "my" to "mi", "me" to "me",
            "not" to "no", "yes" to "sí", "all" to "todo", "any" to "cualquier",
            "some" to "algunos", "many" to "muchos", "more" to "más",
            "most" to "más", "less" to "menos", "other" to "otro",
            "such" to "tal", "only" to "solo", "also" to "también",
            "very" to "muy", "too" to "demasiado", "just" to "solo",
            "than" to "que", "then" to "entonces", "when" to "cuando",
            "where" to "donde", "why" to "por qué", "how" to "cómo",
            "what" to "qué", "which" to "cuál", "who" to "quién",
            "there" to "allí", "here" to "aquí", "always" to "siempre",
            "never" to "nunca", "maybe" to "quizás", "before" to "antes",
            "after" to "después", "now" to "ahora", "already" to "ya",
            "again" to "otra vez", "still" to "todavía", "without" to "sin",
            "between" to "entre", "until" to "hasta", "about" to "acerca de",
            "because" to "porque", "if" to "si", "so" to "así que",
            // common verbs
            "search" to "buscar", "find" to "encontrar", "copy" to "copiar",
            "translate" to "traducir", "open" to "abrir", "close" to "cerrar",
            "save" to "guardar", "delete" to "borrar", "cancel" to "cancelar",
            "accept" to "aceptar", "continue" to "continuar", "share" to "compartir",
            "download" to "descargar", "help" to "ayuda", "sign" to "iniciar",
            "log" to "iniciar", "offers" to "ofrece", "offer" to "ofrecer",
            "includes" to "incluye", "include" to "incluir", "summarizes" to "resume",
            "moves" to "mueve", "develop" to "desarrollar", "contribute" to "contribuir",
            "improve" to "mejorar", "creating" to "creando", "protect" to "proteger",
            "help" to "ayudar", "plan" to "planificar", "see" to "ver",
            "know" to "saber", "want" to "querer", "say" to "decir", "go" to "ir",
            "come" to "venir", "give" to "dar", "put" to "poner", "work" to "trabajar",
            "play" to "reproducir", "pause" to "pausar", "start" to "empezar",
            "stop" to "detener", "buy" to "comprar", "sell" to "vender",
            // common nouns
            "system" to "sistema", "operating" to "operativo", "mobile" to "móvil",
            "screen" to "pantalla", "text" to "texto", "word" to "palabra",
            "words" to "palabras", "language" to "idioma", "languages" to "idiomas",
            "settings" to "ajustes", "configuration" to "configuración",
            "image" to "imagen", "images" to "imágenes", "video" to "vídeo",
            "videos" to "vídeos", "news" to "noticias", "map" to "mapa",
            "water" to "agua", "house" to "casa", "home" to "inicio",
            "dog" to "perro", "cat" to "gato", "book" to "libro",
            "time" to "tiempo", "day" to "día", "night" to "noche",
            "morning" to "mañana", "afternoon" to "tarde", "today" to "hoy",
            "tomorrow" to "mañana", "person" to "persona", "people" to "personas",
            "world" to "mundo", "life" to "vida", "love" to "amor",
            "friend" to "amigo", "work" to "trabajo", "city" to "ciudad",
            "country" to "país", "place" to "lugar", "places" to "lugares",
            "thing" to "cosa", "things" to "cosas", "way" to "forma",
            "quality" to "calidad", "wellbeing" to "bienestar", "health" to "salud",
            "money" to "dinero", "price" to "precio", "product" to "producto",
            "products" to "productos", "service" to "servicio", "services" to "servicios",
            "company" to "empresa", "user" to "usuario", "users" to "usuarios",
            "account" to "cuenta", "password" to "contraseña", "email" to "correo",
            "phone" to "teléfono", "computer" to "computadora", "page" to "página",
            "result" to "resultado", "results" to "resultados",
            "question" to "pregunta", "answer" to "respuesta",
            "problem" to "problema", "solution" to "solución", "idea" to "idea",
            "history" to "historial", "favorite" to "favorito",
            "privacy" to "privacidad", "security" to "seguridad",
            "permission" to "permiso", "permissions" to "permisos",
            "notification" to "notificación", "notifications" to "notificaciones",
            "screenshot" to "captura", "selection" to "selección",
            "translator" to "traductor", "provider" to "proveedor",
            "camera" to "cámara", "photo" to "foto", "photos" to "fotos",
            "music" to "música", "movie" to "película", "game" to "juego",
            "food" to "comida", "coffee" to "café", "car" to "coche",
            "family" to "familia", "child" to "niño", "man" to "hombre",
            "woman" to "mujer", "school" to "escuela", "university" to "universidad",
            "student" to "estudiante", "future" to "futuro", "life" to "vida",
            "insurance" to "seguro", "annuities" to "anualidades",
            "collaboration" to "colaboración", "authenticity" to "autenticidad",
            "dynamics" to "dinámica", "empowerment" to "empoderamiento",
            "command" to "comando", "process" to "proceso", "unit" to "unidad",
            "mass" to "masa", "material" to "material", "fibers" to "fibras",
            "glass" to "vidrio", "finished" to "terminado",
            "contact" to "contacto", "portal" to "portal", "policyholder" to "asegurado",
            "aspirations" to "aspiraciones", "reality" to "realidad",
            // adjectives / adverbs
            "new" to "nuevo", "old" to "viejo", "good" to "bueno",
            "bad" to "malo", "better" to "mejor", "worse" to "peor",
            "big" to "grande", "great" to "gran", "small" to "pequeño",
            "high" to "alto", "low" to "bajo", "well" to "bien",
            "easy" to "fácil", "hard" to "difícil", "important" to "importante",
            "possible" to "posible", "real" to "real", "true" to "verdadero",
            "false" to "falso", "right" to "correcto", "wrong" to "incorrecto",
            "same" to "mismo", "different" to "diferente", "first" to "primero",
            "last" to "último", "next" to "siguiente", "previous" to "anterior",
            "only" to "solo", "many" to "muchos", "much" to "mucho",
            "little" to "poco", "few" to "pocos", "happy" to "feliz",
            "sad" to "triste", "free" to "gratis", "private" to "privado",
            "local" to "local", "fast" to "rápido", "slow" to "lento",
            "online" to "en línea", "offline" to "sin conexión",
            // numbers and dates
            "one" to "uno", "two" to "dos", "three" to "tres", "four" to "cuatro",
            "five" to "cinco", "six" to "seis", "seven" to "siete",
            "eight" to "ocho", "nine" to "nueve", "ten" to "diez",
            "monday" to "lunes", "tuesday" to "martes", "wednesday" to "miércoles",
            "thursday" to "jueves", "friday" to "viernes", "saturday" to "sábado",
            "sunday" to "domingo", "january" to "enero", "february" to "febrero",
            "march" to "marzo", "april" to "abril", "may" to "mayo",
            "june" to "junio", "july" to "julio", "august" to "agosto",
            "september" to "septiembre", "october" to "octubre",
            "november" to "noviembre", "december" to "diciembre",
        )
    }
}
