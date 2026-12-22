package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlySummaryTest {
    private fun months(vararg refuels: Refuel, vehicle: String? = null) =
        MonthlySummary.byMonth(refuels.toList(), zone, vehicle)

    @Test
    fun groupsByMonthFromNewestToOldest() {
        val october = refuel("2026-10-31")
        val first = refuel("2026-12-01")
        val second = refuel("2026-12-20")

        val result = months(first, october, second)

        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 10)), result.map { it.month })
        assertEquals(listOf(second, first), result.first().refuels)
        assertEquals(emptyList<MonthlySummary>(), months())
    }

    @Test
    fun monthDependsOnTheZone() {
        // 31/12 às 22h em Brasília já é janeiro em UTC.
        val newYearsEve = Instant.parse("2027-01-01T01:00:00Z").toEpochMilli()
        val refuel = refuel("2026-12-31").copy(atMillis = newYearsEve)

        assertEquals(YearMonth.of(2026, 12), MonthlySummary.byMonth(listOf(refuel), zone).single().month)
        assertEquals(YearMonth.of(2027, 1), MonthlySummary.byMonth(listOf(refuel), ZoneOffset.UTC).single().month)
    }

    @Test
    fun addsSpendingCashbackLitersAndSavings() {
        val compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_900), relativeYield = 0.7)
        val summary = months(
            refuel("2026-12-01", liters = 40.0, price = 6_000, cashback = 250, compared = compared),
            refuel("2026-12-20", liters = 10.0, price = 6_500)
        ).single()

        assertEquals(30_500L, summary.totalCents)
        assertEquals(1_000L, summary.cashbackCents)
        assertEquals(29_500L, summary.netCents)
        assertEquals(50_000L, summary.milliliters)
        // 40 L a 7,00 equivalentes = 280,00 contra 230,00 líquidos.
        assertEquals(RefuelSavings(5_000, counted = 1, total = 2), summary.savings)
    }

    @Test
    fun comparesNetSpendingWithThePreviousMonth() {
        val result = months(
            refuel("2026-11-10", liters = 40.0, price = 5_250, cashback = 250),
            refuel("2026-12-10", liters = 50.0, price = 5_000)
        )

        assertEquals(MonthlyChange(differenceCents = 5_000, ratio = 0.25), result.first().change)
        assertNull(result.last().change)
    }

    @Test
    fun monthWithoutRecordsInBetweenHasNothingToCompare() {
        assertNull(months(refuel("2026-10-10"), refuel("2026-12-10")).first().change)
    }

    @Test
    fun januaryComparesWithDecember() {
        assertEquals(
            MonthlyChange(0, 0.0),
            months(refuel("2026-12-10"), refuel("2027-01-10")).first().change
        )
    }

    @Test
    fun kmStartsAtTheLastOdometerOfThePreviousMonth() {
        val result = months(
            refuel("2026-11-05", km = 10_000),
            refuel("2026-11-25", km = 10_400),
            refuel("2026-11-28", km = null),
            refuel("2026-12-10", km = 10_900),
            refuel("2026-12-20", km = 11_300)
        )

        assertEquals(listOf(900, 400), result.map { it.km })
    }

    @Test
    fun kmIsUnknownWithoutTwoOdometersOrWhenTheyDecrease() {
        assertNull(months(refuel("2026-12-10", km = 10_900)).single().km)
        assertNull(months(refuel("2026-12-10"), refuel("2026-12-20")).single().km)
        assertNull(months(refuel("2026-12-10", km = 10_900), refuel("2026-12-20", km = 1_100)).single().km)
        // Outubro não é o mês anterior: a distância cobriria novembro também.
        assertNull(months(refuel("2026-10-10", km = 1_000), refuel("2026-12-20", km = 5_000)).first().km)
    }

    @Test
    fun kmOfSeveralVehiclesIsAddedOnlyWhenAllAreKnown() {
        val car = arrayOf(refuel("2026-12-01", km = 10_000), refuel("2026-12-10", km = 10_400))
        val bike = arrayOf(
            refuel("2026-12-02", km = 500, vehicle = "moto"),
            refuel("2026-12-12", km = 700, vehicle = "moto")
        )

        assertEquals(600, months(*car, *bike).single().km)
        assertNull(months(*car, bike.first()).single().km)
        assertEquals(400, months(*car, bike.first(), vehicle = "carro").single().km)
    }

    @Test
    fun filterLeavesOnlyTheVehicle() {
        val result = months(refuel("2026-11-10"), refuel("2026-12-10", vehicle = "moto"), vehicle = "moto")

        assertEquals(listOf("moto"), result.single().refuels.map { it.vehicleId })
        assertNull(result.single().change)
    }
}
