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
     * Colunas iguais enquanto cabem; depois, cada uma com a largura do conteúdo dela e a sobra
     * repartida. Nulo quando nem a soma das larguras cabe.
     */
    fun columnsByContent(available: Int, requiredWidths: List<Int>, gap: Int): List<Int>? {
        val count = requiredWidths.size
        if (fitsInColumns(available, requiredWidths, gap)) return List(count) { columnWidth(available, count, gap) }
        val spare = available - requiredWidths.sum() - gap * (count - 1)
        return if (spare < 0) null else requiredWidths.map { it + spare / count }
    }

    /**
     * Largura de um grupo para nenhuma palavra ser partida, a partir da de cada filho com as margens
     * dele: lado a lado, somam; um embaixo do outro, vale a maior. [inset] é o preenchimento do grupo.
     */
    fun wordsWidth(children: List<Int>, sideBySide: Boolean, inset: Int): Int =
        inset + if (sideBySide) children.sum() else children.maxOrNull() ?: 0

    /** Verdadeiro se, com o da direita ao lado, sobra ao principal a largura das palavras dele. */
    fun keepsWordsBeside(available: Int, wordsWidth: Int, endWidth: Int, gap: Int): Boolean =
        wordsWidth <= available - gap - endWidth

    /**
     * O que falta para o [gap] entre o principal e o da direita: o respiro que o principal já tem desse
     * lado conta como parte dele.
     */
    fun gapBeside(gap: Int, mainPaddingEnd: Int): Int = (gap - mainPaddingEnd).coerceAtLeast(0)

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
