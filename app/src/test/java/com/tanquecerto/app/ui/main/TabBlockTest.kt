package com.tanquecerto.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabBlockTest {
    private val home = TabBlock(0f, 100f)
    private val expenses = TabBlock(100f, 200f)
    private val garage = TabBlock(200f, 300f)

    @Test
    fun rightEdgeLeadsWhenGoingRight() {
        assertEquals(TabBlock(25f, 180f), home.toward(expenses, front = 0.8f, rear = 0.25f))
    }

    @Test
    fun leftEdgeLeadsWhenGoingLeft() {
        assertEquals(TabBlock(120f, 275f), garage.toward(expenses, front = 0.8f, rear = 0.25f))
    }

    @Test
    fun startsWhereItIsAndEndsOnTheTarget() {
        assertEquals(home, home.toward(garage, front = 0f, rear = 0f))
        assertEquals(garage, home.toward(garage, front = 1f, rear = 1f))
        assertEquals(home, garage.toward(home, front = 1f, rear = 1f))
    }

    @Test
    fun interruptedHalfwayContinuesFromTheStretchedBlock() {
        val stretched = home.toward(garage, front = 0.8f, rear = 0.25f)

        assertEquals(stretched, stretched.toward(home, front = 0f, rear = 0f))
        // Voltando, a frente passa a ser a esquerda, mesmo com o bloco ainda esticado.
        val back = stretched.toward(home, front = 1f, rear = 0.5f)
        assertEquals(0f, back.left)
        assertTrue("$back", back.right > home.right)
    }

    @Test
    fun phaseWaitsForTheDelayAndStopsAtTheEnd() {
        assertEquals(0f, phase(elapsed = 0f, duration = 180, delay = 40))
        assertEquals(0f, phase(elapsed = 40f, duration = 180, delay = 40))
        assertEquals(0.5f, phase(elapsed = 130f, duration = 180, delay = 40))
        assertEquals(1f, phase(elapsed = 220f, duration = 180, delay = 40))
        assertEquals(1f, phase(elapsed = 380f, duration = 200))
    }
}
