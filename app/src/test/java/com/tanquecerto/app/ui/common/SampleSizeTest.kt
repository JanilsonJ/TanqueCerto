package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class SampleSizeTest {
    @Test
    fun shrinksWithoutGoingBelowTheShownSize() {
        assertEquals(8, sampleSize(1280, 960, 126, 90))
        assertEquals(1, sampleSize(200, 150, 126, 90))
        assertEquals(2, sampleSize(1280, 200, 126, 90))
    }

    @Test
    fun keepsTheImageWhenTheSizeIsUnknown() {
        assertEquals(1, sampleSize(1280, 960, 0, 0))
    }
}
