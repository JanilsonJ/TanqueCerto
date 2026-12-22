package com.tanquecerto.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLaunchTest {
    @Test
    fun closedAppGetsTheMainScreenUnderTheForm() {
        assertEquals(MainScreen.CREATE, mainScreenFor(null))
        assertEquals(MainScreen.CREATE, mainScreenFor(0))
    }

    @Test
    fun mainScreenAloneIsRecreatedSoTheFormEndsOnHome() {
        assertEquals(MainScreen.RECREATE, mainScreenFor(1))
    }

    @Test
    fun screensAboveTheMainOneAreNeverDestroyed() {
        assertEquals(MainScreen.KEEP, mainScreenFor(2))
        assertEquals(MainScreen.KEEP, mainScreenFor(5))
    }
}
