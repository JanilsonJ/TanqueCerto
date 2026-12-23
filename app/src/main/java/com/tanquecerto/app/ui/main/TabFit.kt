package com.tanquecerto.app.ui.main

/**
 * Letra dos nomes das abas, em px, para o maior deles caber na largura de uma aba. O nome fica no
 * centro, então o respiro dos lados é o que sobra: ele cede primeiro, até [minPadding], e só depois a
 * letra diminui.
 */
internal class TabFit(
    /** Com a letra no maior tamanho de [sizes]. */
    private val widestLabel: Float,
    private val sizes: ClosedFloatingPointRange<Float>,
    private val minPadding: Int
) {
    /** Abaixo do menor tamanho o nome não é lido: a letra para nele e o respiro cede o que faltar. */
    fun labelSize(tabWidth: Int): Float {
        val room = tabWidth - 2 * minPadding
        return (sizes.endInclusive * room / widestLabel).coerceIn(sizes)
    }
}
