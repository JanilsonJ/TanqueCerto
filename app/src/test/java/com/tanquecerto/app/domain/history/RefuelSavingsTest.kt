package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefuelSavingsTest {
    /** Rodar o mesmo com 40 L de etanol pede 28 L de gasolina. */
    private fun gasoline(price: Int) = ComparedFuel(Fuel.REGULAR, PricePerLiter(price), relativeYield = 1 / 0.7)

    private fun ethanol(compared: ComparedFuel?, cashback: Int? = null) =
        refuel("2026-12-01", liters = 40.0, fuel = Fuel.ETHANOL, price = 4_000, cashback = cashback, compared = compared)

    @Test
    fun savingIsWhatTheOtherWouldCostForTheSameDistance() {
        // 28 L × 6,00 = 168,00 contra 160,00.
        assertEquals(800L, RefuelSavings.centsOf(ethanol(gasoline(6_000))))
    }

    @Test
    fun choosingTheMoreExpensiveIsANegativeSaving() {
        // 28 L × 5,00 = 140,00 contra 160,00.
        assertEquals(-2_000L, RefuelSavings.centsOf(ethanol(gasoline(5_000))))
    }

    @Test
    fun cashbackCountsAsSaving() {
        assertEquals(1_600L, RefuelSavings.centsOf(ethanol(gasoline(6_000), cashback = 200)))
    }

    @Test
    fun unknownOtherOptionStaysOutAndIsReported() {
        val unknown = ethanol(compared = null)

        assertNull(RefuelSavings.centsOf(unknown))
        assertEquals(
            RefuelSavings(cents = -1_200, counted = 2, total = 3),
            RefuelSavings.of(listOf(ethanol(gasoline(6_000)), unknown, ethanol(gasoline(5_000))))
        )
        assertEquals(RefuelSavings(0, 0, 0), RefuelSavings.of(emptyList()))
    }
}
