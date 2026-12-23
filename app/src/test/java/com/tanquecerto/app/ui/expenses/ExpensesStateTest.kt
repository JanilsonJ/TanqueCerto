package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.noon
import com.tanquecerto.app.domain.history.refuel
import com.tanquecerto.app.domain.history.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ExpensesStateTest {
    private val flex = Vehicle("flex", "Onix", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
    private val diesel = Vehicle("diesel", "Hilux", EngineType.DIESEL, Consumption.of())

    private fun state(
        refuels: List<Refuel>,
        cars: List<Vehicle> = listOf(flex, diesel),
        carId: String? = null,
        month: YearMonth? = null
    ) = expensesState(ExpensesInput(refuels, cars, carId, month, noon("2026-12-22"), zone))

    private fun month(
        refuels: List<Refuel>,
        cars: List<Vehicle> = listOf(flex, diesel),
        carId: String? = null,
        month: YearMonth? = null
    ) = state(refuels, cars, carId, month) as ExpensesState.Month

    private val october = refuel("2026-10-10", vehicle = "flex")
    private val december = refuel("2026-12-10", vehicle = "flex")

    @Test
    fun nothingRegisteredIsEmpty() {
        assertEquals(ExpensesState.Empty(hasCar = true), state(emptyList()))
        assertEquals(ExpensesState.Empty(hasCar = false), state(emptyList(), cars = emptyList()))
    }

    @Test
    fun opensInTheLatestMonthWithRefuels() {
        val latest = month(listOf(october, december))
        assertEquals(YearMonth.of(2026, 12), latest.summary.month)
        assertTrue(latest.isCurrent)
        assertEquals(YearMonth.of(2026, 10), latest.older)
        assertNull(latest.newer)

        assertFalse(month(listOf(october)).isCurrent)
    }

    @Test
    fun navigationSkipsMonthsWithoutRefuels() {
        val older = month(listOf(october, december), month = YearMonth.of(2026, 10))

        assertNull(older.older)
        assertEquals(YearMonth.of(2026, 12), older.newer)
    }

    @Test
    fun aMonthThatLostItsRefuelsGivesWayToTheClosest() {
        assertEquals(
            YearMonth.of(2026, 10),
            month(listOf(october, december), month = YearMonth.of(2026, 11)).summary.month
        )
        assertEquals(YearMonth.of(2026, 10), month(listOf(october), month = YearMonth.of(2026, 5)).summary.month)
    }

    @Test
    fun filterOnlyExistsWithMoreThanOneCarRegistered() {
        assertNull(month(listOf(october, december)).filter)

        val both = month(listOf(refuel("2026-12-01", vehicle = "sumiu"), december))
        assertEquals(
            CarFilter(listOf(FilterCar("flex", "Onix"), FilterCar("sumiu", null)), selectedId = null),
            both.filter
        )
    }

    @Test
    fun filteringChangesTheTotalsAndTheConsumptions() {
        val refuels = listOf(december, refuel("2026-12-11", vehicle = "diesel", fuel = Fuel.DIESEL))

        val all = month(refuels)
        assertEquals(2, all.summary.refuels.size)
        assertEquals(listOf(flex, diesel), all.consumptions.map { it.car })

        val filtered = month(refuels, carId = "diesel")
        assertEquals("diesel", filtered.filter!!.selectedId)
        assertEquals(1, filtered.summary.refuels.size)
        assertEquals(listOf(diesel), filtered.consumptions.map { it.car })
    }

    @Test
    fun aFilterThatNoLongerExistsShowsEverything() {
        val refuels = listOf(december, refuel("2026-12-11", vehicle = "diesel", fuel = Fuel.DIESEL))

        assertNull(month(refuels, carId = "outro").filter!!.selectedId)
        assertEquals(2, month(refuels, carId = "outro").summary.refuels.size)
    }

    @Test
    fun savingsSayWhenTheyAreUnknownAndWhenTheyDoNotApply() {
        val compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_990), 0.7)
        val noChoice = refuel("2026-12-11", vehicle = "diesel", fuel = Fuel.DIESEL)
        val known = month(listOf(december, noChoice, refuel("2026-12-12", vehicle = "flex", compared = compared)))
        val savings = (known.savings as MonthSavings.Known).savings
        assertEquals(1, savings.counted)
        assertEquals("O diesel não tinha outra opção", 2, savings.total)

        assertEquals(MonthSavings.Unknown, month(listOf(december)).savings)
        assertEquals(MonthSavings.NotApplicable, month(listOf(noChoice)).savings)
    }

    @Test
    fun toolsNeedACarAndMonthlyAlsoNeedsUsablePrices() {
        val reading =
            LastReading(FuelPrices(mapOf(Fuel.REGULAR to PricePerLiter(6_000))), 1L, null, ReadingSource.TYPED)

        assertEquals(ExpensesTools(trip = false, monthly = false), expensesTools(null, reading))
        assertEquals(ExpensesTools(trip = true, monthly = false), expensesTools(flex, null))
        assertEquals(ExpensesTools(trip = true, monthly = true), expensesTools(flex, reading))
        assertEquals(ExpensesTools(trip = true, monthly = false), expensesTools(diesel, reading))
    }
}
