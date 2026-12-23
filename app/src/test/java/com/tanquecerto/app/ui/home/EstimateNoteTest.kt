package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelBudget
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.MonthlyEstimate
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.withKmPerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EstimateNoteTest {
    private val complete = Vehicle("hb20x", "HB20X 1.6", EngineType.FLEX, Consumption.of(ethanol = 7.7, gasoline = 10.9))
    private val onlyGasoline = complete.withKmPerLiter(FuelType.ETHANOL, null)
    private val none = onlyGasoline.withKmPerLiter(FuelType.GASOLINE, null)

    private val both = prices(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190)
    private val ethanol = prices(Fuel.ETHANOL to 4090)

    private fun prices(vararg prices: Pair<Fuel, Int>) =
        FuelPrices(prices.associate { it.first to PricePerLiter(it.second) })

    @Test
    fun oneCalculatedLineIsEnough() {
        assertTrue(usesSavedConsumption(both, complete))
        assertTrue(usesSavedConsumption(both, onlyGasoline))
    }

    @Test
    fun withoutAnyCalculatedLineTheConsumptionIsNotMentioned() {
        assertFalse(usesSavedConsumption(both, none))
        // O consumo salvo é o da gasolina, e só há preço do etanol.
        assertFalse(usesSavedConsumption(ethanol, onlyGasoline))
        // Preço de um combustível que o motor não usa não vira linha.
        assertFalse(usesSavedConsumption(prices(Fuel.DIESEL to 5990), complete))
    }

    @Test
    fun itAgreesWithTheLinesOfBothSheets() {
        for (prices in listOf(both, ethanol)) {
            for (car in listOf(complete, onlyGasoline, none)) {
                val expected = usesSavedConsumption(prices, car)
                assertEquals(expected, FuelBudget.ranges(100.0, prices, car).any { it.km != null })
                assertEquals(expected, MonthlyEstimate.fuels(1_000.0, prices, car).any { it.cents != null })
            }
        }
    }
}
