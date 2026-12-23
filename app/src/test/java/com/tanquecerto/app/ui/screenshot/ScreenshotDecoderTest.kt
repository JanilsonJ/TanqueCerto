package com.tanquecerto.app.ui.screenshot

import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ScreenshotDecoderTest {
    @Test
    fun screenshotOfAPhoneIsNotReduced() {
        assertEquals(1, screenshotSampleSize(1080, 2400))
        assertEquals(1, screenshotSampleSize(1440, 3200))
        // Print com rolagem: reduzir pelo maior lado deixaria o texto ilegível.
        assertEquals(1, screenshotSampleSize(1080, 10_000))
    }

    @Test
    fun hugeImageIsReducedToTheMemoryLimit() {
        assertEquals(2, screenshotSampleSize(4000, 6000))
        assertEquals(16, screenshotSampleSize(50_000, 50_000))
    }

    @Test
    fun imageTooSmallToReadIsRefused() {
        assertNull(screenshotSampleSize(31, 500))
        assertNull(screenshotSampleSize(-1, -1))
        // Fica pequena só depois de reduzida.
        assertNull(screenshotSampleSize(60, 1_000_000))
    }

    @Test
    fun endlessStreamIsInterruptedAtTheLimit() {
        val source = ByteArrayInputStream(ByteArray(100))

        assertEquals(100, LimitedInputStream(source, 100).readBytes().size)
        assertThrows(IOException::class.java) {
            LimitedInputStream(ByteArrayInputStream(ByteArray(101)), 100).readBytes()
        }
    }
}
