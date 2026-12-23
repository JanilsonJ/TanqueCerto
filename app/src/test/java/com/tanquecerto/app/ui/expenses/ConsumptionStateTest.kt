package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.DiscardReason
import com.tanquecerto.app.domain.history.refuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsumptionStateTest {
    private val car = Vehicle("carro", "Onix", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))

    private val oneStretch = listOf(refuel("2026-12-01", km = 10_000), refuel("2026-12-05", km = 10_440))
    private val twoStretches = oneStretch + refuel("2026-12-10", km = 10_880)

    private fun useOf(car: Vehicle) = carConsumption(car, twoStretches).lines.single().use

    @Test
    fun oneStretchShowsTheNumberButDoesNotOfferIt() {
        val line = carConsumption(car, oneStretch).lines.single()

        assertEquals(11.0, line.measured.kmPerLiter, 0.001)
        assertEquals(MeasuredUse.NEEDS_MORE, line.use)
    }

    @Test
    fun twoStretchesCanGoToTheCar() {
        assertEquals(MeasuredUse.OFFER, useOf(car))
        assertEquals(MeasuredUse.IN_USE, useOf(car.withMeasuredConsumption(FuelType.GASOLINE, 11.0)))
        assertEquals(MeasuredUse.NOT_ACCEPTED, useOf(car.copy(engine = EngineType.DIESEL)))
    }

    @Test
    fun sameNumberFromTheTableIsStillAnOffer() {
        assertEquals(MeasuredUse.OFFER, useOf(car.copy(usage = UsageProfile.CITY)))
    }

    @Test
    fun noStretchLeavesOnlyTheReasonsTheLatestFirst() {
        val refuels = listOf(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-05", km = 9_000),
            refuel("2026-12-10", km = 9_400, missed = true)
        )
        val consumption = carConsumption(car, refuels)

        assertTrue(consumption.lines.isEmpty())
        assertEquals(
            listOf(DiscardReason.MISSED_REFUEL, DiscardReason.ODOMETER_NOT_GROWING),
            consumption.discarded.map { it.reason }
        )
    }

    @Test
    fun theExpectedConsumptionIsTheOneWithPumpFuel() {
        // 15,9 km/L cabe em 1,6 vez os 10 digitados. Vindos da tabela, os mesmos 10 rendem menos no posto.
        val refuels = listOf(refuel("2026-12-01", km = 0), refuel("2026-12-05", km = 636))

        assertTrue(carConsumption(car, refuels).discarded.isEmpty())
        assertEquals(
            DiscardReason.FAR_FROM_REGISTERED,
            carConsumption(car.copy(usage = UsageProfile.CITY), refuels).discarded.single().reason
        )
    }

    @Test
    fun mixedFuelIsNotMeasured() {
        val refuels = listOf(refuel("2026-12-01", km = 0), refuel("2026-12-05", km = 400, fuel = Fuel.ETHANOL))

        assertEquals(DiscardReason.MIXED_FUEL, carConsumption(car, refuels).discarded.single().reason)
    }

    @Test
    fun changeOnATypedCarTouchesOnlyTheMeasuredFuel() {
        val change = consumptionChange(car, FuelType.GASOLINE, 11.234)

        assertEquals(10.0, change.current!!, 0.0)
        assertEquals(11.23, change.new, 0.0)
        assertFalse(change.leavesTable)
        assertTrue(change.adjusted.isEmpty())
        assertEquals(7.0, change.updated.kmPerLiter(FuelType.ETHANOL)!!, 0.0)
    }

    @Test
    fun changeOnATableCarSaysWhatElseMoves() {
        val table = car.copy(usage = UsageProfile.MIXED, city = Consumption.of(6.0, 9.0), road = Consumption.of(8.0, 11.0))
        val change = consumptionChange(table, FuelType.ETHANOL, 7.5)

        assertTrue(change.leavesTable)
        assertNull(change.updated.usage)
        assertEquals(setOf(FuelType.GASOLINE), change.adjusted.keys)
        assertEquals(table.city, change.updated.city)
    }

    @Test
    fun unknownConsumptionHasNoCurrentValue() {
        assertNull(consumptionChange(car.copy(consumption = Consumption.of()), FuelType.ETHANOL, 7.5).current)
    }
}
