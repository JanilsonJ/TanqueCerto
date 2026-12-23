package com.tanquecerto.app.ui.home

import com.tanquecerto.app.ui.common.LayoutFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Larguras em dp, com o espaço de 8 entre os ladrilhos. */
class ShortcutColumnsTest {
    @Test
    fun threeColumnsFitUntilTheWidestWordNoLongerDoes() {
        // Janela de 360 dp menos as margens: três colunas de 104.
        assertEquals(3, shortcutColumns(available = 328, widestTile = 104, gap = 8))
        assertEquals(2, shortcutColumns(available = 328, widestTile = 105, gap = 8))
    }

    @Test
    fun twoColumnsFitUntilTheWidestWordNoLongerDoes() {
        assertEquals(2, shortcutColumns(available = 328, widestTile = 160, gap = 8))
        assertEquals(1, shortcutColumns(available = 328, widestTile = 161, gap = 8))
    }

    @Test
    fun oneColumnIsTheLastResort() {
        assertEquals(1, shortcutColumns(available = 100, widestTile = 300, gap = 8))
        assertEquals(1, shortcutColumns(available = 0, widestTile = 10, gap = 8))
    }

    @Test
    fun noWordIsSplitWhileOneColumnFits() {
        val widest = 186
        for (available in widest..600) {
            val columns = shortcutColumns(available, widest, gap = 8)
            assertTrue("$available", LayoutFit.columnWidth(available, columns, 8) >= widest)
        }
    }
}
