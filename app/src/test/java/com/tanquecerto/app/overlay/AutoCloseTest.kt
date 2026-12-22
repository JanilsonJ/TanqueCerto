package com.tanquecerto.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoCloseTest {
    @Test
    fun closesAfterFifteenSecondsIdle() {
        assertEquals(15_000L, autoCloseDelay(true, hasTextField = false, fingerDown = false, screenReader = false))
    }

    @Test
    fun neverRunsWhileOffTypingTouchingOrWithScreenReader() {
        assertNull(autoCloseDelay(false, hasTextField = false, fingerDown = false, screenReader = false))
        assertNull(autoCloseDelay(true, hasTextField = true, fingerDown = false, screenReader = false))
        assertNull(autoCloseDelay(true, hasTextField = false, fingerDown = true, screenReader = false))
        assertNull(autoCloseDelay(true, hasTextField = false, fingerDown = false, screenReader = true))
    }
}
