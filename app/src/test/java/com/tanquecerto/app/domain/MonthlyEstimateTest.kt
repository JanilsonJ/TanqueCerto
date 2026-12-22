package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlyEstimateTest {
    private val car = Vehicle("1", "Carro", EngineType.FLEX, Consumption.of(ethanol = 8.0, gasoline = 10.0), tankLiters = 50)
    private val prices = FuelPrices(
        mapOf(
            Fuel.ETHANOL to PricePerLiter(4_000),
            Fuel.REGULAR to PricePerLiter(6_000),
            Fuel.PREMIUM to PricePerLiter(6_500)
        )
    )

    @Test
    fun weekBecomesTheAverageMonthOfTheYear() {
        assertEquals(433.33, MonthlyEstimate.monthlyKm(100.0, DistancePeriod.WEEK), 0.01)
        assertEquals(100.0, MonthlyEstimate.monthlyKm(100.0, DistancePeriod.MONTH), 0.0)
    }

    @Test
    fun ordersByMonthlyCostAndSaysHowOftenTheTankEmpties() {
        val fuels = MonthlyEstimate.fuels(1_000.0, prices, car)

        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), fuels.map { it.fuel })
        assertEquals(50_000L, fuels[0].cents)
        assertEquals(125.0, fuels[0].liters!!, 1e-9)
        assertEquals(12, fuels[0].refuelEveryDays)
        assertEquals(MonthlySaving(Fuel.ETHANOL, Fuel.REGULAR, 10_000), MonthlyEstimate.saving(fuels))
    }

    @Test
    fun fuelWithoutConsumptionGoesLastAndGivesNoSaving() {
        val fuels = MonthlyEstimate.fuels(1_000.0, prices, car.withKmPerLiter(FuelType.ETHANOL, null))

        assertEquals(Fuel.ETHANOL, fuels.last().fuel)
        assertNull(fuels.last().cents)
        assertNull(MonthlyEstimate.saving(fuels))
    }
}
