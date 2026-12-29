package com.snakescreensearch.overlay

/** Posición configurable de la cápsula de SSS en el borde de la pantalla. */
enum class CapsulePosition(val label: String) {
    RIGHT("Derecha"),
    LEFT("Izquierda"),
    TOP("Arriba"),
    BOTTOM("Abajo");

    /** Las posiciones laterales usan una cápsula vertical; las superior/inferior, horizontal. */
    val isVertical: Boolean get() = this == LEFT || this == RIGHT
}
