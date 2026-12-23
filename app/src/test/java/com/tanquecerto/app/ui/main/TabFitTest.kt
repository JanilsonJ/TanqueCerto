package com.tanquecerto.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Larguras em dp. "Garagem", o maior nome, foi medido na fonte do app a 15 dp e peso 800. */
class TabFitTest {
    private val largeFont = TabFit(WIDEST_AT_15, 13f..15f, MIN_PADDING)
    private val normalFont = TabFit(WIDEST_AT_15 * 13 / 15, 13f..13f, MIN_PADDING)

    @Test
    fun phonesKeepTheDesign() {
        // Janela de 360 e de 320 dp, sem as margens e o respiro da barra.
        listOf(308 / 3, 268 / 3).forEach { tab ->
            assertEquals(15f, largeFont.labelSize(tab))
            assertEquals(13f, normalFont.labelSize(tab))
        }
    }

    @Test
    fun paddingShrinksBeforeTheLabel() {
        assertEquals(15f, largeFont.labelSize(72))
        assertTrue(paddingIn(72) >= MIN_PADDING)
    }

    @Test
    fun labelShrinksOnlyAfterThePaddingReachesTheMinimum() {
        val size = largeFont.labelSize(68)

        assertTrue("$size", size in 13.5f..14.5f)
        assertEquals(MIN_PADDING.toFloat(), paddingIn(68), 0.01f)
    }

    @Test
    fun belowTheSmallestLabelThePaddingGivesWay() {
        // Janela de 220 dp, a menor que o Android permite: o nome ainda cabe inteiro.
        val tab = 168 / 3

        assertEquals(13f, largeFont.labelSize(tab))
        assertTrue("${paddingIn(tab)}", paddingIn(tab) in 0f..MIN_PADDING.toFloat())
        assertEquals(13f, largeFont.labelSize(4))
    }

    /** O que sobra de cada lado do maior nome, com a letra escolhida para a largura. */
    private fun paddingIn(tab: Int): Float = (tab - WIDEST_AT_15 * largeFont.labelSize(tab) / 15) / 2

    private companion object {
        const val WIDEST_AT_15 = 63.9f
        const val MIN_PADDING = 4
    }
}
