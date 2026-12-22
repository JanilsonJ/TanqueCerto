package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RefuelTest {
    private val valid = refuel("2026-12-01", liters = 40.0, price = 5_990, km = 10_000)

    @Test
    fun cashbackLowersTheNetSpendingButNotWhatWasPaidAtThePump() {
        val refuel = valid.copy(cashback = PricePerLiter(250))

        assertEquals(23_960L, refuel.totalCents)
        assertEquals(PricePerLiter(5_740), refuel.netPrice)
        assertEquals(1_000L, refuel.cashbackCents)
        assertEquals(22_960L, refuel.netCents)
    }

    @Test
    fun withoutCashbackNetIsWhatWasPaid() {
        assertEquals(valid.price, valid.netPrice)
        assertEquals(0L, valid.cashbackCents)
        assertEquals(valid.totalCents, valid.netCents)
    }

    @Test
    fun cashbackNeverExceedsWhatWasPaid() {
        // R$ 1,00 a 14,814 dá 67,504 mL, guardados como 68, que valem mais de R$ 1,00.
        val price = PricePerLiter(14_814)
        val amount = RefuelMath.fromTotal(100, price)
        val refuel = valid.copy(
            price = price,
            cashback = PricePerLiter(14_813),
            milliliters = amount.milliliters,
            totalCents = amount.totalCents
        )

        assertEquals(0L, refuel.netCents)
    }

    @Test
    fun rejectsIncoherentValues() {
        val gasoline = ComparedFuel(Fuel.PREMIUM, PricePerLiter(6_000), 1.0)
        val invalid = listOf<() -> Refuel>(
            { valid.copy(id = " ") },
            { valid.copy(vehicleId = "") },
            { valid.copy(atMillis = 0) },
            { valid.copy(price = PricePerLiter(0)) },
            { valid.copy(cashback = PricePerLiter(0)) },
            { valid.copy(cashback = valid.price) },
            { valid.copy(milliliters = 0) },
            { valid.copy(milliliters = Long.MAX_VALUE) },
            { valid.copy(totalCents = 0) },
            { valid.copy(totalCents = valid.totalCents + 3) },
            { valid.copy(milliliters = valid.milliliters - 10) },
            { valid.copy(odometerKm = -1) },
            { valid.copy(odometerKm = 2_000_000) },
            { valid.copy(compared = gasoline) }
        )

        invalid.forEachIndexed { index, build ->
            assertThrows("caso $index", IllegalArgumentException::class.java) { build() }
        }
    }

    @Test
    fun comparedFuelRejectsImpossibleYield() {
        for (yield in listOf(0.0, -1.0, 0.05, 11.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows("$yield", IllegalArgumentException::class.java) {
                ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_000), yield)
            }
        }
    }

    @Test
    fun relativeYieldIsTheOtherOptionOverTheRefueledOne() {
        val compared = ComparedFuel.of(Fuel.ETHANOL, PricePerLiter(4_000), kmPerLiter = 7.0, refueledKmPerLiter = 10.0)

        assertEquals(0.7, compared.relativeYield, 1e-9)
    }

    @Test
    fun orderIsByTimeThenOdometerThenId() {
        val later = refuel("2026-12-02", km = 1)
        val withoutKm = refuel("2026-12-01", km = null)
        val lowKm = refuel("2026-12-01", km = 100, id = "z")
        val highKm = refuel("2026-12-01", km = 200, id = "a")
        val sameKm = highKm.copy(id = "b")

        assertEquals(
            listOf(withoutKm, lowKm, highKm, sameKm, later),
            listOf(sameKm, later, highKm, withoutKm, lowKm).sortedWith(Refuel.chronological)
        )
    }
}
