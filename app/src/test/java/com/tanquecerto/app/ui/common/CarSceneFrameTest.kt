package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOLERANCE = 0.01f

/** Teto do carro e base da sombra, em unidades do quadro. */
private const val CAR_TOP = SCENE_CAR_Y + 3f * SCENE_CAR_SCALE
private const val SHADOW_BOTTOM = 83f

class CarSceneFrameTest {

    @Test
    fun matchesTheGarageCardOfTheDesign() {
        val frame = carSceneFrame(358f, 176f)
        assertEquals(358f / 160f, frame.scale, TOLERANCE)
        assertEquals(0f, frame.left, TOLERANCE)
        assertEquals((176f - 90f * frame.scale) / 2, frame.top, TOLERANCE)
    }

    @Test
    fun neverCutsTheCarNorLeavesGaps() {
        // Do celular estreito ao cartão de 600 dp, o mais largo que o app usa.
        listOf(328f to 186f, 358f to 176f, 360f to 186f, 600f to 176f, 181f to 124f).forEach { (width, height) ->
            val frame = carSceneFrame(width, height)
            assertTrue(frame.top + CAR_TOP * frame.scale >= 0f)
            assertTrue(frame.top + SHADOW_BOTTOM * frame.scale <= height)
            assertTrue(frame.left + SCENE_CAR_X * frame.scale >= 0f)
            assertTrue(frame.left + (SCENE_CAR_X + CAR_VIEWPORT_WIDTH * SCENE_CAR_SCALE) * frame.scale <= width)
            assertTrue(frame.left - SCENE_BACKDROP_MARGIN * frame.scale <= TOLERANCE)
            assertTrue(frame.top <= TOLERANCE)
            assertTrue(frame.top + SCENE_BACKDROP_HEIGHT * frame.scale >= height - TOLERANCE)
        }
    }
}
