package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderTitleFitTest {

    @Test
    fun titleThatFitsKeepsTheDesignSize() {
        assertEquals(56f, fittedSize(56f, widestWord = 200f, available = 200), 0f)
    }

    @Test
    fun shrinksUntilTheWidestWordFits() {
        assertEquals(42f, fittedSize(56f, widestWord = 400f, available = 300), 0f)
        assertEquals(41f, fittedSize(56f, widestWord = 400f, available = 299), 0f)
    }

    /** "R$ 4,099" no cartão do histórico, em 320 dp com fonte 200%. */
    @Test
    fun aPriceIsOneWordAndShrinksWhole() {
        val price = Formatters.price(PricePerLiter(4_099))

        assertEquals(listOf(price), price.split(' ', '\n'))
        assertEquals(60f, fittedSize(64f, widestWord = 268f, available = 252), 0f)
    }

    /** "abastecimento", no título do estado vazio, em 320 dp com fonte 200%. */
    @Test
    fun aLongWordShrinksInsteadOfBreaking() {
        assertEquals(37f, fittedSize(42f, widestWord = 290f, available = 256), 0f)
    }

    /** "abastecimentos,", no apoio de "Exportar backup", entre o ícone e a seta: só encolhe com fonte grande. */
    @Test
    fun theSubtitleOfARowShrinksOnlyWithALargeFont() {
        val available = 180

        assertEquals("fonte 100%", 14f, fittedSize(14f, widestWord = 104f, available), 0f)
        assertEquals("fonte 150%", 21f, fittedSize(21f, widestWord = 156f, available), 0f)
        assertEquals("fonte 200%", 24f, fittedSize(28f, widestWord = 208f, available), 0f)
    }

    @Test
    fun withoutAWidthThereIsNothingToFit() {
        assertEquals(56f, fittedSize(56f, widestWord = 400f, available = 0), 0f)
    }

    /**
     * Medido no aparelho, em "abastecimento": 165 px de letra dão 1145 de largura, e 166 dão 1156, mais
     * do que a proporção. De onde quer que a procura comece, fica a maior letra que cabe de fato.
     */
    @Test
    fun theChosenSizeIsMeasuredAndNotEstimated() {
        val startsAbove = 1_308f
        val startsAt = 1_316f
        val startsBelow = 1_330f

        listOf(startsAbove, startsAt, startsBelow).forEach { designWidth ->
            val size = sizeThatKeepsWords(189f, available = 1_152) { size ->
                when (size) {
                    189f -> designWidth
                    166f -> 1_156f
                    165f -> 1_145f
                    else -> size * 1_145f / 165f
                }
            }
            assertEquals("largura no desenho: $designWidth", 165f, size, 0f)
        }
    }

    /** Com a largura na proporção da letra; [widestWord] é a da letra do desenho. */
    private fun fittedSize(designSize: Float, widestWord: Float, available: Int): Float =
        sizeThatKeepsWords(designSize, available) { size -> size * widestWord / designSize }
}
