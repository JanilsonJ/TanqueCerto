package com.tanquecerto.app.domain.history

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
    fun addsSpendingCashbackAndLiters() {
        val summary = months(
            refuel("2026-12-01", liters = 40.0, price = 6_000, cashback = 250),
            refuel("2026-12-20", liters = 10.0, price = 6_500)
        ).single()

        assertEquals(30_500L, summary.totalCents)
        assertEquals(1_000L, summary.cashbackCents)
        assertEquals(29_500L, summary.netCents)
        assertEquals(50_000L, summary.milliliters)
    }

    @Test
    fun comparesNetSpendingWithThePreviousMonth() {
        val result = months(
            refuel("2026-11-10", liters = 40.0, price = 5_250, cashback = 250),
            refuel("2026-12-10", liters = 50.0, price = 5_000)
        )

        assertEquals(5_000L, result.first().changeCents)
        assertNull(result.last().changeCents)
    }

    @Test
    fun monthWithoutRecordsInBetweenHasNothingToCompare() {
        assertNull(months(refuel("2026-10-10"), refuel("2026-12-10")).first().changeCents)
    }

    @Test
    fun januaryComparesWithDecember() {
        assertEquals(0L, months(refuel("2026-12-10"), refuel("2027-01-10")).first().changeCents)
    }

    @Test
    fun filterLeavesOnlyTheVehicle() {
        val result = months(refuel("2026-11-10"), refuel("2026-12-10", vehicle = "moto"), vehicle = "moto")

        assertEquals(listOf("moto"), result.single().refuels.map { it.vehicleId })
        assertNull(result.single().changeCents)
    }
}
