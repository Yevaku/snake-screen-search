package com.snakescreensearch.accessibility

import android.graphics.Rect

/** Un bloque de texto detectado en la pantalla, con sus límites en coordenadas de pantalla. */
data class ScreenNode(
    val text: String,
    val bounds: Rect,
)
