package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun shortValueStaysBesideEvenWhenTitleWraps() {
        assertTrue(LayoutFit.fitsBeside(300, 600, 80, 14))
    }

    @Test
    fun wideValueStaysBesideOnlyIfNothingWraps() {
        assertTrue(LayoutFit.fitsBeside(300, 100, 160, 14))
        assertFalse(LayoutFit.fitsBeside(300, 140, 160, 14))
    }
}
