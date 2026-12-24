package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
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

        assertFalse(month(listOf(october)).isCurrent)
    }

    @Test
    fun aMonthWithoutRefuelsInBetweenIsInTheChartButCannotBeChosen() {
        val state = month(listOf(october, december), month = YearMonth.of(2026, 10))

        assertEquals(YearMonth.of(2026, 10), state.summary.month)
        assertEquals(YearMonth.of(2026, 10), state.chart.selected)
        assertEquals(
            listOf(
                MonthBar(YearMonth.of(2026, 10), 24_000),
                MonthBar(YearMonth.of(2026, 11), null),
                MonthBar(YearMonth.of(2026, 12), 24_000)
            ),
            state.chart.bars
        )
    }

    /** Excluir o único registro do mês mostra o mais próximo; Desfazer volta ao mês em que se estava. */
    @Test
    fun undoingADeletionGoesBackToTheMonth() {
        val november = refuel("2026-11-10", vehicle = "flex")
        val wanted = YearMonth.of(2026, 11)
        val all = listOf(october, november, december)

        assertEquals(YearMonth.of(2026, 10), month(all - november, month = wanted).summary.month)
        assertEquals(wanted, month(all, month = wanted).summary.month)
    }

    @Test
    fun theCurrentMonthOnlyTellsHowMuchThePreviousOneClosedAt() {
        val november = refuel("2026-11-10", liters = 50.0, vehicle = "flex")

        assertEquals(
            MonthChange.PreviousTotal(YearMonth.of(2026, 11), netCents = 30_000),
            month(listOf(november, december)).change
        )
    }

    @Test
    fun aClosedMonthIsComparedWithThePreviousOne() {
        val november = refuel("2026-11-10", liters = 30.0, vehicle = "flex")
        val refuels = listOf(october, november, december)

        assertEquals(
            MonthChange.Difference(YearMonth.of(2026, 10), cents = -6_000),
            month(refuels, month = YearMonth.of(2026, 11)).change
        )
    }

    @Test
    fun withoutRefuelsInThePreviousMonthThereIsNothingToCompare() {
        assertNull(month(listOf(october, december)).change)
        assertNull(month(listOf(october, december), month = YearMonth.of(2026, 10)).change)
    }

    /** Só um backup de um celular adiantado traz isso. */
    @Test
    fun aMonthThatHasNotStartedIsNotComparedWithTheCurrentOne() {
        val next = month(listOf(december, refuel("2027-01-10", vehicle = "flex")))

        assertEquals(YearMonth.of(2027, 1), next.summary.month)
        assertFalse(next.isCurrent)
        assertNull(next.change)
    }

    @Test
    fun averagePriceIsTheNetTotalByLiter() {
        val refuels = listOf(
            refuel("2026-12-01", liters = 40.0, price = 6_000, cashback = 250),
            refuel("2026-12-20", liters = 10.0, price = 4_000)
        )

        // (240 - 10 + 40) / 50
        assertEquals(540L, month(refuels).averagePriceCents)
    }

    @Test
    fun averagePriceRoundsOnlyOnce() {
        // Dá 4,6646. Passar pelos milésimos, 4,665, daria 4,67.
        val refuel = refuel("2026-12-01").copy(
            price = PricePerLiter(4_665), milliliters = 15_819, totalCents = 7_379
        )

        assertEquals(466L, month(listOf(refuel)).averagePriceCents)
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
    fun filteringRedoesTotalChartAverageAndSplit() {
        val refuels = listOf(
            refuel("2026-09-10", vehicle = "flex"),
            refuel("2026-10-10", vehicle = "diesel", fuel = Fuel.DIESEL, liters = 20.0),
            refuel("2026-11-10", vehicle = "diesel", fuel = Fuel.DIESEL, liters = 30.0),
            refuel("2026-12-11", vehicle = "diesel", fuel = Fuel.DIESEL, liters = 10.0),
            december
        )

        val all = month(refuels)
        assertEquals(30_000L, all.summary.netCents)
        assertEquals(4, all.chart.bars.size)
        assertEquals(18_000L, all.chart.averageCents)
        assertEquals(listOf(Fuel.REGULAR, Fuel.DIESEL), all.fuels.map { it.fuel })

        val filtered = month(refuels, carId = "diesel")
        assertEquals("diesel", filtered.filter!!.selectedId)
        assertEquals(6_000L, filtered.summary.netCents)
        assertEquals(listOf(12_000L, 18_000L, 6_000L), filtered.chart.bars.map { it.netCents })
        assertEquals(15_000L, filtered.chart.averageCents)
        assertEquals(emptyList<FuelShare>(), filtered.fuels)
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
}
