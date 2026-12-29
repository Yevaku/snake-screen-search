package com.snakescreensearch.overlay

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.snakescreensearch.accessibility.ScreenNode
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Palabra seleccionada por el usuario al tocar un texto de la captura. */
data class TextSelection(
    val nodeIndex: Int,
    val wordStart: Int,
    val wordEnd: Int,
    val word: String,
    /** Rectángulo ajustado a la palabra (no al bloque completo), en px de pantalla. */
    val rect: Rect,
)

/** Sustitución de un bloque de texto original por su traducción, en el mismo sitio. */
data class TranslationPatch(
    val rect: Rect,
    val text: String,
    val background: Int,
    val foreground: Int,
)

/**
 * Estado del modo captura (snapshot): la imagen congelada de la pantalla y los nodos
 * de texto detectados EN EL MOMENTO de activar SSS.
 *
 * - No hay resaltado automático: la selección solo existe tras tocar una palabra.
 * - La selección es de palabra (como en un navegador), no un arrastre de rectángulo.
 * - La traducción se aplica como parches que reemplazan el texto en su posición.
 */
class SnapshotState {

    var active by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var nodes by mutableStateOf<List<ScreenNode>>(emptyList())

    var selection by mutableStateOf<TextSelection?>(null)
    val selectedText: String get() = selection?.word.orEmpty()

    var patches by mutableStateOf<List<TranslationPatch>>(emptyList())

    fun prepare(nodes: List<ScreenNode>) {
        active = true
        bitmap = null
        this.nodes = nodes
        clearSelection()
        patches = emptyList()
    }

    /**
     * Selecciona la palabra del nodo de texto que está bajo (x, y).
     * Devuelve true si se seleccionó algo; false si el toque no cayó sobre texto.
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
        val text = node.text
        if (text.isEmpty()) return false

        val spans = WORD_REGEX.findAll(text).toList()
        if (spans.isEmpty()) return false

        val b = node.bounds
        if (b.width() <= 0) return false
        val fraction = ((x - b.left) / b.width()).coerceIn(0f, 0.9999f)
        val charIndex = (fraction * text.length).toInt()

        val span = spans.firstOrNull { charIndex in it.range } ?: spans.minByOrNull { r ->
            min(abs(charIndex - r.range.first), abs(charIndex - r.range.last))
        } ?: return false

        val left = b.left + (b.width() * span.range.first / text.length.toFloat()).toInt()
        val right = b.left + (b.width() * (span.range.last + 1) / text.length.toFloat()).toInt()

        // Estima la línea real dentro del bloque (los TextView/WebView pueden agrupar
        // varias líneas en un mismo nodo). Así el resaltado queda ajustado a la palabra.
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val n = text.length.coerceAtLeast(1)
        val fontEst = sqrt(w * h / (0.66f * n)).coerceAtLeast(8f)
        val lineHeight = 1.25f * fontEst
        val lines = (h / lineHeight).roundToInt().coerceIn(1, 60)
        val lineIdx = ((charIndex.toFloat() / n) * lines).toInt().coerceIn(0, lines - 1)
        val lineTop = b.top + (h * lineIdx / lines).toInt()
        val lineBottom = if (lines == 1) {
            b.bottom
        } else {
            b.top + (h * (lineIdx + 1) / lines).toInt()
        }

        val wordRect = Rect(
            left,
            lineTop,
            maxOf(right, left + 2),
            maxOf(lineBottom, lineTop + 2),
        )
        selection = TextSelection(
            nodeIndex = target.index,
            wordStart = span.range.first,
            wordEnd = span.range.last + 1,
            word = span.value,
            rect = wordRect,
        )
        return true
    }

    fun clearSelection() {
        selection = null
    }

    /** Reemplaza en pantalla la palabra seleccionada por su traducción. */
    fun translateSelection(translate: (String) -> String) {
        val sel = selection ?: return
        val translated = translate(sel.word).trim()
        if (translated.isBlank() || translated.equals(sel.word, ignoreCase = true)) return
        addPatch(sel.rect, translated)
    }

    /** Traduce todos los textos legibles de la captura y los sustituye en su sitio. */
    fun translateAll(translate: (String) -> String) {
        // Primero los bloques grandes; si un nodo pequeño ya está cubierto por el
        // texto de un bloque mayor, se omite para no pintar parches superpuestos.
        val ordered = nodes.sortedByDescending {
            it.bounds.width().toLong() * it.bounds.height().toLong()
        }
        val kept = mutableListOf<ScreenNode>()
        for (node in ordered) {
            val covered = kept.any { big ->
                contains(big.bounds, node.bounds) &&
                    big.text.contains(node.text, ignoreCase = true)
            }
            if (!covered) kept += node
        }
        kept.forEach { node ->
            val translated = translate(node.text).trim()
            if (translated.isNotBlank() && !translated.equals(node.text, ignoreCase = true)) {
                addPatch(node.bounds, translated)
            }
        }
    }

    private fun contains(outer: Rect, inner: Rect): Boolean =
        inner.left >= outer.left && inner.top >= outer.top &&
            inner.right <= outer.right && inner.bottom <= outer.bottom

    private fun addPatch(rect: Rect, text: String) {
        if (rect.width() <= 0 || rect.height() <= 0) return
        val (bg, fg) = colorsFor(rect)
        val patch = TranslationPatch(rect, text, bg, fg)
        patches = patches.filterNot { it.rect == rect } + patch
    }

    /** Toma el color de fondo real de la captura para que el reemplazo no se note. */
    private fun colorsFor(rect: Rect): Pair<Int, Int> {
        val bmp = bitmap
        if (bmp == null) return 0xFF1B1B1F.toInt() to 0xFFFFFFFF.toInt()
        val l = rect.left.coerceIn(0, bmp.width - 1)
        val t = rect.top.coerceIn(0, bmp.height - 1)
        val r = rect.right.coerceIn(l + 1, bmp.width)
        val b = rect.bottom.coerceIn(t + 1, bmp.height)

        // Toma el color dominante (cuantizado) para ignorar el texto y quedarnos
        // con el fondo real de la zona.
        val buckets = HashMap<Int, LongArray>()
        for (fy in 0 until 7) {
            for (fx in 0 until 7) {
                val px = (l + (r - l) * (fx * 2 + 1) / 14).coerceIn(0, bmp.width - 1)
                val py = (t + (b - t) * (fy * 2 + 1) / 14).coerceIn(0, bmp.height - 1)
                val c = bmp.getPixel(px, py)
                val rr = (c shr 16) and 0xFF
                val gg = (c shr 8) and 0xFF
                val bb = c and 0xFF
                val key = ((rr shr 4) shl 8) or ((gg shr 4) shl 4) or (bb shr 4)
                val acc = buckets.getOrPut(key) { LongArray(4) }
                acc[0] += rr
                acc[1] += gg
                acc[2] += bb
                acc[3]++
            }
        }
        val dominant = buckets.values.maxByOrNull { it[3] } ?: longArrayOf(31, 31, 31, 1)
        val rr = (dominant[0] / dominant[3]).toInt()
        val gg = (dominant[1] / dominant[3]).toInt()
        val bb = (dominant[2] / dominant[3]).toInt()
        val bg = (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
        val luminance = 0.299 * rr + 0.587 * gg + 0.114 * bb
        val fg = if (luminance > 140) 0xFF101010.toInt() else 0xFFF5F5F5.toInt()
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
        active = false
        bitmap = null
        nodes = emptyList()
        clearSelection()
        patches = emptyList()
    }

    private companion object {
        val WORD_REGEX = Regex("\\S+")
    }
}
