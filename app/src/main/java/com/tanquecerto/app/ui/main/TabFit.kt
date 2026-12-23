package com.tanquecerto.app.ui.main

import kotlin.math.ceil
import kotlin.math.max

/**
 * Encaixe dos nomes das abas na largura da barra, em px. Primeiro encolhe o respiro dos lados; só
 * quando ele chega ao mínimo é que a letra diminui.
 */
internal class TabFit(
    /** Com a letra no maior tamanho de [sizes]. */
    private val labelWidths: List<Float>,
    private val sizes: ClosedFloatingPointRange<Float>,
    private val minTabWidth: Int,
    private val iconWidth: Int,
    private val paddings: IntRange
) {
    data class Result(val labelSize: Float, val padding: Int)

    fun within(available: Int): Result {
        var size = sizes.endInclusive
        while (size > sizes.start) {
            widestPadding(size, available)?.let { return Result(size, it) }
            size -= SIZE_STEP
        }
        // Abaixo do menor tamanho o nome não é lido: o respiro cede o que faltar.
        val padding = (paddings.last downTo 0).firstOrNull { width(sizes.start, it) <= available }
        return Result(sizes.start, padding ?: 0)
    }

    private fun widestPadding(size: Float, available: Int): Int? =
        paddings.reversed().firstOrNull { width(size, it) <= available }

    private fun width(size: Float, padding: Int): Int = labelWidths.sumOf { widest ->
        val label = ceil(widest * size / sizes.endInclusive).toInt()
        max(minTabWidth, max(iconWidth, label) + 2 * padding)
    }

    private companion object {
        const val SIZE_STEP = 0.5f
    }
}
