package com.tanquecerto.app.domain.reading

import kotlin.math.max
import kotlin.math.min

/** Quanto do menor lado precisa coincidir para duas caixas estarem na mesma linha ou coluna. */
private const val MIN_ALIGNED_SHARE = 0.3

/** Sobreposição, em fração da altura do texto, que ainda conta como "ao lado". */
private const val TOUCHING_OVERLAP = 0.25

internal fun ScreenBox.sharesRowWith(other: ScreenBox): Boolean =
    min(bottom, other.bottom) - max(top, other.top) >= min(height, other.height) * MIN_ALIGNED_SHARE

internal fun ScreenBox.sharesColumnWith(other: ScreenBox): Boolean =
    min(right, other.right) - max(left, other.left) >= min(width, other.width) * MIN_ALIGNED_SHARE

/** Lado em que um texto está em relação a um preço. */
internal enum class Side {
    LEFT, RIGHT, ABOVE, BELOW;

    /** Distância de [from] até a borda mais próxima de [to]; negativa quando se sobrepõem. */
    fun gap(from: ScreenBox, to: ScreenBox): Int = when (this) {
        LEFT -> from.left - to.right
        RIGHT -> to.left - from.right
        ABOVE -> from.top - to.bottom
        BELOW -> to.top - from.bottom
    }

    /** Distância de [from] até uma linha deste lado; negativa quando ela já ficou para trás. */
    fun distance(from: ScreenBox, line: Int): Int = when (this) {
        LEFT -> from.left - line
        RIGHT -> line - from.right
        ABOVE -> from.top - line
        BELOW -> line - from.bottom
    }

    /** Distância de [from] até a borda mais afastada de [to]. */
    private fun reach(from: ScreenBox, to: ScreenBox): Int = when (this) {
        LEFT -> from.left - to.left
        RIGHT -> to.right - from.right
        ABOVE -> from.top - to.top
        BELOW -> to.bottom - from.bottom
    }

    fun holds(from: ScreenBox, to: ScreenBox): Boolean {
        val aligned = when (this) {
            LEFT, RIGHT -> from.sharesRowWith(to)
            ABOVE, BELOW -> from.sharesColumnWith(to)
        }
        return aligned && gap(from, to) >= -min(from.height, to.height) * TOUCHING_OVERLAP
    }

    /** Os textos deste lado que têm caminho livre até [from], isto é, sem outro inteiro no meio. */
    fun nearest(from: ScreenBox, among: List<Placed>): List<Placed> {
        val beside = among.filter { it.box !== from && holds(from, it.box) }
        val closestReach = beside.minOfOrNull { reach(from, it.box) } ?: return emptyList()
        return beside.filter { gap(from, it.box) < closestReach }
    }
}
