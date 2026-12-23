package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CashbackTest {
    /** O corte é exatamente 70%. */
    private val car = Vehicle(
        "1", "Redondo", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0), tankLiters = 50
    )

    private fun prices(ethanol: Int, regular: Int, vararg cashback: Pair<Fuel, Int>) = FuelPrices(
        mapOf(Fuel.ETHANOL to PricePerLiter(ethanol), Fuel.REGULAR to PricePerLiter(regular)),
        cashback.associate { (fuel, value) -> fuel to PricePerLiter(value) }
    )

    @Test
    fun cashbackCanTurnTheResultAroundAndThePumpPriceStays() {
        assertEquals(Fuel.REGULAR, winner(prices(4_400, 6_000)).ranking.first().fuel)

        val best = winner(prices(4_400, 6_000, Fuel.ETHANOL to 400)).ranking.first()

        assertEquals(Fuel.ETHANOL, best.fuel)
        assertEquals(PricePerLiter(4_400), best.price)
        assertEquals(PricePerLiter(400), best.cashback)
        assertEquals(PricePerLiter(4_000), best.netPrice)
        assertEquals(4.0 / 7.0, best.costPerKm, 1e-9)
    }

    @Test
    fun theEstimateWithoutACarIsAlsoOfTheNetPrices() {
        val estimate = FuelComparator.compare(prices(4_400, 6_000, Fuel.ETHANOL to 400), null) as Comparison.Estimate

        assertEquals(FuelType.ETHANOL, estimate.likely)
        assertEquals(4.0 / 6.0, estimate.ratio, 1e-9)
    }

    @Test
    fun thePremiumWarningComparesWhatEachOneReallyCosts() {
        val biker = Vehicle("2", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0))
        fun surcharge(cashback: Map<Fuel, PricePerLiter>): Double? {
            val prices = FuelPrices(
                mapOf(Fuel.REGULAR to PricePerLiter(6_000), Fuel.PREMIUM to PricePerLiter(6_300)), cashback
            )
            return FuelComparator.premiumSurcharge(prices, FuelComparator.compare(prices, biker), tolerance = 0.15)
        }

        assertNull(surcharge(emptyMap()))
        assertEquals(0.10, surcharge(mapOf(Fuel.PREMIUM to PricePerLiter(200)))!!, 1e-9)
    }

    @Test
    fun aMonthIsPaidWithTheNetPriceAndABudgetWithThePumpPrice() {
        val prices = prices(4_000, 6_000, Fuel.REGULAR to 1_000)

        val month = MonthlyEstimate.fuels(1_000.0, prices, car).first()
        assertEquals(Fuel.REGULAR to 50_000L, month.fuel to month.cents)
        assertEquals(PricePerLiter(6_000) to PricePerLiter(1_000), month.price to month.cashback)

        val budget = FuelBudget.ranges(60.0, prices, car).first { it.fuel == Fuel.REGULAR }
        assertEquals(10.0, budget.liters, 1e-9)
    }

    @Test
    fun anotherEngineLosesItsPriceAndItsCashback() {
        val all = FuelPrices(
            mapOf(Fuel.ETHANOL to PricePerLiter(4_000), Fuel.DIESEL to PricePerLiter(6_000)),
            mapOf(Fuel.ETHANOL to PricePerLiter(200), Fuel.DIESEL to PricePerLiter(100))
        )

        assertEquals(
            FuelPrices(mapOf(Fuel.DIESEL to PricePerLiter(6_000)), mapOf(Fuel.DIESEL to PricePerLiter(100))),
            all.acceptedBy(EngineType.DIESEL)
        )
    }

    @Test
    fun impossibleCashbackIsRefused() {
        listOf(Fuel.ETHANOL to 0, Fuel.ETHANOL to 4_400, Fuel.PREMIUM to 100).forEach { cashback ->
            assertThrows(IllegalArgumentException::class.java) { prices(4_400, 6_000, cashback) }
        }
    }

    private fun winner(prices: FuelPrices) = FuelComparator.compare(prices, car) as Comparison.Winner
}
