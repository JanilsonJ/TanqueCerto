package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import kotlin.math.hypot
import kotlin.math.roundToInt

/** A parte da tela livre de barras e recortes, em pixels nas coordenadas da janela. */
data class ScreenArea(val left: Int, val top: Int, val width: Int, val height: Int) {
    val right: Int get() = left + width
    val bottom: Int get() = top + height
}

/** Canto superior esquerdo de uma janela. */
data class WindowOrigin(val x: Int, val y: Int)

/**
 * Onde a janela quadrada de lado [size] fica para uma posição guardada. Sem altura guardada, fica a
 * [defaultBottomGap] do fim da área.
 */
fun buttonOrigin(
    area: ScreenArea,
    size: Int,
    sideMargin: Int,
    position: ButtonPosition,
    defaultBottomGap: Int
): WindowOrigin {
    val travel = travel(area, size)
    val offset = position.heightFraction?.let { (it * travel).roundToInt() } ?: (travel - defaultBottomGap)
    val x = when (position.side) {
        ButtonSide.LEFT -> area.left + sideMargin
        ButtonSide.RIGHT -> area.right - size - sideMargin
    }
    return WindowOrigin(x, area.top + offset.coerceIn(0, travel))
}

/** Durante o arraste o botão não sai da área. */
fun withinArea(area: ScreenArea, size: Int, x: Int, y: Int): WindowOrigin = WindowOrigin(
    x.coerceIn(area.left, maxOf(area.left, area.right - size)),
    y.coerceIn(area.top, area.top + travel(area, size))
)

/** O que guardar ao soltar: o lado mais próximo e a altura em proporção, que vale após girar a tela. */
fun droppedPosition(area: ScreenArea, size: Int, origin: WindowOrigin): ButtonPosition {
    val side = if (origin.x + size / 2 < area.left + area.width / 2) ButtonSide.LEFT else ButtonSide.RIGHT
    val travel = travel(area, size)
    val fraction = if (travel == 0) 0f else ((origin.y - area.top).toFloat() / travel).coerceIn(0f, 1f)
    return ButtonPosition(side, fraction)
}

/** O centro do botão está dentro do alvo de ocultar. */
fun isOverTarget(
    button: WindowOrigin,
    buttonSize: Int,
    target: WindowOrigin,
    targetSize: Int
): Boolean {
    val half = (buttonSize - targetSize) / 2f
    return hypot(button.x - target.x + half, button.y - target.y + half) <= targetSize / 2f
}

private fun travel(area: ScreenArea, size: Int): Int = (area.height - size).coerceAtLeast(0)
