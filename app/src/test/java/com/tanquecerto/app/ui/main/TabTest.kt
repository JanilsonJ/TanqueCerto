package com.tanquecerto.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

class TabTest {
    @Test
    fun savedTabIsReadByName() {
        Tab.entries.forEach { assertEquals(it, Tab.named(it.name)) }
    }

    @Test
    fun tabThatNoLongerExistsFallsBackToHome() {
        // A versão 3.0 tinha Configurações como aba.
        assertEquals(Tab.HOME, Tab.named("SETTINGS"))
        assertEquals(Tab.HOME, Tab.named(null))
    }
}
