package com.tanquecerto.app.ui.common

/** Contas de encaixe usadas pelos layouts que se reorganizam com fonte grande ou tela estreita. */
object LayoutFit {
    /** O valor ao lado nunca é rebaixado se ocupar até esta fração da largura. */
    const val SHORT_END_FRACTION = 0.4f

    /** Largura de cada uma das [count] colunas iguais. */
    fun columnWidth(available: Int, count: Int, gap: Int): Int =
        if (count <= 0) 0 else ((available - gap * (count - 1)) / count).coerceAtLeast(0)

    /** Verdadeiro se todos cabem lado a lado em colunas iguais. */
    fun fitsInColumns(available: Int, requiredWidths: List<Int>, gap: Int): Boolean {
        val column = columnWidth(available, requiredWidths.size, gap)
        return requiredWidths.all { it <= column }
    }

    /**
     * Verdadeiro se o conteúdo da direita fica ao lado do principal: cabem os dois sem quebra, ou o
     * da direita é curto e sobra espaço para o principal quebrar em linhas.
     */
    fun fitsBeside(
        available: Int,
        mainWidth: Int,
        endWidth: Int,
        gap: Int,
        shortShare: Float = SHORT_END_FRACTION
    ): Boolean = mainWidth + gap + endWidth <= available || endWidth <= available * shortShare
}
