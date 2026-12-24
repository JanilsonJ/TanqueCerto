package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenOnceTest {
    private val opening = OpenOnce()
    private val opened = mutableListOf<String>()

    private fun open(name: String) = opening.open { opened += name }

    /** O segundo toque pode ser em outra linha da mesma tela. */
    @Test
    fun onlyTheFirstTouchOpensUntilTheScreenComesBack() {
        open("sobre")
        open("sobre")
        open("apps")
        assertEquals(listOf("sobre"), opened)
        assertTrue(opening.isOpening)

        opening.release()
        open("apps")
        assertEquals(listOf("sobre", "apps"), opened)
    }

    /** Sem seletor no celular, nada cobre a tela, e ela não volta à frente para soltar a trava. */
    @Test
    fun whatDidNotOpenDoesNotHoldTheNextTouch() {
        opening.openIf { false }
        assertFalse(opening.isOpening)

        opening.openIf { opened += "seletor"; true }
        open("sobre")
        assertEquals(listOf("seletor"), opened)
    }
}
