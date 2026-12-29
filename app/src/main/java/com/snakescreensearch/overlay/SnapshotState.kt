package com.snakescreensearch.overlay

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.snakescreensearch.accessibility.ScreenNode

/**
 * Estado del modo captura (snapshot): la imagen congelada de la pantalla y los nodos
 * de texto detectados EN EL MOMENTO de activar SSS.
 *
 * No hay resaltado automático: [selectedNodes] solo se llena cuando el usuario
 * arrastra para seleccionar.
 */
class SnapshotState {

    var active by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var nodes by mutableStateOf<List<ScreenNode>>(emptyList())

    /** Rectángulo de selección actual (arrastrando o ya soltado), en px de pantalla. */
    var selection by mutableStateOf<Rect?>(null)

    /** Nodos de texto que caen dentro de la selección (solo tras soltar). */
    var selectedNodes by mutableStateOf<List<ScreenNode>>(emptyList())
    var selectedText by mutableStateOf("")

    fun prepare(nodes: List<ScreenNode>) {
        active = true
        bitmap = null
        this.nodes = nodes
        clearSelection()
    }

    fun updateSelection(rect: Rect?) {
        selection = rect
    }

    /** Se llama al soltar el dedo: consolida qué texto ha quedado seleccionado. */
    fun commitSelection() {
        val r = selection
        if (r == null || r.width() < 8 || r.height() < 8) {
            clearSelection()
            return
        }
        val picked = nodes.filter { Rect.intersects(it.bounds, r) }
        selectedNodes = picked
        selectedText = picked.joinToString(" ") { it.text }.trim()
    }

    fun clearSelection() {
        selection = null
        selectedNodes = emptyList()
        selectedText = ""
    }

    fun reset() {
        active = false
        bitmap = null
        nodes = emptyList()
        clearSelection()
    }
}
