package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonPlacementTest {
    private val portrait = ScreenArea(left = 0, top = 100, width = 1000, height = 2100)
    private val landscape = ScreenArea(left = 80, top = 60, width = 2100, height = 900)
    private val size = 100

    private fun origin(area: ScreenArea, position: ButtonPosition) =
        buttonOrigin(area, size, sideMargin = 4, position = position, defaultBottomGap = 250)

    @Test
    fun neverMovedSitsAboveTheBottomOnTheStoredSide() {
        assertEquals(WindowOrigin(896, 1850), origin(portrait, ButtonPosition(ButtonSide.RIGHT)))
        assertEquals(WindowOrigin(4, 1850), origin(portrait, ButtonPosition(ButtonSide.LEFT)))
    }

    @Test
    fun heightIsAProportionSoItSurvivesRotation() {
        val half = ButtonPosition(ButtonSide.LEFT, 0.5f)
        assertEquals(WindowOrigin(4, 1100), origin(portrait, half))
        assertEquals(WindowOrigin(84, 460), origin(landscape, half))
    }

    @Test
    fun neverLeavesTheArea() {
        assertEquals(2100, origin(portrait, ButtonPosition(ButtonSide.LEFT, 3f)).y)
        assertEquals(WindowOrigin(900, 100), withinArea(portrait, size, 5000, -5000))
        assertEquals(WindowOrigin(0, 2100), withinArea(portrait, size, -5000, 5000))
        // Área menor que o botão não pode estourar.
        assertEquals(WindowOrigin(0, 0), withinArea(ScreenArea(0, 0, 50, 50), size, 10, 10))
    }

    @Test
    fun droppingDocksToTheNearestSide() {
        assertEquals(ButtonSide.LEFT, droppedPosition(portrait, size, WindowOrigin(449, 100)).side)
        assertEquals(ButtonSide.RIGHT, droppedPosition(portrait, size, WindowOrigin(450, 100)).side)
    }

    @Test
    fun droppedHeightRoundTrips() {
        val dropped = droppedPosition(portrait, size, WindowOrigin(10, 600))
        assertEquals(0.25f, dropped.heightFraction)
        assertEquals(600, origin(portrait, dropped).y)
    }

    @Test
    fun overTargetOnlyWhenTheCentersAreClose() {
        val target = WindowOrigin(400, 1800)
        // Centros coincidem quando o botão fica 50 px para dentro do alvo de 200.
        assertTrue(isOverTarget(WindowOrigin(450, 1850), size, target, 200))
        assertTrue(isOverTarget(WindowOrigin(450, 1750), size, target, 200))
        assertFalse(isOverTarget(WindowOrigin(450, 1749), size, target, 200))
        assertFalse(isOverTarget(WindowOrigin(0, 0), size, target, 200))
    }
}
