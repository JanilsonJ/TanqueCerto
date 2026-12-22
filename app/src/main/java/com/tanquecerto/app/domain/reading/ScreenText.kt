package com.tanquecerto.app.domain.reading

/** Retângulo na tela, em pixels. Fora da área visível o Android entrega caixas vazias ou invertidas. */
data class ScreenBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/** Um texto da tela, na ordem da árvore. [box] é `null` quando a posição não é conhecida. */
data class ScreenText(val text: String, val box: ScreenBox? = null)
