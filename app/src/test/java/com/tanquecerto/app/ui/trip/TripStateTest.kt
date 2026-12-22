package com.tanquecerto.app.ui.trip

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.withKmPerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripStateTest {
    private val manual = Vehicle("1", "Manual", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))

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
            city = Consumption.of(ethanol = 7.0, gasoline = 10.0),
            road = Consumption.of(ethanol = 9.0, gasoline = 14.0)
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

    @Test
    fun ranksGarageCarsFromCheapestAndKeepsTheOnesWithoutConsumptionLast() {
        val thirsty = manual.copy(id = "2").withKmPerLiter(FuelType.GASOLINE, 8.0)
        val economic = manual.copy(id = "3").withKmPerLiter(FuelType.GASOLINE, 15.0)
        val unknown = manual.copy(id = "4").withKmPerLiter(FuelType.GASOLINE, null)

        val ranking = carCosts(input(), listOf(unknown, thirsty, manual, economic))

        assertEquals(listOf("3", "1", "2", "4"), ranking.map { it.car.id })
        assertEquals(5_000L, ranking[1].totalCents)
        assertNull(ranking.last().totalCents)
    }

    @Test
    fun onlyVehiclesThatAcceptTheFuelAreCompared() {
        val hilux = Vehicle("2", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val biz = Vehicle("3", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0), body = VehicleBody.SCOOTER)
        val garage = listOf(manual, hilux, biz)

        assertEquals(listOf("3", "1"), carCosts(input(), garage).map { it.car.id })
        assertEquals(listOf("1"), carCosts(input().copy(fuel = Fuel.ETHANOL), garage).map { it.car.id })
        assertEquals(
            listOf("2"),
            carCosts(input(hilux).copy(fuel = Fuel.DIESEL_S10), garage).map { it.car.id }
        )
    }

    @Test
    fun typedConsumptionFollowsTheRangeOfTheVehicle() {
        val biz = Vehicle("3", "Biz", EngineType.GASOLINE, Consumption(), body = VehicleBody.SCOOTER)

        assertEquals(1_000L, tripState(input(biz).copy(typedConsumption = "50")).cost!!.totalCents)
        assertEquals(setOf(TripField.CONSUMPTION), tripState(input(biz).copy(typedConsumption = "5")).invalid)
    }

    @Test
    fun opensWithTheRecommendedFuelOrTheFirstOneRead() {
        fun prices(vararg pairs: Pair<Fuel, Int>) = FuelPrices(pairs.toMap().mapValues { PricePerLiter(it.value) })

        assertEquals(Fuel.ETHANOL, suggestedFuel(prices(Fuel.ETHANOL to 3_000, Fuel.REGULAR to 6_000), manual))
        assertEquals(Fuel.PREMIUM, suggestedFuel(prices(Fuel.PREMIUM to 6_000), manual))
        assertEquals(Fuel.ETHANOL, suggestedFuel(prices(Fuel.ETHANOL to 3_000), manual))
        assertEquals(Fuel.REGULAR, suggestedFuel(null, manual))

        // Entre dois diesel, o mais barato não é recomendação: vale a ordem do motor.
        val hilux = Vehicle("2", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val both = prices(Fuel.REGULAR to 6_000, Fuel.DIESEL to 6_100, Fuel.DIESEL_S10 to 6_000)
        assertEquals(Fuel.DIESEL, suggestedFuel(both, hilux))
        assertEquals(Fuel.DIESEL_S10, suggestedFuel(prices(Fuel.DIESEL_S10 to 6_000), hilux))
    }

    @Test
    fun typedConsumptionIsOnlyOfTheCarInUse() {
        val other = manual.copy(id = "2")
        val typed = input(road = true).copy(typedConsumption = "10")

        val ranking = carCosts(typed, listOf(manual, other))

        assertEquals(listOf(5_000L, null), ranking.map { it.totalCents })
    }
}
