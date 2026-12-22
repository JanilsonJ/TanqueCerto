package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TripCalculatorTest {
    private fun plan(distance: Double = 100.0, roundTrip: Boolean = false, tank: Int? = 50) =
        TripPlan(distance, roundTrip, PricePerLiter(5_000), 10.0, tank)

    @Test
    fun fuelTollAndParkingAddUpInCents() {
        val cost = TripCalculator.cost(plan().copy(tollCents = 1_250, parkingCents = 800))

        assertEquals(10.0, cost.liters, DELTA)
        assertEquals(5_000L, cost.fuelCents)
        assertEquals(7_050L, cost.totalCents)
    }

    @Test
    fun roundTripDoublesTheDistanceButNotTheFees() {
        val cost = TripCalculator.cost(plan(roundTrip = true).copy(tollCents = 1_000))

        assertEquals(200.0, cost.totalKm, DELTA)
        assertEquals(10_000L, cost.fuelCents)
        assertEquals(11_000L, cost.totalCents)
    }

    @Test
    fun fuelRoundsHalfUpToTheCent() {
        // 1 km a 4,05 e 10 km/L = 0,405.
        val cost = TripCalculator.cost(TripPlan(1.0, false, PricePerLiter(4_050), 10.0, null))

        assertEquals(41L, cost.fuelCents)
    }

    @Test
    fun countsStopsOnlyBeyondAFullTank() {
        assertEquals(0, TripCalculator.cost(plan(distance = 500.0)).refuels)
        assertEquals(1, TripCalculator.cost(plan(distance = 501.0)).refuels)
        assertEquals(2, TripCalculator.cost(plan(distance = 1_001.0)).refuels)
    }

    @Test
    fun unknownTankUsesTheDefaultAndSaysSo() {
        val cost = TripCalculator.cost(plan(tank = null))

        assertEquals(FuelRules.DEFAULT_TANK_LITERS, cost.tankLiters)
        assertFalse(cost.tankInformed)
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
