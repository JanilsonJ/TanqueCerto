package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.history.MonthlySummary
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.refuel
import com.tanquecerto.app.domain.history.zone
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthChartTest {
    private val december = YearMonth.of(2026, 12)

    /** Um abastecimento de [liters] a R$ 6,00: cada litro são 600 centavos. */
    private fun month(month: String, liters: Double) = refuel("$month-10", liters = liters)

    private fun chart(vararg refuels: Refuel, current: YearMonth = december): MonthChart {
        val months = MonthlySummary.byMonth(refuels.toList(), zone)
        return monthChart(months, months.first().month, current)
    }

    @Test
    fun fourteenMonthsGoFromTheOldestToTheCurrent() {
        val months = (0L..13L).map { december.minusMonths(it) }

        val chart = chart(*months.map { month(it.toString(), 40.0) }.toTypedArray())

        assertEquals(14, chart.bars.size)
        assertEquals(YearMonth.of(2025, 11), chart.bars.first().month)
        assertEquals(december, chart.bars.last().month)
    }

    @Test
    fun aMonthWithoutRefuelsKeepsItsPlace() {
        val chart = chart(month("2026-09", 10.0), month("2026-12", 20.0))

        assertEquals(listOf(6_000L, null, null, 12_000L), chart.bars.map { it.netCents })
    }

    @Test
    fun theSeriesReachesTheCurrentMonthEvenWithoutRefuelsInIt() {
        val chart = chart(month("2026-10", 10.0))

        assertEquals(listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), december), chart.bars.map { it.month })
        assertEquals(YearMonth.of(2026, 10), chart.selected)
    }

    @Test
    fun aMonthAfterTheCurrentOneIsNotLost() {
        assertEquals(2, chart(month("2026-12", 10.0), month("2027-01", 10.0)).bars.size)
        assertEquals(1, chart(month("2027-01", 10.0)).bars.size)
    }

    @Test
    fun averageIgnoresTheCurrentMonthAndTheOnesWithoutRefuels() {
        val chart = chart(month("2026-08", 10.0), month("2026-10", 20.0), month("2026-12", 90.0))

        assertEquals(9_000L, chart.averageCents)
    }

    @Test
    fun averageCoversTheLastTwelveClosedMonths() {
        val chart = chart(
            month("2025-11", 90.0),
            month("2025-12", 10.0),
            month("2026-11", 20.0),
            month("2026-12", 90.0)
        )

        assertEquals("Novembro de 2025 é o décimo terceiro", 9_000L, chart.averageCents)
    }

    @Test
    fun averageNeedsTwoClosedMonths() {
        assertNull(chart(month("2026-12", 10.0)).averageCents)
        assertNull(chart(month("2026-11", 10.0), month("2026-12", 10.0)).averageCents)
        assertNull(chart(month("2024-10", 10.0), month("2024-11", 10.0)).averageCents)
    }

    @Test
    fun averageUsesWhatWasSpentWithoutTheCashback() {
        val chart = chart(
            refuel("2026-10-10", liters = 40.0, price = 6_000, cashback = 1_000),
            refuel("2026-11-10", liters = 40.0, price = 6_000)
        )

        assertEquals(22_000L, chart.averageCents)
    }

    @Test
    fun theScaleLeavesRoomAboveTheHighestMonth() {
        val chart = chart(month("2026-11", 40.0), month("2026-12", 20.0))

        assertEquals(1 / 1.15f, chart.tallest, 0.001f)
        assertEquals(chart.tallest / 2, chart.heightOf(12_000), 0.001f)
    }

    @Test
    fun upToSixColumnsShareTheWidth() {
        assertEquals(292, monthColumnWidth(available = 292, count = 1, minimum = 48))
        assertEquals(97, monthColumnWidth(available = 292, count = 3, minimum = 48))
        assertEquals(48, monthColumnWidth(available = 292, count = 6, minimum = 48))
        assertEquals(48, monthColumnWidth(available = 292, count = 14, minimum = 48))
    }

    /** Em 320 dp, ou com fonte grande, a coluna não encolhe: cabem menos e o resto rola. */
    @Test
    fun aColumnIsNeverNarrowerThanTheMinimum() {
        assertEquals(48, monthColumnWidth(available = 252, count = 6, minimum = 48))
        assertEquals(60, monthColumnWidth(available = 252, count = 14, minimum = 60))
    }

    @Test
    fun theScrollIsKeptFromTheEnd() {
        assertEquals("Abre no fim", 380, scrollFromEnd(0f, columnWidth = 48, range = 380))
        assertEquals("Vale em outra largura", 600, scrollFromEnd(2f, columnWidth = 100, range = 800))
        assertEquals("Com menos meses, começa no primeiro", 0, scrollFromEnd(8f, columnWidth = 48, range = 96))
        assertEquals("Sem o que rolar", 0, scrollFromEnd(3f, columnWidth = 48, range = 0))
    }

    @Test
    fun theOldestOfFourteenMonthsCanBeReached() {
        val width = monthColumnWidth(available = 292, count = 14, minimum = 48)
        val range = 14 * width - 292

        assertEquals(0, scrollToReveal(range, start = 0, end = width, viewport = 292))
    }

    @Test
    fun revealingScrollsOnlyWhatIsNeeded() {
        assertEquals("Já aparece", 100, scrollToReveal(100, start = 120, end = 168, viewport = 292))
        assertEquals("Cortado no começo", 96, scrollToReveal(100, start = 96, end = 144, viewport = 292))
        assertEquals("Cortado no fim", 140, scrollToReveal(100, start = 384, end = 432, viewport = 292))
        assertEquals("Maior que a tela", 400, scrollToReveal(0, start = 400, end = 800, viewport = 292))
    }
}
