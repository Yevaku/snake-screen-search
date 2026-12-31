package com.snakescreensearch.overlay

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.snakescreensearch.accessibility.ScreenNode
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationTarget
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Palabras seleccionadas por el usuario (toque en una palabra o lazo alrededor de texto). */
data class TextSelection(
    /** Rectángulos ajustados a cada palabra seleccionada, en px de pantalla. */
    val rects: List<Rect>,
    /** Texto de cada palabra, en el mismo orden que [rects]. */
    val words: List<String>,
) {
    val text: String
        get() = words.joinToString(" ")

    val bounds: Rect
        get() {
            val r = Rect()
            rects.forEach { r.union(it) }
            return r
        }
}

/** Región dibujada a mano (lazo) para búsqueda de imágenes. */
data class ImageSelection(
    val rect: Rect,
    val path: List<Offset>,
    val ocrText: String,
)

/** Sustitución de un bloque de texto original por su traducción, en el mismo sitio. */
data class TranslationPatch(
    val rect: Rect,
    val text: String,
    val background: Int,
    val foreground: Int,
)

/**
 * Estado del modo captura (snapshot): la imagen congelada de la pantalla y las palabras
 * detectadas por OCR en el MOMENTO de activar SSS.
 *
 * - No hay resaltado automático: la selección solo existe tras tocar una palabra o
 *   dibujar un lazo.
 * - La selección de texto es por palabra/línea (estilo navegador).
 * - El lazo sobre una zona sin texto selecciona una imagen para buscarla/compartirla.
 * - La traducción se aplica como parches que reemplazan el texto en su posición.
 */
class SnapshotState {

    var active by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var nodes by mutableStateOf<List<ScreenNode>>(emptyList())

    var selection by mutableStateOf<TextSelection?>(null)
    var imageSelection by mutableStateOf<ImageSelection?>(null)

    /** Trazo que se está dibujando actualmente (para la estela visual). */
    var lasso by mutableStateOf<List<Offset>>(emptyList())
    var lassoActive by mutableStateOf(false)

    /** True mientras el OCR local está procesando la captura. */
    var ocrRunning by mutableStateOf(false)

    var patches by mutableStateOf<List<TranslationPatch>>(emptyList())

    /** Proveedor de búsqueda de texto activo durante esta captura. */
    var provider by mutableStateOf(SearchProvider.DUCKDUCKGO)

    /** Proveedor de búsqueda de imágenes activo durante esta captura. */
    var imageProvider by mutableStateOf(ImageProvider.DUCKDUCKGO)

    /** Idioma OCR activo (se puede cambiar desde la cápsula; se aplica a la próxima captura). */
    var ocrLanguage by mutableStateOf(OcrLanguage.SPANISH_ENGLISH)

    /** Idioma destino de la traducción en pantalla. */
    var translationTarget by mutableStateOf(TranslationTarget.SPANISH)

    private var generation = 0

    fun prepare(nodes: List<ScreenNode>) {
        generation++
        active = true
        bitmap = null
        this.nodes = nodes
        clearSelection()
        imageSelection = null
        lasso = emptyList()
        lassoActive = false
        patches = emptyList()
        ocrRunning = false
    }

    /** Marca el inicio de un trabajo de OCR y devuelve el token de esta sesión. */
    fun beginOcr(): Int {
        ocrRunning = true
        return generation
    }

    fun finishOcr(token: Int, ocrWords: List<ScreenNode>) {
        if (!active || token != generation) return
        if (ocrWords.isNotEmpty()) nodes = ocrWords
        ocrRunning = false
    }

    fun failOcr(token: Int) {
        if (active && token == generation) ocrRunning = false
    }

    // ------------------------------------------------------------- selección

    /**
     * Selecciona la palabra bajo (x, y). Devuelve true si se seleccionó algo.
     */
    fun selectAt(x: Float, y: Float, slopPx: Float): Boolean {
        val containing = nodes.withIndex()
            .filter { it.value.bounds.contains(x.toInt(), y.toInt()) }
            .minByOrNull { it.value.bounds.width().toLong() * it.value.bounds.height().toLong() }

        val target = containing ?: run {
            val slop2 = slopPx * slopPx
            nodes.withIndex()
                .map { it to distanceSq(it.value.bounds, x, y) }
                .filter { it.second <= slop2 }
                .minByOrNull { it.second }
                ?.first
        } ?: return false

        val node = target.value
        selection = TextSelection(listOf(Rect(node.bounds)), listOf(node.text))
        imageSelection = null
        return true
    }

    fun clearSelection() {
        selection = null
    }

    fun clearImageSelection() {
        imageSelection = null
    }

    fun clearAllSelections() {
        selection = null
        imageSelection = null
    }

    // ------------------------------------------------------------------ lazo

    fun beginLasso(point: Offset) {
        lassoActive = true
        lasso = listOf(point)
        selection = null
        imageSelection = null
    }

    fun addLassoPoint(point: Offset) {
        if (!lassoActive) return
        val last = lasso.lastOrNull()
        if (last == null || (last - point).getDistance() > 2f) {
            lasso = lasso + point
        }
    }

    /**
     * Al soltar el dedo: si el lazo encierra texto se seleccionan esas palabras;
     * si no, se crea una selección de imagen (recorte) para buscar/compartir.
     */
    fun finishLasso() {
        val points = lasso
        lassoActive = false
        lasso = emptyList()
        if (points.size < 3) return

        val minX = points.minOf { it.x }.toInt()
        val minY = points.minOf { it.y }.toInt()
        val maxX = points.maxOf { it.x }.toInt()
        val maxY = points.maxOf { it.y }.toInt()
        val rect = Rect(minX, minY, maxX, maxY)
        val bmp = bitmap
        if (bmp != null) {
            if (!rect.intersect(0, 0, bmp.width, bmp.height)) return
        }
        if (rect.width() < 8 || rect.height() < 8) return

        val enclosed = nodes.filter { node ->
            val b = node.bounds
            b.width() > 0 && b.height() > 0 &&
                pointInPolygon((b.left + b.right) / 2f, (b.top + b.bottom) / 2f, points)
        }
        if (enclosed.isNotEmpty()) {
            selection = TextSelection(
                rects = enclosed.map { Rect(it.bounds) },
                words = enclosed.map { it.text },
            )
            imageSelection = null
        } else {
            val ocrText = nodes
                .filter { Rect.intersects(it.bounds, rect) }
                .joinToString(" ") { it.text }
                .trim()
            selection = null
            imageSelection = ImageSelection(rect = rect, path = points, ocrText = ocrText)
        }
    }

    /** Recorta el bitmap original según la selección de imagen actual. */
    fun cropImageSelection(): Bitmap? {
        val sel = imageSelection ?: return null
        val bmp = bitmap ?: return null
        val safe = Rect(sel.rect)
        if (!safe.intersect(0, 0, bmp.width, bmp.height)) return null
        if (safe.width() < 1 || safe.height() < 1) return null
        return runCatching {
            Bitmap.createBitmap(bmp, safe.left, safe.top, safe.width(), safe.height())
        }.getOrNull()
    }

    private fun pointInPolygon(x: Float, y: Float, poly: List<Offset>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val pi = poly[i]
            val pj = poly[j]
            if (((pi.y > y) != (pj.y > y)) &&
                (x < (pj.x - pi.x) * (y - pi.y) / (pj.y - pi.y) + pi.x)
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    // ------------------------------------------------------------ traducción

    /** Reemplaza en pantalla el texto seleccionado por su traducción. */
    fun translateSelection(translate: (String) -> String) {
        val sel = selection ?: return
        if (sel.rects.size == 1) {
            val translated = translate(sel.text).trim()
            if (translated.isBlank() || translated.equals(sel.text, ignoreCase = true)) return
            addPatch(sel.rects[0], translated)
            return
        }
        // Varias palabras (selección por lazo): se agrupan por línea y se traduce
        // cada frase completa, sustituyéndola en el rectángulo de esa línea.
        groupSelectedIntoLines(sel).forEach { (rect, text) ->
            val translated = translate(text).trim()
            if (translated.isNotBlank() && !translated.equals(text, ignoreCase = true)) {
                addPatch(rect, translated)
            }
        }
    }

    private fun groupSelectedIntoLines(sel: TextSelection): List<Pair<Rect, String>> {
        val items = sel.rects.zip(sel.words)
            .sortedWith(compareBy({ it.first.top }, { it.first.left }))
        val lines = mutableListOf<MutableList<Pair<Rect, String>>>()
        for (item in items) {
            val b = item.first
            val line = lines.lastOrNull()
            val last = line?.lastOrNull()?.first
            if (line != null && last != null &&
                abs(((last.top + last.bottom) / 2f) - ((b.top + b.bottom) / 2f)) <
                maxOf(last.height(), b.height()).coerceAtLeast(1) * 0.7f
            ) {
                line.add(item)
            } else {
                lines.add(mutableListOf(item))
            }
        }
        return lines.map { line ->
            val ordered = line.sortedBy { it.first.left }
            val r = Rect()
            ordered.forEach { r.union(it.first) }
            r to ordered.joinToString(" ") { it.second }
        }
    }

    /** Traduce todos los textos legibles de la captura y los sustituye en su sitio. */
    fun translateAll(translate: (String) -> String) {
        // Agrupa palabras de OCR en líneas para traducir frases coherentes.
        val blocks = groupIntoBlocks()
        blocks.forEach { (rect, text) ->
            val translated = translate(text).trim()
            if (translated.isNotBlank() && !translated.equals(text, ignoreCase = true)) {
                addPatch(rect, translated)
            }
        }
    }

    /**
     * Agrupa las palabras del OCR en bloques por línea (misma altura y cercanía)
     * para que la traducción conserve las frases completas.
     */
    private fun groupIntoBlocks(): List<Pair<Rect, String>> {
        if (nodes.isEmpty()) return emptyList()
        val sorted = nodes.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        val lines = mutableListOf<MutableList<ScreenNode>>()
        for (word in sorted) {
            val b = word.bounds
            val line = lines.lastOrNull()
            val last = line?.lastOrNull()
            val sameLine = last != null &&
                abs(((last.bounds.top + last.bounds.bottom) / 2f) - ((b.top + b.bottom) / 2f)) <
                maxOf(last.bounds.height(), b.height()) * 0.6f
            if (sameLine) line.add(word) else lines.add(mutableListOf(word))
        }
        return lines.map { line ->
            val ordered = line.sortedBy { it.bounds.left }
            val r = Rect()
            ordered.forEach { r.union(it.bounds) }
            r to ordered.joinToString(" ") { it.text }
        }
    }

    private fun addPatch(rect: Rect, text: String) {
        if (rect.width() <= 0 || rect.height() <= 0) return
        val bmp = bitmap
        val target = Rect(rect)
        if (bmp != null) {
            // Un pequeño margen cubre los bordes suavizados del texto original.
            target.inset(-2, -1)
            target.left = target.left.coerceIn(0, bmp.width - 1)
            target.top = target.top.coerceIn(0, bmp.height - 1)
            target.right = target.right.coerceIn(target.left + 1, bmp.width)
            target.bottom = target.bottom.coerceIn(target.top + 1, bmp.height)
        }
        val (bg, fg) = colorsFor(target, rect)
        val patch = TranslationPatch(target, text, bg, fg)
        // Si una zona ya estaba cubierta en su mayor parte por otro parche, se sustituye.
        patches = patches.filterNot { old ->
            val inter = Rect(old.rect)
            if (!inter.intersect(target)) return@filterNot false
            val oldArea = old.rect.width().toLong() * old.rect.height()
            val newArea = target.width().toLong() * target.height()
            val interArea = inter.width().toLong() * inter.height()
            interArea * 2 >= minOf(oldArea, newArea)
        } + patch
    }

    /**
     * Toma el color de fondo real de la captura (muestreando el marco alrededor
     * del texto) y el color del texto original (el más contrastado del interior),
     * para que el reemplazo no se note.
     */
    private fun colorsFor(sampleRect: Rect, textRect: Rect): Pair<Int, Int> {
        val bmp = bitmap
        if (bmp == null) return 0xFF1B1B1F.toInt() to 0xFFFFFFFF.toInt()

        fun bucketKey(r: Int, g: Int, b: Int): Int =
            ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)

        fun sampleRectBuckets(rect: Rect, steps: Int, border: Boolean): Map<Int, LongArray> {
            val buckets = HashMap<Int, LongArray>()
            val l = rect.left.coerceIn(0, bmp.width - 1)
            val t = rect.top.coerceIn(0, bmp.height - 1)
            val r = rect.right.coerceIn(l + 1, bmp.width)
            val b = rect.bottom.coerceIn(t + 1, bmp.height)
            fun add(px: Int, py: Int) {
                val c = bmp.getPixel(px.coerceIn(0, bmp.width - 1), py.coerceIn(0, bmp.height - 1))
                val rr = (c shr 16) and 0xFF
                val gg = (c shr 8) and 0xFF
                val bb = c and 0xFF
                val acc = buckets.getOrPut(bucketKey(rr, gg, bb)) { LongArray(4) }
                acc[0] += rr
                acc[1] += gg
                acc[2] += bb
                acc[3]++
            }
            if (border) {
                for (i in 0..steps) {
                    val x = l + (r - l) * i / steps
                    val y = t + (b - t) * i / steps
                    add(if (i == 0 || i == steps) x else x, t)
                    add(x, b - 1)
                    add(l, y)
                    add(r - 1, y)
                }
            } else {
                for (fy in 0 until steps) {
                    for (fx in 0 until steps) {
                        val px = l + (r - l) * (fx * 2 + 1) / (steps * 2)
                        val py = t + (b - t) * (fy * 2 + 1) / (steps * 2)
                        add(px, py)
                    }
                }
            }
            return buckets
        }

        fun avg(bucket: LongArray): Triple<Int, Int, Int> = Triple(
            (bucket[0] / bucket[3]).toInt(),
            (bucket[1] / bucket[3]).toInt(),
            (bucket[2] / bucket[3]).toInt(),
        )

        val bgBuckets = sampleRectBuckets(sampleRect, 5, border = true)
        val dominantBg = bgBuckets.values.maxByOrNull { it[3] } ?: longArrayOf(27, 27, 27, 1)
        val (br, bgG, bb) = avg(dominantBg)
        val bg = (0xFF shl 24) or (br shl 16) or (bgG shl 8) or bb

        // Color del texto original: el grupo interior más alejado del fondo.
        val fgBuckets = sampleRectBuckets(textRect, 5, border = false)
        var bestFg: Triple<Int, Int, Int>? = null
        var bestDist = 0.0
        for (bucket in fgBuckets.values) {
            val (r, g, b) = avg(bucket)
            val dr = r - br
            val dg = g - bgG
            val db = b - bb
            val dist = sqrt((dr * dr + dg * dg + db * db).toDouble())
            if (dist > bestDist) {
                bestDist = dist
                bestFg = Triple(r, g, b)
            }
        }
        val fg = if (bestFg != null && bestDist >= 60.0) {
            val (r, g, b) = bestFg
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else {
            val luminance = 0.299 * br + 0.587 * bgG + 0.114 * bb
            if (luminance > 140) 0xFF101010.toInt() else 0xFFF5F5F5.toInt()
        }
        return bg to fg
    }

    private fun distanceSq(rect: Rect, x: Float, y: Float): Float {
        val dx = when {
            x < rect.left -> rect.left - x
            x > rect.right -> x - rect.right
            else -> 0f
        }
        val dy = when {
            y < rect.top -> rect.top - y
            y > rect.bottom -> y - rect.bottom
            else -> 0f
        }
        return dx * dx + dy * dy
    }

    fun reset() {
        generation++
        active = false
        bitmap = null
        nodes = emptyList()
        clearSelection()
        imageSelection = null
        lasso = emptyList()
        lassoActive = false
        ocrRunning = false
        patches = emptyList()
    }
}
