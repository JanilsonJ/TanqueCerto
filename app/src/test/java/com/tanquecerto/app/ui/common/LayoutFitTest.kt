package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutFitTest {
    @Test
    fun columnsDiscountTheGaps() {
        assertEquals(100, LayoutFit.columnWidth(320, 3, 10))
        assertEquals(320, LayoutFit.columnWidth(320, 1, 10))
        assertEquals(0, LayoutFit.columnWidth(320, 0, 10))
        assertEquals(0, LayoutFit.columnWidth(5, 2, 10))
    }

    @Test
    fun oneWideChildStacksAll() {
        assertTrue(LayoutFit.fitsInColumns(320, listOf(100, 100, 100), 10))
        assertFalse(LayoutFit.fitsInColumns(320, listOf(60, 101, 60), 10))
    }

    /** Os três números da Garagem em 360 dp: "limite do etanol" não cabe em um terço. */
    @Test
    fun columnsByContentKeepOneRowWhileTheSumFits() {
        assertEquals(listOf(100, 100, 100), LayoutFit.columnsByContent(320, listOf(100, 90, 90), 10))
        assertEquals(listOf(101, 93, 96), LayoutFit.columnsByContent(298, listOf(98, 90, 93), 4))
        assertEquals(listOf(98, 90, 94), LayoutFit.columnsByContent(290, listOf(98, 90, 94), 4))
        assertNull(LayoutFit.columnsByContent(289, listOf(98, 90, 94), 4))
    }

    @Test
    fun sideBySideWordsAddUpAndStackedOnesDoNot() {
        assertEquals(170, LayoutFit.wordsWidth(listOf(54, 100), sideBySide = true, inset = 16))
        assertEquals(116, LayoutFit.wordsWidth(listOf(54, 100), sideBySide = false, inset = 16))
        assertEquals(16, LayoutFit.wordsWidth(emptyList(), sideBySide = false, inset = 16))
    }

    /** O cartão do widget em 360 dp com fonte 200%: só a palavra caberia ao lado; com o ícone, não. */
    @Test
    fun theIconOfARowCountsWhenKeepingItsWords() {
        val word = 150
        val texts = LayoutFit.wordsWidth(listOf(word, 90), sideBySide = false, inset = 0)
        val row = LayoutFit.wordsWidth(listOf(ICON_AND_GAP, texts), sideBySide = true, inset = 16)

        assertTrue(LayoutFit.keepsWordsBeside(available = 328, word, endWidth = 128, gap = 14))
        assertFalse(LayoutFit.keepsWordsBeside(available = 328, row, endWidth = 128, gap = 14))
        assertTrue(LayoutFit.keepsWordsBeside(available = 362, row, endWidth = 128, gap = 14))
    }

    @Test
    fun thePaddingOfTheMainContentIsPartOfTheGap() {
        assertEquals(14, LayoutFit.gapBeside(gap = 14, mainPaddingEnd = 0))
        assertEquals(6, LayoutFit.gapBeside(gap = 14, mainPaddingEnd = 8))
        assertEquals(0, LayoutFit.gapBeside(gap = 14, mainPaddingEnd = 14))
        assertEquals("nunca sobrepõe", 0, LayoutFit.gapBeside(gap = 14, mainPaddingEnd = 16))
    }

    /** Uma linha com 16 dp de cada lado: o respiro da direita já está na largura dela, e não conta duas vezes. */
    @Test
    fun aPaddedRowDoesNotPayForTheGapTwice() {
        val row = LayoutFit.wordsWidth(listOf(ICON_AND_GAP, 150), sideBySide = true, inset = 16 + 16)
        val gap = LayoutFit.gapBeside(gap = 14, mainPaddingEnd = 16)

        assertTrue(LayoutFit.keepsWordsBeside(available = row + 128, row, endWidth = 128, gap))
        assertFalse(LayoutFit.keepsWordsBeside(available = row + 127, row, endWidth = 128, gap))
    }

    /** "Estacionamento" e "R$ 5,00" na viagem, em 320 dp: com fonte 150% o valor é curto, mas parte o nome. */
    @Test
    fun aShortValueStillDropsWhenItWouldBreakTheLabel() {
        assertTrue(LayoutFit.fitsBeside(available = 252, mainWidth = 176, endWidth = 86, gap = 14))
        assertFalse(LayoutFit.keepsWordsBeside(available = 252, wordsWidth = 176, endWidth = 86, gap = 14))
        assertTrue("fonte 100%", LayoutFit.keepsWordsBeside(available = 252, wordsWidth = 117, endWidth = 57, gap = 14))
    }

    @Test
    fun shortValueStaysBesideEvenWhenTitleWraps() {
        assertTrue(LayoutFit.fitsBeside(300, 600, 80, 14))
    }

    @Test
    fun wideValueStaysBesideOnlyIfNothingWraps() {
        assertTrue(LayoutFit.fitsBeside(300, 100, 160, 14))
        assertFalse(LayoutFit.fitsBeside(300, 140, 160, 14))
    }

    private companion object {
        const val ICON_AND_GAP = 40 + 14
    }
}
