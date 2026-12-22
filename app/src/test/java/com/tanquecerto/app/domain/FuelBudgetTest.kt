package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelBudgetTest {
    private val prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4_000), Fuel.REGULAR to PricePerLiter(6_250)))

    private fun car(gasoline: Double?, ethanol: Double?, usage: UsageProfile? = null) =
        Vehicle("1", "Carro", EngineType.FLEX, Consumption.of(ethanol = ethanol, gasoline = gasoline), usage = usage)

    @Test
    fun litersAndKmForEachFuelLongestRangeFirst() {
        val ranges = FuelBudget.ranges(100.0, prices, car(gasoline = 13.0, ethanol = 9.0))

        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR), ranges.map { it.fuel })
        assertEquals(25.0, ranges[0].liters, DELTA)
        assertEquals(225.0, ranges[0].km!!, DELTA)
        assertEquals(16.0, ranges[1].liters, DELTA)
        assertEquals(208.0, ranges[1].km!!, DELTA)
    }

    @Test
    fun missingConsumptionKeepsLitersAndGoesLast() {
        val ranges = FuelBudget.ranges(100.0, prices, car(gasoline = 13.0, ethanol = null))

        assertEquals(listOf(Fuel.REGULAR, Fuel.ETHANOL), ranges.map { it.fuel })
        assertEquals(25.0, ranges[1].liters, DELTA)
        assertNull(ranges[1].km)
    }

    @Test
    fun onlyTheFuelsOfTheEngineAreListed() {
        val withDiesel = FuelPrices(prices.byFuel + (Fuel.DIESEL to PricePerLiter(5_000)))
        val hilux = Vehicle("2", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val biz = Vehicle("3", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0))

        val diesel = FuelBudget.ranges(100.0, withDiesel, hilux).single()
        assertEquals(Fuel.DIESEL, diesel.fuel)
        assertEquals(200.0, diesel.km!!, DELTA)
        assertEquals(listOf(Fuel.REGULAR), FuelBudget.ranges(100.0, withDiesel, biz).map { it.fuel })
        assertEquals(
            setOf(Fuel.ETHANOL, Fuel.REGULAR),
            FuelBudget.ranges(100.0, withDiesel, car(gasoline = 13.0, ethanol = 9.0)).map { it.fuel }.toSet()
        )
    }

    @Test
    fun tableGasolineUsesThePumpBlend() {
        val regular = FuelBudget.ranges(100.0, prices, car(13.0, 9.0, UsageProfile.CITY)).first { it.fuel == Fuel.REGULAR }

        assertEquals(16.0 * 13.0 * FuelRules.PUMP_GASOLINE_YIELD, regular.km!!, DELTA)
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
