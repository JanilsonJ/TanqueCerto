package com.tanquecerto.app.ui.common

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

    @Test
    fun withoutAWidthThereIsNothingToFit() {
        assertEquals(56f, sizeThatKeepsWords(56f, widestWord = 400f, available = 0), 0f)
    }
}
