package com.tanquecerto.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Larguras em dp, medidas na fonte do app a 15 dp e peso 800. */
class TabFitTest {
    private val largeFont = TabFit(listOf(38.3f, 48.4f, 63.9f, 102.7f), 13f..15f, 48, 24, 4..12)
    private val normalFont = TabFit(listOf(33.2f, 42f, 55.4f, 89f), 13f..13f, 48, 24, 4..12)

    @Test
    fun wideScreenKeepsTheDesign() {
        assertEquals(TabFit.Result(15f, 12), largeFont.within(400))
        assertEquals(TabFit.Result(13f, 12), normalFont.within(400))
    }

    @Test
    fun paddingShrinksBeforeTheLabel() {
        val fit = largeFont.within(308)

        assertEquals(15f, fit.labelSize)
        assertTrue(fit.padding in 4..11)
    }

    @Test
    fun fourTabsFitIn320DpWithTheLargestFont() {
        val fit = largeFont.within(268)

        assertEquals(4, fit.padding)
        assertTrue("${fit.labelSize}", fit.labelSize in 13f..14.5f)
    }

    @Test
    fun belowTheSmallestLabelThePaddingGivesWay() {
        assertEquals(13f, largeFont.within(230).labelSize)
        assertTrue(largeFont.within(230).padding < 4)
        assertEquals(TabFit.Result(13f, 0), largeFont.within(50))
    }
}
