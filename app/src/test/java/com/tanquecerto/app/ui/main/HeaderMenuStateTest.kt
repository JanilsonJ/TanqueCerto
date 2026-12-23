package com.tanquecerto.app.ui.main

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.backup.ExportResult
import com.tanquecerto.app.data.backup.ExportState
import com.tanquecerto.app.domain.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderMenuStateTest {

    @Test
    fun showsTheRealWidgetStateAndTheme() {
        WidgetStatus.entries.forEach { status ->
            assertEquals(
                HeaderMenuState(status, AppTheme.DARK, exporting = false),
                headerMenuState(status, AppTheme.DARK, ExportState.Idle)
            )
        }
    }

    @Test
    fun onlyARunningExportBlocksAnother() {
        assertTrue(exporting(ExportState.Running))
        assertFalse(exporting(ExportState.Idle))
        assertFalse(exporting(ExportState.Finished(ExportResult.NotOpened)))
    }

    private fun exporting(export: ExportState) = headerMenuState(WidgetStatus.ON, AppTheme.SYSTEM, export).exporting
}

/** Medidas em dp: menu de 318, margem de 16 e 8 entre o botão e o menu. */
class MenuPlacementTest {

    @Test
    fun opensBelowTheButtonAlignedToItsRight() {
        assertEquals(MenuPlacement(left = 56, top = 60, width = 318), place(390, anchorRight = 374, anchorBottom = 52))
    }

    @Test
    fun narrowScreenShrinksTheMenuToTheMargins() {
        assertEquals(MenuPlacement(left = 16, top = 60, width = 288), place(320, anchorRight = 304, anchorBottom = 52))
    }

    @Test
    fun followsTheCenteredColumnOfAWideScreen() {
        assertEquals(MenuPlacement(left = 382, top = 60, width = 318), place(900, anchorRight = 700, anchorBottom = 52))
    }

    @Test
    fun neverPassesTheMargins() {
        assertEquals(56, place(390, anchorRight = 390, anchorBottom = 52).left)
        assertEquals(16, place(390, anchorRight = 200, anchorBottom = 52).left)
    }

    @Test
    fun buttonScrolledOutOfTheScreenKeepsTheMenuOnIt() {
        assertEquals(16, place(390, anchorRight = 374, anchorBottom = -300).top)
    }

    private fun place(areaWidth: Int, anchorRight: Int, anchorBottom: Int) =
        menuPlacement(areaWidth, anchorRight, anchorBottom, menuWidth = 318, margin = 16, gap = 8)
}
