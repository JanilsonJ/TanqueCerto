package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DetourCalculatorTest {
    /** 40 L, 20 centavos mais barato lá, 6 km a mais no total. */
    private val plan = DetourPlan(
        priceHere = PricePerLiter(6_200),
        priceThere = PricePerLiter(6_000),
        milliliters = 40_000,
        extraKm = 6.0,
        kmPerLiter = 12.0
    )

    @Test
    fun detourFuelCostsThePriceThere() {
        val result = DetourCalculator.calculate(plan)

        assertEquals(800L, result.savingsCents)
        // Meio litro a 6,00; a 6,20 seriam 310.
        assertEquals(300L, result.detourCents)
        assertEquals(500L, result.balanceCents)
        assertTrue(result.isWorthIt)
    }

    @Test
    fun limitIsWhereTheBalanceReachesZero() {
        val limit = DetourCalculator.calculate(plan).maxExtraKm

        assertEquals(16.0, limit, 0.0)
        val atLimit = DetourCalculator.calculate(plan.copy(extraKm = limit))
        assertEquals(0L, atLimit.balanceCents)
        assertFalse(atLimit.isWorthIt)
    }

    @Test
    fun limitRoundsDown() {
        // 8,00 / 6,00 × 11,9 = 15,8667.
        assertEquals(15.8, DetourCalculator.calculate(plan.copy(kmPerLiter = 11.9)).maxExtraKm, 0.0)
    }

    @Test
    fun moreExpensiveStationNeverPays() {
        val result = DetourCalculator.calculate(plan.copy(priceThere = PricePerLiter(6_300)))

        assertEquals(-400L, result.savingsCents)
        assertEquals(-715L, result.balanceCents)
        assertEquals(0.0, result.maxExtraKm, 0.0)
        assertFalse(result.isWorthIt)
    }

    @Test
    fun refusesImpossibleValues() {
        val invalid = listOf<() -> DetourPlan>(
            { plan.copy(priceHere = PricePerLiter(0)) },
            { plan.copy(priceThere = PricePerLiter(0)) },
            { plan.copy(milliliters = 0) },
            { plan.copy(extraKm = -1.0) },
            { plan.copy(extraKm = Double.NaN) },
            { plan.copy(kmPerLiter = 0.0) },
            { plan.copy(kmPerLiter = Double.POSITIVE_INFINITY) }
        )

        invalid.forEachIndexed { index, build ->
            assertThrows("caso $index", IllegalArgumentException::class.java) { build() }
        }
    }
}
