package com.snakescreensearch.overlay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Estado observable de la cápsula flotante, compartido entre el servicio y Compose. */
class CapsuleState(
    position: CapsulePosition,
    holdTimeMs: Int,
) {
    var position by mutableStateOf(position)
    var holdTimeMs by mutableStateOf(holdTimeMs)
    var expanded by mutableStateOf(false)
}
