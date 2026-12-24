package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import java.time.Duration
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PriceTrendTest {
    private val now = noon("2026-12-23")

    private fun comparison(
        atMillis: Long,
        price: Int,
        fuel: Fuel = Fuel.ETHANOL,
        source: ReadingSource = ReadingSource.TYPED
    ) = PriceComparison(
        id = "$atMillis $fuel $price",
        atMillis = atMillis,
        source = source,
        appPackage = "posto".takeIf { source == ReadingSource.SCREEN },
        prices = FuelPrices(mapOf(fuel to PricePerLiter(price))),
        best = null
    )

    private fun comparison(date: String, price: Int) = comparison(noon(date), price)

    /** Um por dia, terminando hoje. */
    private fun daily(vararg prices: Int) = prices.reversed().mapIndexed { daysAgo, price ->
        comparison(now - Duration.ofDays(daysAgo.toLong()).toMillis(), price)
    }

    private fun trend(comparisons: List<PriceComparison>, fuel: Fuel = Fuel.ETHANOL) =
        PriceTrend.of(fuel, comparisons, now, zone)

    private fun recent(comparisons: List<PriceComparison>) = trend(comparisons) as PriceTrend.Recent

    private fun point(date: String, price: Int) = PricePoint(noon(date), LocalDate.parse(date), PricePerLiter(price))

    /** O exemplo da imagem de referência e de `dados.md`. */
    @Test
    fun matchesTheReferenceExample() {
        val trend = recent(daily(4_290, 4_350, 4_450, 4_190, 4_240, 4_190, 4_090, 4_590, 4_090, 4_090))

        assertEquals(TrendAverage(PricePerLiter(4_276), PriceLevel.BELOW, differencePercent = 4), trend.average)
        assertEquals(point("2026-12-23", 4_090), trend.last)
        assertEquals(PricePerLiter(4_090), trend.lowest)
        assertEquals(PricePerLiter(4_590), trend.highest)
        assertEquals(10, trend.points.size)
    }

    @Test
    fun eachDayHasOnlyItsLastPrice() {
        val evening = noon("2026-12-22") + Duration.ofHours(9).toMillis()
        val trend = recent(
            listOf(
                comparison(evening, 4_300),
                comparison("2026-12-23", 4_200),
                comparison("2026-12-22", 4_900),
                comparison("2026-12-20", 4_100)
            )
        )

        assertEquals(
            listOf(
                point("2026-12-20", 4_100),
                PricePoint(evening, LocalDate.parse("2026-12-22"), PricePerLiter(4_300)),
                point("2026-12-23", 4_200)
            ),
            trend.points
        )
        // O 4,90 do mesmo dia foi substituído: não conta nem como maior.
        assertEquals(PricePerLiter(4_300), trend.highest)
    }

    @Test
    fun everySourceCountsAndTheCashbackIsNotDiscounted() {
        val withCashback = FuelPrices(
            mapOf(Fuel.ETHANOL to PricePerLiter(4_200)), mapOf(Fuel.ETHANOL to PricePerLiter(500))
        )
        val sources = ReadingSource.entries.mapIndexed { daysAgo, source ->
            comparison(now - Duration.ofDays(daysAgo.toLong()).toMillis(), 4_100, source = source)
                .copy(prices = withCashback)
        }

        assertEquals(List(3) { PricePerLiter(4_200) }, recent(sources).points.map { it.price })
    }

    @Test
    fun onlyTheChosenFuelCounts() {
        val gasoline = comparison(now, 6_190, Fuel.REGULAR)
        val ethanol = comparison("2026-12-20", 4_100)

        assertEquals(listOf(point("2026-12-20", 4_100)), recent(listOf(gasoline, ethanol)).points)
        assertEquals(PriceTrend.NoPrice, trend(listOf(gasoline, ethanol), Fuel.PREMIUM))
        assertEquals(PriceTrend.NoPrice, trend(emptyList()))
    }

    @Test
    fun windowIncludesTheNinetiethDayAndNothingBefore() {
        val limit = now - Duration.ofDays(90).toMillis()
        val inside = comparison(limit, 4_500)
        val outside = comparison(limit - Duration.ofDays(1).toMillis(), 9_000)
        val today = comparison(now, 4_100)

        assertEquals(listOf(4_500, 4_100), recent(listOf(outside, inside, today)).points.map { it.price.thousandths })
        assertEquals(PriceTrend.Recent::class, trend(listOf(inside))::class)
        assertEquals(PriceTrend.Outdated::class, trend(listOf(inside.copy(atMillis = limit - 1)))::class)
    }

    /** De um relógio adiantado ou de um backup editado: nunca venceria e ficaria como o último. */
    @Test
    fun priceFromTheFutureIsIgnoredAfterOneDay() {
        val today = comparison(now, 4_100)
        val limit = comparison(now + Duration.ofDays(1).toMillis(), 4_200)
        val beyond = comparison(limit.atMillis + 1, 9_000)

        assertEquals(listOf(4_100, 4_200), recent(listOf(beyond, limit, today)).points.map { it.price.thousandths })
        assertEquals(PricePerLiter(4_100), recent(listOf(beyond, today)).last.price)
        assertEquals(PriceTrend.NoPrice, trend(listOf(beyond)))
    }

    @Test
    fun onlyOldPricesShowTheLastOne() {
        val old = listOf(comparison("2026-08-01", 4_500), comparison("2026-08-10", 4_300))

        assertEquals(PriceTrend.Outdated(point("2026-08-10", 4_300)), trend(old.reversed()))
    }

    @Test
    fun averageNeedsFiveEarlierPoints() {
        assertNull(recent(daily(4_000, 4_000, 4_000, 4_000, 4_000)).average)
        assertEquals(
            TrendAverage(PricePerLiter(4_000), PriceLevel.AVERAGE, differencePercent = 0),
            recent(daily(4_000, 4_000, 4_000, 4_000, 4_000, 4_000)).average
        )
    }

    /** O último entra no menor e no maior, mas não na média com que é comparado. */
    @Test
    fun lastPriceStaysOutOfTheAverageOnly() {
        val cheapest = recent(daily(4_000, 4_000, 4_000, 4_000, 4_000, 3_000))
        val dearest = recent(daily(4_000, 4_000, 4_000, 4_000, 4_000, 5_000))

        assertEquals(TrendAverage(PricePerLiter(4_000), PriceLevel.BELOW, differencePercent = 25), cheapest.average)
        assertEquals(PricePerLiter(3_000), cheapest.lowest)
        assertEquals(TrendAverage(PricePerLiter(4_000), PriceLevel.ABOVE, differencePercent = 25), dearest.average)
        assertEquals(PricePerLiter(5_000), dearest.highest)
    }

    @Test
    fun upToTwoPercentIsAverage() {
        fun level(last: Int) = recent(daily(3_900, 4_100, 4_000, 3_950, 4_050, last)).average?.level

        assertEquals(PriceLevel.AVERAGE, level(3_920))
        assertEquals(PriceLevel.AVERAGE, level(4_080))
        assertEquals(PriceLevel.BELOW, level(3_919))
        assertEquals(PriceLevel.ABOVE, level(4_081))
    }

    @Test
    fun percentAndAverageRoundHalfUp() {
        fun average(last: Int) = recent(daily(4_000, 4_000, 4_000, 4_000, 4_000, last)).average

        // 2,475% e 2,5%, para os dois lados.
        assertEquals(2, average(4_099)?.differencePercent)
        assertEquals(3, average(4_100)?.differencePercent)
        assertEquals(2, average(3_901)?.differencePercent)
        assertEquals(3, average(3_900)?.differencePercent)
        // (20.000 + 4.003) / 6 = 4.000,5.
        assertEquals(PricePerLiter(4_001), recent(daily(4_003, 4_000, 4_000, 4_000, 4_000, 4_000, 4_000)).average?.price)
    }

    @Test
    fun trendWithoutPointsDoesNotExist() {
        assertThrows(IllegalArgumentException::class.java) { PriceTrend.Recent(emptyList(), average = null) }
    }
}
