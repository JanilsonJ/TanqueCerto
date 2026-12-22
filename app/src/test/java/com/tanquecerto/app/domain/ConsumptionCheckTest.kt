package com.tanquecerto.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsumptionCheckTest {
    @Test
    fun warnsWhenEthanolMatchesGasolineOrIsBelowHalfOfIt() {
        assertTrue(ConsumptionCheck.isUnusual(13.0, 13.0))
        assertTrue(ConsumptionCheck.isUnusual(6.4, 13.0))
        assertFalse(ConsumptionCheck.isUnusual(6.5, 13.0))
        assertFalse(ConsumptionCheck.isUnusual(9.3, 13.3))
    }
}
