package com.tanquecerto.app.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STATION = "com.posto.app"
private const val OTHER_STATION = "com.outro.posto"
private const val LAUNCHER = "com.launcher"
private const val OWN = "com.tanquecerto.app"

class FrontAppTest {
    private fun app(name: String?, focused: Boolean = false, layer: Int = 0, pip: Boolean = false) =
        WindowSnapshot(WindowKind.APPLICATION, name, focused, layer, pip)

    private val system = WindowSnapshot(WindowKind.OTHER, packageName = null, focused = true, layer = 9)

    private fun front(vararg windows: WindowSnapshot, current: String? = null) =
        frontApp(windows.toList(), current) { it == STATION || it == OTHER_STATION }

    @Test
    fun monitoredAppOnScreen() = assertEquals(FrontApp.Monitored(STATION), front(app(STATION)))

    @Test
    fun anotherAppMeansTheStationAppWasLeft() {
        assertEquals(FrontApp.Elsewhere, front(app(LAUNCHER), system))
        assertEquals(FrontApp.Elsewhere, front(app(OWN, focused = true)))
    }

    @Test
    fun shadeKeyboardAndOverlaysDoNotCount() {
        assertEquals(FrontApp.Monitored(STATION), front(system, app(STATION)))
        // Cortina aberta cobre o app: sem janela de app, nada se decide.
        assertEquals(FrontApp.Unknown, front(system))
        assertEquals(FrontApp.Unknown, front())
    }

    @Test
    fun pictureInPictureDoesNotCount() {
        assertEquals(FrontApp.Monitored(STATION), front(app(LAUNCHER, layer = 5, pip = true), app(STATION)))
        assertEquals(FrontApp.Unknown, front(app(STATION, pip = true)))
    }

    @Test
    fun splitScreenAndDialogKeepTheStationApp() {
        assertEquals(FrontApp.Monitored(STATION), front(app(STATION), app(LAUNCHER, focused = true, layer = 2)))
    }

    @Test
    fun betweenTwoStationsTheFocusedThenTheTopOneWins() {
        assertEquals(
            FrontApp.Monitored(STATION),
            front(app(STATION, focused = true), app(OTHER_STATION, layer = 3))
        )
        assertEquals(FrontApp.Monitored(OTHER_STATION), front(app(STATION), app(OTHER_STATION, layer = 3)))
    }

    @Test
    fun theAppInUseStaysWhileTheFocusIsOnTheCard() {
        val windows = arrayOf(app(STATION, layer = 1), app(OTHER_STATION, layer = 3))
        assertEquals(FrontApp.Monitored(STATION), front(*windows, current = STATION))
        assertEquals(
            FrontApp.Monitored(OTHER_STATION),
            front(app(STATION), app(OTHER_STATION, focused = true), current = STATION)
        )
    }

    @Test
    fun windowWithoutPackageYetDecidesNothing() {
        assertEquals(FrontApp.Unknown, front(app(null)))
        assertEquals(FrontApp.Monitored(STATION), front(app(null), app(STATION)))
    }

    @Test
    fun hiddenButtonStaysHiddenUntilTheAppIsLeft() {
        val hidden = Presence().after(FrontApp.Monitored(STATION)).hideButton()
        assertFalse(hidden.wantsButton)
        // Outra tela do mesmo app, ou a cortina, não trazem o botão de volta.
        assertFalse(hidden.after(FrontApp.Monitored(STATION)).wantsButton)
        assertFalse(hidden.after(FrontApp.Unknown).wantsButton)
        assertTrue(hidden.after(FrontApp.Elsewhere).after(FrontApp.Monitored(STATION)).wantsButton)
        assertTrue(hidden.after(FrontApp.Monitored(OTHER_STATION)).wantsButton)
    }

    @Test
    fun leavingRemovesTheButton() {
        val there = Presence().after(FrontApp.Monitored(STATION))
        assertTrue(there.wantsButton)
        assertFalse(there.after(FrontApp.Elsewhere).wantsButton)
        assertTrue(there.after(FrontApp.Unknown).wantsButton)
    }
}
