package com.snakescreensearch.overlay

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.snakescreensearch.accessibility.ScreenNode
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationSource
import com.snakescreensearch.translation.TranslationTarget
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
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

/** Región rectangular (redimensionable) para buscar imagen, copiar texto o compartir. */
data class ImageSelection(
    val rect: Rect,
    val ocrText: String,
)

/** Sustitución de un bloque de texto original por su traducción, en el mismo sitio. */
data class TranslationPatch(
    val rect: Rect,
    val text: String,
    val background: Int,
    val foreground: Int,
)

/** Asa de redimensionado de la selección de imagen. */
enum class ResizeHandle {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

/**
 * Estado del modo captura (snapshot): la imagen congelada de la pantalla y las palabras
 * detectadas por OCR en el momento de activar SSS.
 */
class SnapshotState {

    var active by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var nodes by mutableStateOf<List<ScreenNode>>(emptyList())
    private var orderedCache: List<ScreenNode> = emptyList()

    var selection by mutableStateOf<TextSelection?>(null)
    var imageSelection by mutableStateOf<ImageSelection?>(null)

    /** Trazo que se está dibujando actualmente (para la estela visual). */
    var lasso by mutableStateOf<List<Offset>>(emptyList())
    var lassoActive by mutableStateOf(false)

    /** True mientras el OCR local está procesando la captura. */
    var ocrRunning by mutableStateOf(false)

    /** Incrementa cada vez que cambian los nodos de texto (OCR listo). */
    var nodesVersion by mutableIntStateOf(0)

    var patches by mutableStateOf<List<TranslationPatch>>(emptyList())
    var translationActive by mutableStateOf(false)

    /** Proveedor de búsqueda de texto activo durante esta captura. */
    var provider by mutableStateOf(SearchProvider.DUCKDUCKGO)

    /** Proveedor de búsqueda de imágenes activo durante esta captura. */
    var imageProvider by mutableStateOf(ImageProvider.DUCKDUCKGO)

    /** Idioma OCR activo (se puede cambiar desde Ajustes; se aplica a la próxima captura). */
    var ocrLanguage by mutableStateOf(OcrLanguage.SPANISH_ENGLISH)

    /** Idioma original de la traducción en pantalla. */
    var translationSource by mutableStateOf(TranslationSource.AUTO)

    /** Idioma destino de la traducción en pantalla. */
    var translationTarget by mutableStateOf(TranslationTarget.SPANISH)

    private var generation = 0
    private var rangeStart = -1
    private var rangeEnd = -1

    fun prepare(nodes: List<ScreenNode>) {
        generation++
        active = true
        bitmap = null
        this.nodes = nodes
        rebuildOrdered()
        nodesVersion += 1
        clearAllSelections()
        lasso = emptyList()
        lassoActive = false
        patches = emptyList()
        translationActive = false
        ocrRunning = false
    }

    /** Marca el inicio de un trabajo de OCR y devuelve el token de esta sesión. */
    fun beginOcr(): Int {
        ocrRunning = true
        return generation
    }

    fun finishOcr(token: Int, ocrWords: List<ScreenNode>) {
        if (!active || token != generation) return
        if (ocrWords.isNotEmpty()) {
            nodes = ocrWords
            rebuildOrdered()
            clearAllSelections()
            patches = emptyList()
            nodesVersion += 1
        }
        ocrRunning = false
    }

    fun failOcr(token: Int) {
        if (active && token == generation) ocrRunning = false
    }

    // ------------------------------------------------------------- selección

    /** Palabras en orden de lectura (líneas de arriba a abajo, izquierda a derecha). */
    fun orderedNodes(): List<ScreenNode> = orderedCache

    private fun rebuildOrdered() {
        orderedCache = orderWords(nodes)
    }

    /**
     * Selecciona la palabra bajo (x, y). Devuelve true si se seleccionó algo.
     */
    fun selectAt(x: Float, y: Float, slopPx: Float): Boolean {
        val list = orderedCache
        if (list.isEmpty()) return false
        val containing = list.withIndex()
            .filter { it.value.bounds.contains(x.toInt(), y.toInt()) }
            .minByOrNull { it.value.bounds.width().toLong() * it.value.bounds.height().toLong() }
        val target = containing ?: run {
            val slop2 = slopPx * slopPx
            list.withIndex()
                .map { it to distanceSq(it.value.bounds, x, y) }
                .filter { it.second <= slop2 }
                .minByOrNull { it.second }
                ?.first
        } ?: return false
        rangeStart = target.index
        rangeEnd = target.index
        applyRangeSelection()
        return true
    }

    /** Extiende la selección arrastrando el asa inicial o final, como en Android. */
    fun dragSelectionHandle(startHandle: Boolean, x: Float, y: Float) {
        val list = orderedCache
        if (list.isEmpty() || rangeStart !in list.indices || rangeEnd !in list.indices) return
        val nearest = list.indices.minByOrNull { idx ->
            distanceSq(list[idx].bounds, x, y)
        } ?: return
        if (startHandle) {
            rangeStart = nearest.coerceAtMost(rangeEnd)
        } else {
            rangeEnd = nearest.coerceAtLeast(rangeStart)
        }
        applyRangeSelection()
    }

    private fun applyRangeSelection() {
        val list = orderedCache
        if (list.isEmpty() || rangeStart !in list.indices || rangeEnd !in list.indices) {
            selection = null
            return
        }
        if (rangeStart > rangeEnd) {
            val t = rangeStart; rangeStart = rangeEnd; rangeEnd = t
        }
        val slice = list.subList(rangeStart, rangeEnd + 1)
        selection = TextSelection(
            rects = slice.map { Rect(it.bounds) },
            words = slice.map { it.text },
        )
        imageSelection = null
    }

    fun clearSelection() {
        selection = null
        rangeStart = -1
        rangeEnd = -1
    }

    fun clearImageSelection() {
        imageSelection = null
    }

    fun clearAllSelections() {
        selection = null
        imageSelection = null
        rangeStart = -1
        rangeEnd = -1
    }

    // ------------------------------------------------------------------ lazo

    fun beginLasso(point: Offset) {
        lassoActive = true
        lasso = listOf(point)
        selection = null
        imageSelection = null
        rangeStart = -1
        rangeEnd = -1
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
     * si no, se crea un recuadro redimensionable para buscar imagen/compartir.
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
        if (rect.width() < 14 || rect.height() < 14) return

        val enclosed = orderedCache.withIndex().filter { (_, node) ->
            val b = node.bounds
            b.width() > 0 && b.height() > 0 &&
                pointInPolygon((b.left + b.right) / 2f, (b.top + b.bottom) / 2f, points)
        }
        if (enclosed.isNotEmpty()) {
            rangeStart = enclosed.minOf { it.index }
            rangeEnd = enclosed.maxOf { it.index }
            applyRangeSelection()
        } else {
            clearSelection()
            imageSelection = ImageSelection(rect = Rect(rect), ocrText = ocrTextIn(rect))
        }
    }

    /** Crea directamente un recuadro de imagen (p. ej. al redimensionar). */
    fun updateImageRect(newRect: Rect) {
        val bmp = bitmap
        val r = Rect(newRect)
        if (bmp != null) {
            r.left = r.left.coerceIn(0, bmp.width - 1)
            r.top = r.top.coerceIn(0, bmp.height - 1)
            r.right = r.right.coerceIn(r.left + 14, bmp.width)
            r.bottom = r.bottom.coerceIn(r.top + 14, bmp.height)
        }
        if (r.width() < 14 || r.height() < 14) return
        imageSelection = ImageSelection(rect = r, ocrText = ocrTextIn(r))
    }

    /** Redimensiona el recuadro de imagen arrastrando una de sus cuatro esquinas. */
    fun resizeImageSelection(handle: ResizeHandle, x: Float, y: Float) {
        val current = imageSelection?.rect ?: return
        val bmp = bitmap ?: return
        val r = Rect(current)
        val px = x.roundToInt().coerceIn(0, bmp.width)
        val py = y.roundToInt().coerceIn(0, bmp.height)
        when (handle) {
            ResizeHandle.TOP_LEFT -> {
                r.left = px.coerceAtMost(r.right - 14)
                r.top = py.coerceAtMost(r.bottom - 14)
            }
            ResizeHandle.TOP_RIGHT -> {
                r.right = px.coerceAtLeast(r.left + 14)
                r.top = py.coerceAtMost(r.bottom - 14)
            }
            ResizeHandle.BOTTOM_LEFT -> {
                r.left = px.coerceAtMost(r.right - 14)
                r.bottom = py.coerceAtLeast(r.top + 14)
            }
            ResizeHandle.BOTTOM_RIGHT -> {
                r.right = px.coerceAtLeast(r.left + 14)
                r.bottom = py.coerceAtLeast(r.top + 14)
            }
        }
        updateImageRect(r)
    }

    private fun ocrTextIn(rect: Rect): String = orderedCache
        .filter { intersectsSignificantly(it.bounds, rect) }
        .joinToString(" ") { it.text }
        .trim()

    private fun intersectsSignificantly(node: Rect, area: Rect): Boolean {
        val copy = Rect(node)
        if (!copy.intersect(area)) return false
        val areaNode = node.width().coerceAtLeast(1) * node.height().coerceAtLeast(1)
        val inter = copy.width().coerceAtLeast(0) * copy.height().coerceAtLeast(0)
        return inter * 2 >= areaNode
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

    /** Bloques de la selección actual para traducir de forma asíncrona. */
    fun selectionTranslationUnits(): List<Pair<Rect, String>> {
        val sel = selection ?: return emptyList()
        return groupRectsIntoLines(sel.rects.zip(sel.words))
    }

    /** Bloques de todo el texto detectado para traducir de forma asíncrona. */
    fun allTranslationUnits(): List<Pair<Rect, String>> = translationSegments()

    /** Aplica las traducciones ya calculadas como parches in situ. */
    fun applyTranslations(units: List<Pair<Rect, String>>) {
        units.forEach { (rect, translated) ->
            val clean = translated.trim()
            if (clean.isNotBlank()) addPatch(rect, clean)
        }
    }

    /** Reemplaza en pantalla el texto seleccionado por su traducción (síncrono). */
    fun translateSelection(translate: (String) -> String) {
        val units = selectionTranslationUnits().map { (rect, text) ->
            rect to translate(text)
        }
        applyTranslations(units)
    }

    /** Traduce todos los textos detectados y los sustituye en su sitio (síncrono). */
    fun translateAll(translate: (String) -> String) {
        val units = allTranslationUnits().map { (rect, text) ->
            rect to translate(text)
        }
        applyTranslations(units)
    }

    fun clearPatches() {
        patches = emptyList()
    }

    private data class WordBox(val rect: Rect, val text: String)

    private fun orderWords(nodes: List<ScreenNode>): List<ScreenNode> {
        val sorted = nodes.sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        val lines = mutableListOf<MutableList<ScreenNode>>()
        for (node in sorted) {
            val b = node.bounds
            val cy = (b.top + b.bottom) / 2f
            val h = b.height().coerceAtLeast(1)
            var bestLine: MutableList<ScreenNode>? = null
            var bestDist = Float.MAX_VALUE
            for (line in lines) {
                val last = line.lastOrNull() ?: continue
                val lb = last.bounds
                val lcy = (lb.top + lb.bottom) / 2f
                val lh = lb.height().coerceAtLeast(1)
                val overlap = min(b.bottom, lb.bottom) - max(b.top, lb.top)
                val minH = min(h, lh).toFloat()
                if (overlap >= minH * 0.35f) {
                    val d = abs(cy - lcy) / max(h, lh).toFloat()
                    if (d < 0.65f && d < bestDist) {
                        bestDist = d
                        bestLine = line
                    }
                }
            }
            if (bestLine != null) bestLine.add(node) else lines.add(mutableListOf(node))
        }
        val ordered = ArrayList<ScreenNode>(nodes.size)
        lines.sortBy { line -> line.minOf { it.bounds.top } }
        for (line in lines) {
            val sortedLine = line.sortedBy { it.bounds.left }
            for (node in sortedLine) ordered.add(node)
        }
        return ordered
    }

    /** Agrupa palabras por línea y separa columnas/bloques por huecos horizontales grandes. */
    private fun translationSegments(): List<Pair<Rect, String>> {
        val boxes = orderedCache.map { WordBox(Rect(it.bounds), it.text) }
        if (boxes.isEmpty()) return emptyList()
        val lines = mutableListOf<MutableList<WordBox>>()
        for (box in boxes) {
            val b = box.rect
            val cy = (b.top + b.bottom) / 2f
            var target: MutableList<WordBox>? = null
            for (line in lines) {
                val last = line.lastOrNull() ?: continue
                val lb = last.rect
                val overlap = min(b.bottom, lb.bottom) - max(b.top, lb.top)
                if (overlap >= min(b.height(), lb.height()).coerceAtLeast(1) * 0.35f &&
                    abs(cy - (lb.top + lb.bottom) / 2f) < max(b.height(), lb.height()) * 0.65f
                ) {
                    target = line
                    break
                }
            }
            if (target != null) target.add(box) else lines.add(mutableListOf(box))
        }
        val out = ArrayList<Pair<Rect, String>>()
        for (line in lines) {
            val sorted = line.sortedBy { it.rect.left }
            if (sorted.isEmpty()) continue
            var segment = mutableListOf(sorted.first())
            var lastRight = sorted.first().rect.right
            var maxH = sorted.first().rect.height().coerceAtLeast(1)
            for (i in 1 until sorted.size) {
                val box = sorted[i]
                val gap = box.rect.left - lastRight
                val limit = max(maxH, box.rect.height()) * 1.45f
                if (gap > limit || gap < -maxH * 2f) {
                    addSegment(segment, out)
                    segment = mutableListOf(box)
                    lastRight = box.rect.right
                    maxH = box.rect.height().coerceAtLeast(1)
                } else {
                    segment.add(box)
                    lastRight = box.rect.right
                    maxH = max(maxH, box.rect.height())
                }
            }
            addSegment(segment, out)
        }
        return out
    }

    private fun groupRectsIntoLines(items: List<Pair<Rect, String>>): List<Pair<Rect, String>> {
        val boxes = items.map { WordBox(Rect(it.first), it.second) }
            .sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
        if (boxes.isEmpty()) return emptyList()
        val lines = mutableListOf<MutableList<WordBox>>()
        for (box in boxes) {
            val b = box.rect
            val cy = (b.top + b.bottom) / 2f
            var target: MutableList<WordBox>? = null
            for (line in lines) {
                val lb = line.last().rect
                val overlap = min(b.bottom, lb.bottom) - max(b.top, lb.top)
                if (overlap >= min(b.height(), lb.height()).coerceAtLeast(1) * 0.35f &&
                    abs(cy - (lb.top + lb.bottom) / 2f) < max(b.height(), lb.height()) * 0.65f
                ) {
                    target = line
                    break
                }
            }
            if (target != null) target.add(box) else lines.add(mutableListOf(box))
        }
        val out = ArrayList<Pair<Rect, String>>()
        for (line in lines) {
            line.sortBy { it.rect.left }
            var seg = mutableListOf(line.first())
            var lastRight = line.first().rect.right
            var maxH = line.first().rect.height().coerceAtLeast(1)
            for (i in 1 until line.size) {
                val box = line[i]
                val gap = box.rect.left - lastRight
                val limit = max(maxH, box.rect.height()) * 1.8f
                if (gap > limit) {
                    addSegment(seg, out)
                    seg = mutableListOf(box)
                    lastRight = box.rect.right
                    maxH = box.rect.height().coerceAtLeast(1)
                } else {
                    seg.add(box)
                    lastRight = box.rect.right
                    maxH = max(maxH, box.rect.height())
                }
            }
            addSegment(seg, out)
        }
        return out
    }

    private fun addSegment(segment: List<WordBox>, out: MutableList<Pair<Rect, String>>) {
        if (segment.isEmpty()) return
        val r = Rect()
        segment.forEach { r.union(it.rect) }
        val text = segment.joinToString(" ") { it.text }.trim()
        if (text.isNotEmpty()) out.add(r to text)
    }

    private fun addPatch(rect: Rect, text: String) {
        if (rect.width() <= 0 || rect.height() <= 0) return
        val bmp = bitmap
        val target = Rect(rect)
        if (bmp != null) {
            target.inset(-2, -2)
            target.left = target.left.coerceIn(0, bmp.width - 1)
            target.top = target.top.coerceIn(0, bmp.height - 1)
            target.right = target.right.coerceIn(target.left + 1, bmp.width)
            target.bottom = target.bottom.coerceIn(target.top + 1, bmp.height)
        }
        val (bg, fg) = colorsFor(target, rect)
        val patch = TranslationPatch(target, text, bg, fg)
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
                    add(x, t)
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

        val bgBuckets = sampleRectBuckets(sampleRect, 6, border = true)
        val dominantBg = bgBuckets.values.maxByOrNull { it[3] } ?: longArrayOf(27, 27, 27, 1)
        val (br, bgG, bb) = avg(dominantBg)
        val bg = (0xFF shl 24) or (br shl 16) or (bgG shl 8) or bb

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
        orderedCache = emptyList()
        clearAllSelections()
        lasso = emptyList()
        lassoActive = false
        ocrRunning = false
        patches = emptyList()
        translationActive = false
    }
}
