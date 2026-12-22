package com.tanquecerto.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadingGateTest {
    private val gate = LoadingGate()

    @Test
    fun waitShorterThanDelayShowsNothing() {
        gate.setLoading(true, 1_000)
        assertFalse(gate.isVisible(1_199))
        gate.setLoading(false, 1_199)
        assertFalse(gate.isVisible(1_300))
        assertNull(gate.millisToNextChange(1_300))
    }

    @Test
    fun finishingBeforeAnyCheckShowsNothing() {
        gate.setLoading(true, 0)
        // O aviso de 200 ms atrasou e a carga já tinha acabado.
        gate.setLoading(false, 250)
        assertFalse(gate.isVisible(250))
    }

    @Test
    fun appearsAfter200Millis() {
        gate.setLoading(true, 1_000)
        assertEquals(200L, gate.millisToNextChange(1_000))
        assertFalse(gate.isVisible(1_000))
        assertTrue(gate.isVisible(1_200))
        assertNull(gate.millisToNextChange(1_200))
    }

    @Test
    fun staysAtLeast400MillisOnceShown() {
        gate.setLoading(true, 0)
        assertTrue(gate.isVisible(200))
        gate.setLoading(false, 210)
        assertEquals(390L, gate.millisToNextChange(210))
        assertTrue(gate.isVisible(599))
        assertFalse(gate.isVisible(600))
        assertNull(gate.millisToNextChange(600))
    }

    @Test
    fun longWaitHidesAsSoonAsItEnds() {
        gate.setLoading(true, 0)
        assertTrue(gate.isVisible(200))
        gate.setLoading(false, 2_000)
        assertEquals(0L, gate.millisToNextChange(2_000))
        assertFalse(gate.isVisible(2_000))
    }

    @Test
    fun repeatedStartDoesNotPostponeTheIndicator() {
        gate.setLoading(true, 0)
        gate.setLoading(true, 150)
        assertTrue(gate.isVisible(200))
    }

    @Test
    fun restartingWhileVisibleKeepsItOnScreen() {
        gate.setLoading(true, 0)
        assertTrue(gate.isVisible(200))
        gate.setLoading(false, 300)
        gate.setLoading(true, 350)
        assertTrue(gate.isLoading)
        assertTrue(gate.isVisible(900))
        assertNull(gate.millisToNextChange(900))
    }

    @Test
    fun buttonWithoutMinimumTimeLeavesImmediately() {
        val button = LoadingGate(minVisibleMillis = 0)
        button.setLoading(true, 0)
        assertTrue(button.isVisible(200))
        button.setLoading(false, 201)
        assertFalse(button.isVisible(201))
    }
}
