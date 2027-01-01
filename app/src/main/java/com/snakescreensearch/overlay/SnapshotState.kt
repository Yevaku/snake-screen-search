package com.snakescreensearch.overlay

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
    /** Altura de la barra de estado excluida de la captura; las coordenadas siguen siendo de pantalla. */
    var topInset by mutableIntStateOf(0)
    var nodes by mutableStateOf<List<ScreenNode>>(emptyList())
    private var orderedCache: List<ScreenNode> = emptyList()

    var selection by mutableStateOf<TextSelection?>(null)
    var imageSelection by mutableStateOf<ImageSelection?>(null)

    /** Trazo que se está dibujando actualmente (para la estela visual). */
    val lasso = mutableStateListOf<Offset>()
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

    fun prepare(nodes: List<ScreenNode>, topInset: Int = 0) {
        recycleBitmap()
        generation++
        active = true
        this.topInset = topInset
        bitmap = null
        this.nodes = nodes
        rebuildOrdered()
        nodesVersion += 1
        clearAllSelections()
        lasso.clear()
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
        lasso.clear()
        lasso.add(point)
        selection = null
        imageSelection = null
        rangeStart = -1
        rangeEnd = -1
    }

    fun addLassoPoint(point: Offset) {
        if (!lassoActive) return
        val last = lasso.lastOrNull()
        if (last == null || (last - point).getDistance() > 2f) {
            lasso.add(point)
        }
    }

    /**
     * Al soltar el dedo:
     *  - si el trazo forma un círculo/forma cerrada (aunque no sea perfecto) SIEMPRE
     *    se crea un recuadro de imagen redimensionable, independientemente del texto;
     *  - si es una línea abierta, se seleccionan las palabras que quedan justo debajo
     *    o tocadas por el trazo.
     */
    fun finishLasso(closeThresholdPx: Float = 90f) {
        val points = lasso.toList()
        lassoActive = false
        lasso.clear()
        if (points.size < 3) return

        val minX = points.minOf { it.x }.toInt()
        val minY = points.minOf { it.y }.toInt()
        val maxX = points.maxOf { it.x }.toInt()
        val maxY = points.maxOf { it.y }.toInt()
        val rawRect = Rect(minX, minY, maxX, maxY)
        val bmp = bitmap
        val contentTop = topInset
        val contentRight = bmp?.width ?: rawRect.right
        val contentBottom = contentTop + (bmp?.height ?: rawRect.height())
        val rect = Rect(rawRect)
        if (!rect.intersect(0, contentTop, contentRight, contentBottom)) return

        val w = rawRect.width().toFloat()
        val h = rawRect.height().toFloat()
        val diag = hypot(w, h)
        val startEnd = (points.first() - points.last()).getDistance()
        val area = abs(polygonArea(points))
        val closed = startEnd <= max(closeThresholdPx, diag * 0.30f) &&
            area >= max(200f, w * h * 0.10f) &&
            max(w, h) >= 24f

        if (closed) {
            clearSelection()
            imageSelection = ImageSelection(rect = Rect(rect), ocrText = ocrTextIn(rect))
            return
        }

        val toleranceBase = 16f
        val selected = orderedCache.withIndex().filter { (_, node) ->
            val b = node.bounds
            b.width() > 0 && b.height() > 0 && strokeTouchesRect(points, b, toleranceBase)
        }
        clearAllSelections()
        if (selected.isNotEmpty()) {
            rangeStart = selected.minOf { it.index }
            rangeEnd = selected.maxOf { it.index }
            selection = TextSelection(
                rects = selected.map { Rect(it.value.bounds) },
                words = selected.map { it.value.text },
            )
        }
    }

    private fun polygonArea(points: List<Offset>): Float {
        var sum = 0f
        var j = points.size - 1
        for (i in points.indices) {
            sum += (points[j].x * points[i].y - points[i].x * points[j].y)
            j = i
        }
        return sum / 2f
    }

    /** True si algún segmento del trazo toca el rectángulo de la palabra (con margen). */
    private fun strokeTouchesRect(points: List<Offset>, rect: Rect, tolerance: Float): Boolean {
        val pad = max(tolerance, rect.height() * 0.18f)
        val l = rect.left - pad
        val t = rect.top - pad
        val r = rect.right + pad
        val b = rect.bottom + pad
        if (points.size == 1) {
            val p = points[0]
            return p.x in l..r && p.y in t..b
        }
        for (i in 0 until points.size - 1) {
            val p1 = points[i]
            val p2 = points[i + 1]
            if (p1.x in l..r && p1.y in t..b) return true
            if (p2.x in l..r && p2.y in t..b) return true
            if (segmentIntersectsRect(p1.x, p1.y, p2.x, p2.y, l, t, r, b)) return true
        }
        return false
    }

    private fun segmentIntersectsRect(
        x1: Float, y1: Float, x2: Float, y2: Float,
        left: Float, top: Float, right: Float, bottom: Float,
    ): Boolean {
        // Liang-Barsky
        var t0 = 0f
        var t1 = 1f
        val dx = x2 - x1
        val dy = y2 - y1
        val p = floatArrayOf(-dx, dx, -dy, dy)
        val q = floatArrayOf(x1 - left, right - x1, y1 - top, bottom - y1)
        for (i in 0..3) {
            if (p[i] == 0f) {
                if (q[i] < 0f) return false
            } else {
                val r = q[i] / p[i]
                if (p[i] < 0f) {
                    if (r > t1) return false
                    if (r > t0) t0 = r
                } else {
                    if (r < t0) return false
                    if (r < t1) t1 = r
                }
            }
        }
        return t0 <= t1
    }

    /** Crea directamente un recuadro de imagen (p. ej. al redimensionar). */
    fun updateImageRect(newRect: Rect) {
        val bmp = bitmap
        val r = Rect(newRect)
        if (bmp != null) {
            val top = topInset
            val bottom = topInset + bmp.height
            r.left = r.left.coerceIn(0, bmp.width - 1)
            r.top = r.top.coerceIn(top, bottom - 1)
            r.right = r.right.coerceIn(r.left + 14, bmp.width)
            r.bottom = r.bottom.coerceIn(r.top + 14, bottom)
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
        val py = y.roundToInt().coerceIn(topInset, topInset + bmp.height)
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
        val bottom = topInset + bmp.height
        if (!safe.intersect(0, topInset, bmp.width, bottom)) return null
        if (safe.width() < 1 || safe.height() < 1) return null
        return runCatching {
            Bitmap.createBitmap(bmp, safe.left, safe.top - topInset, safe.width(), safe.height())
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

    /** Aplica las traducciones ya calculadas como parches in situ (un solo cambio de estado). */
    fun applyTranslations(units: List<Pair<Rect, String>>) {
        if (units.isEmpty()) return
        val result = patches.toMutableList()
        units.forEach { (rect, translated) ->
            val clean = translated.trim()
            if (clean.isBlank()) return@forEach
            val patch = createPatch(rect, clean) ?: return@forEach
            result.removeAll { old -> patchesOverlap(old.rect, patch.rect) }
            result.add(patch)
        }
        patches = result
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
        val orderedLines = lines.sortedBy { line -> line.minOf { it.rect.top } }
        for (line in orderedLines) {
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
        // Une líneas consecutivas del mismo párrafo/bloque para traducir frases completas.
        val merged = ArrayList<Pair<Rect, String>>()
        for ((rect, text) in out) {
            val last = merged.lastOrNull()
            if (last != null) {
                val lr = last.first
                val prevText = last.second
                val h = max(lr.height(), rect.height()).coerceAtLeast(1).toFloat()
                val gap = (rect.top - lr.bottom).toFloat()
                val sameLeft = abs(rect.left - lr.left) <= h * 1.6f
                val heightSimilar = rect.height() >= lr.height() * 0.55f &&
                    rect.height() <= lr.height() * 1.75f
                if (gap in (-h * 0.25f)..(h * 1.35f) && sameLeft && heightSimilar &&
                    prevText.length + text.length < 320
                ) {
                    val nr = Rect(lr)
                    nr.union(rect)
                    merged[merged.size - 1] = nr to (prevText + " " + text)
                    continue
                }
            }
            merged.add(rect to text)
        }
        return merged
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

    private fun createPatch(rect: Rect, text: String): TranslationPatch? {
        if (rect.width() <= 0 || rect.height() <= 0) return null
        val bmp = bitmap
        val target = Rect(rect)
        if (bmp != null) {
            target.inset(-2, -2)
            val top = topInset
            val bottom = topInset + bmp.height
            target.left = target.left.coerceIn(0, bmp.width - 1)
            target.top = target.top.coerceIn(top, bottom - 1)
            target.right = target.right.coerceIn(target.left + 1, bmp.width)
            target.bottom = target.bottom.coerceIn(target.top + 1, bottom)
        }
        val (bg, fg) = colorsFor(target, rect)
        return TranslationPatch(target, text, bg, fg)
    }

    private fun patchesOverlap(old: Rect, new: Rect): Boolean {
        val inter = Rect(old)
        if (!inter.intersect(new)) return false
        val oldArea = old.width().toLong() * old.height()
        val newArea = new.width().toLong() * new.height()
        val interArea = inter.width().toLong() * inter.height()
        return interArea * 2 >= minOf(oldArea, newArea)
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
            val contentTop = topInset
            val contentBottom = topInset + bmp.height
            val l = rect.left.coerceIn(0, bmp.width - 1)
            val t = rect.top.coerceIn(contentTop, contentBottom - 1)
            val r = rect.right.coerceIn(l + 1, bmp.width)
            val b = rect.bottom.coerceIn(t + 1, contentBottom)
            fun add(px: Int, py: Int) {
                val c = bmp.getPixel(
                    px.coerceIn(0, bmp.width - 1),
                    (py - topInset).coerceIn(0, bmp.height - 1),
                )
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

    private fun recycleBitmap() {
        bitmap?.let { bmp ->
            if (!bmp.isRecycled) runCatching { bmp.recycle() }
        }
        bitmap = null
    }

    fun reset() {
        recycleBitmap()
        generation++
        active = false
        topInset = 0
        nodes = emptyList()
        orderedCache = emptyList()
        clearAllSelections()
        lasso.clear()
        lassoActive = false
        ocrRunning = false
        patches = emptyList()
        translationActive = false
    }
}
