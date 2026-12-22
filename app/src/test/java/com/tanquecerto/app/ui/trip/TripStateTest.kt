package com.tanquecerto.app.ui.trip

import com.tanquecerto.app.domain.ConsumptionPair
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripStateTest {
    private val manual = Vehicle("1", "Manual", gasolineKmPerLiter = 10.0, ethanolKmPerLiter = 7.0)

    private fun input(car: Vehicle = manual, road: Boolean = false) = TripInput(
        car = car,
        distance = "100",
        roundTrip = false,
        fuel = Fuel.REGULAR,
        price = "5,00",
        road = road,
        typedConsumption = "",
        toll = "",
        parking = ""
    )

    @Test
    fun usesTheCarConsumptionWhenItHasOne() {
        val state = tripState(input())

        assertEquals(10.0, state.carKmPerLiter!!, 0.0)
        assertEquals(5_000L, state.cost!!.totalCents)
    }

    @Test
    fun manualCarWithoutRoadConsumptionAsksForIt() {
        val missing = tripState(input(road = true))
        assertNull(missing.carKmPerLiter)
        assertNull(missing.cost)

        val typed = tripState(input(road = true).copy(typedConsumption = "12,5"))
        assertEquals(4_000L, typed.cost!!.totalCents)
    }

    @Test
    fun tableCarUsesTheRoadPair() {
        val table = manual.copy(
            usage = UsageProfile.MIXED,
            city = ConsumptionPair(7.0, 10.0),
            road = ConsumptionPair(9.0, 14.0)
        )

        val city = tripState(input(table)).carKmPerLiter!!
        val road = tripState(input(table, road = true)).carKmPerLiter!!

        assertEquals(1.4, road / city, 1e-9)
    }

    @Test
    fun emptyFieldsAreNotErrorsButBadOnesAre() {
        val empty = tripState(input().copy(distance = "", price = ""))
        assertEquals(emptySet<TripField>(), empty.invalid)
        assertNull(empty.cost)

        val bad = tripState(input().copy(distance = "0", toll = "abc"))
        assertEquals(setOf(TripField.DISTANCE, TripField.TOLL), bad.invalid)
        assertNull(bad.cost)
    }

    @Test
    fun splitsOnlyWhenPeopleAreGiven() {
        assertNull(tripState(input()).split)

        val divided = tripState(input().copy(people = "4", driverPays = false)).split!!
        assertEquals(3, divided.payers)
        assertEquals(1_666L, divided.baseCents)
        assertEquals(2, divided.higherPayers)

        val alone = tripState(input().copy(people = "1"))
        assertEquals(setOf(TripField.PEOPLE), alone.invalid)
        assertNull(alone.split)
    }
}
