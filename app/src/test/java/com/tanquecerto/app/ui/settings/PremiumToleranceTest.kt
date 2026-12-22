package com.tanquecerto.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PremiumToleranceTest {
    @Test
    fun stepsFiveCentsWithoutRoundingDrift() {
        var cents = PremiumTolerance.cents(0.05)
        repeat(19) { cents = PremiumTolerance.increase(cents) }

        assertEquals(100, cents)
        assertEquals(1.0, PremiumTolerance.reais(cents), 0.0)
    }

    @Test
    fun stopsAtTheLimits() {
        assertEquals(100, PremiumTolerance.increase(100))
        assertEquals(5, PremiumTolerance.decrease(5))
    }

    @Test
    fun aValueBetweenStepsGoesToTheNeighbourStep() {
        assertEquals(20, PremiumTolerance.increase(17))
        assertEquals(15, PremiumTolerance.decrease(17))
        assertEquals(10, PremiumTolerance.decrease(15))
    }
}
