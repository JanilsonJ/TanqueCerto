package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderTitleFitTest {

    @Test
    fun titleThatFitsKeepsTheDesignSize() {
        assertEquals(56f, sizeThatKeepsWords(56f, widestWord = 200f, available = 200), 0f)
    }

    @Test
    fun shrinksUntilTheWidestWordFits() {
        assertEquals(42f, sizeThatKeepsWords(56f, widestWord = 400f, available = 300), 0f)
        assertEquals(41f, sizeThatKeepsWords(56f, widestWord = 400f, available = 299), 0f)
    }

    /** "R$ 4,099" no cartão do histórico, em 320 dp com fonte 200%. */
    @Test
    fun aPriceIsOneWordAndShrinksWhole() {
        val price = Formatters.price(PricePerLiter(4_099))

        assertEquals(listOf(price), price.split(' ', '\n'))
        assertEquals(60f, sizeThatKeepsWords(64f, widestWord = 268f, available = 252), 0f)
    }

    /** "abastecimento", no título do estado vazio, em 320 dp com fonte 200%. */
    @Test
    fun aLongWordShrinksInsteadOfBreaking() {
        assertEquals(37f, sizeThatKeepsWords(42f, widestWord = 290f, available = 256), 0f)
    }

    @Test
    fun withoutAWidthThereIsNothingToFit() {
        assertEquals(56f, sizeThatKeepsWords(56f, widestWord = 400f, available = 0), 0f)
    }
}
