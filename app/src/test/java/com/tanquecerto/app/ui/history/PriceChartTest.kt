package com.tanquecerto.app.ui.history

import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.PricePoint
import com.tanquecerto.app.domain.history.PriceTrend
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceChartTest {
    private fun axis(lowest: Int, highest: Int) =
        priceAxis(PricePerLiter(lowest), PricePerLiter(highest)).map { it.thousandths }

    private fun trend(vararg days: Pair<String, Int>) = PriceTrend.Recent(
        days.map { (date, price) -> PricePoint(atMillis = 1, LocalDate.parse(date), PricePerLiter(price)) },
        average = null
    )

    private fun chart(vararg days: Pair<String, Int>) = requireNotNull(priceChart(trend(*days)))

    /** 4,00, 4,20, 4,40 e 4,60, como na imagem de referência. */
    @Test
    fun axisOfTheReferenceExample() {
        assertEquals(listOf(4_000, 4_200, 4_400, 4_600), axis(4_090, 4_590))
    }

    @Test
    fun axisAlwaysHasThreeToFiveValuesThatContainThePrices() {
        for (lowest in 1_000..9_000 step 37) {
            for (difference in listOf(0, 1, 10, 49, 50, 51, 99, 199, 201, 499, 999, 1_501, 6_000)) {
                val values = axis(lowest, lowest + difference)
                val case = "$lowest + $difference: $values"
                assertTrue(case, values.size in 3..5)
                assertTrue(case, values.first() <= lowest && values.last() >= lowest + difference)
                assertEquals(case, 1, values.zipWithNext { a, b -> b - a }.distinct().size)
                assertTrue(case, values.all { it % 50 == 0 })
            }
        }
    }

    /** Sem um passo mínimo, um centavo atravessaria o gráfico inteiro. */
    @Test
    fun smallDifferencesStaySmall() {
        assertEquals(listOf(4_050, 4_100, 4_150), axis(4_090, 4_100))
        assertEquals(listOf(4_050, 4_100, 4_150), axis(4_100, 4_110))
        assertEquals(listOf(4_050, 4_100, 4_150), axis(4_090, 4_090))
        assertEquals(listOf(3_950, 4_000, 4_050), axis(4_010, 4_010))
    }

    @Test
    fun axisNeverGoesBelowZero() {
        assertEquals(listOf(0, 50, 100), axis(1, 1))
    }

    @Test
    fun pointsAreSpacedByDays() {
        val chart = chart("2026-10-01" to 4_200, "2026-10-11" to 4_400, "2026-11-10" to 4_000)

        assertEquals(listOf(0f, 0.25f, 1f), chart.points.map { it.position })
        assertEquals(listOf(4_200, 4_400, 4_000), chart.points.map { it.price.thousandths })
    }

    @Test
    fun heightFollowsTheAxis() {
        val chart = chart("2026-10-01" to 4_000, "2026-10-11" to 4_590)

        assertEquals(0f, chart.heightOf(PricePerLiter(4_000)), 0f)
        assertEquals(0.5f, chart.heightOf(PricePerLiter(4_300)), 0f)
        assertEquals(1f, chart.heightOf(PricePerLiter(4_600)), 0f)
    }

    @Test
    fun oneDayHasNoChart() {
        assertNull(priceChart(trend("2026-12-23" to 4_090)))
        assertEquals(listOf(0f, 1f), chart("2026-12-22" to 4_090, "2026-12-23" to 4_090).points.map { it.position })
    }

    /** O primeiro mês começa com o gráfico; um mês sem preço também aparece. */
    @Test
    fun monthsBeginOnTheirFirstDay() {
        val chart = chart("2026-11-21" to 4_200, "2027-01-10" to 4_300)

        assertEquals(
            listOf(
                ChartMonth(YearMonth.of(2026, 11), 0f),
                ChartMonth(YearMonth.of(2026, 12), 10f / 50),
                ChartMonth(YearMonth.of(2027, 1), 41f / 50)
            ),
            chart.months
        )
    }

    private fun labels(vararg starts: Float) =
        monthLabelStarts(starts.toList(), List(starts.size) { 30f }, available = 200f, gap = 10f)

    @Test
    fun monthNamesThatWouldTouchTheNextOneAreLeftOut() {
        assertEquals(listOf(0f, 80f, 160f), labels(0f, 80f, 160f))
        assertEquals(listOf(0f, 40f), labels(0f, 40f))
        assertEquals(listOf(null, 39f), labels(0f, 39f))
        // O do meio sai, e o primeiro volta a caber.
        assertEquals(listOf(0f, null, 60f), labels(0f, 30f, 60f))
    }

    @Test
    fun lastMonthNameStaysInsideTheChart() {
        assertEquals(listOf(0f, 170f), labels(0f, 195f))
        // Mais larga que o gráfico, só pode começar no canto.
        assertEquals(listOf(0f), monthLabelStarts(listOf(0f), listOf(300f), available = 200f, gap = 10f))
    }
}
