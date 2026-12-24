package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.history.refuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelShareTest {

    /** O exemplo da imagem: R$ 307,16 de etanol e R$ 183,92 de gasolina comum. */
    @Test
    fun theExampleOfTheDesign() {
        assertEquals(listOf(63, 37), wholePercents(listOf(30_716, 18_392)))
    }

    @Test
    fun sharesGoFromTheHighestSpendingToTheLowest() {
        val shares = fuelShares(
            listOf(
                refuel("2026-12-01", fuel = Fuel.REGULAR, liters = 10.0),
                refuel("2026-12-05", fuel = Fuel.ETHANOL, liters = 20.0),
                refuel("2026-12-09", fuel = Fuel.ETHANOL, liters = 10.0)
            )
        )

        assertEquals(
            listOf(FuelShare(Fuel.ETHANOL, 18_000, 75), FuelShare(Fuel.REGULAR, 6_000, 25)),
            shares
        )
    }

    @Test
    fun cashbackLeavesTheSpending() {
        val shares = fuelShares(
            listOf(
                refuel("2026-12-01", fuel = Fuel.REGULAR, liters = 10.0, cashback = 1_000),
                refuel("2026-12-05", fuel = Fuel.ETHANOL, liters = 10.0, price = 5_000)
            )
        )

        assertEquals(listOf(5_000L, 5_000L), shares.map { it.netCents })
    }

    @Test
    fun oneFuelHasNothingToSplit() {
        assertEquals(emptyList<FuelShare>(), fuelShares(listOf(refuel("2026-12-01"), refuel("2026-12-05"))))
    }

    @Test
    fun percentsAlwaysAddUpTo100() {
        // Arredondados um a um: 33 + 33 + 33 e 17 × 6.
        assertEquals(listOf(34, 33, 33), wholePercents(listOf(1_000, 1_000, 1_000)))
        assertEquals(listOf(17, 17, 17, 17, 16, 16), wholePercents(List(6) { 1L }))
        assertEquals(listOf(99, 1), wholePercents(listOf(99_400, 600)))
        for (first in 1L..60L) for (second in 1L..60L) {
            assertEquals("$first e $second", 100, wholePercents(listOf(first, second, 7, 13)).sum())
        }
    }

    @Test
    fun theBarFollowsTheAmounts() {
        assertEquals(listOf(75f, 25f), splitWidths(listOf(300, 100), available = 102f, gap = 2f, minimum = 8f))
    }

    @Test
    fun aSmallShareStillAppearsAndTheBarKeepsItsWidth() {
        val widths = splitWidths(listOf(9_000, 990, 10), available = 304f, gap = 2f, minimum = 8f)

        assertEquals(8f, widths.last(), 0f)
        assertEquals(300f, widths.sum(), 0.01f)
        assertTrue(widths[0] > widths[1] && widths[1] > widths[2])
    }

    @Test
    fun withoutRoomTheSharesAreEqual() {
        assertEquals(listOf(5f, 5f), splitWidths(listOf(300, 100), available = 12f, gap = 2f, minimum = 8f))
        assertEquals(listOf(0f, 0f), splitWidths(listOf(300, 100), available = 0f, gap = 2f, minimum = 8f))
    }

    /**
     * Larguras da Figtree nos tamanhos da linha, em px de uma tela de 3 px por dp, arredondadas para
     * cima. A letra tem 28 dp e o vão até o nome, 10. O cartão tem 360 dp menos as margens de 16 e 18.
     */
    private val cardWidth = 876
    private val ethanol = ShareNeed(main = 263, percent = 86, value = 234)
    private val regular = ShareNeed(main = 475, percent = 86, value = 234)
    private val premium = ShareNeed(main = 509, percent = 86, value = 234)

    private fun columns(vararg rows: ShareNeed, available: Int = cardWidth) =
        shareColumns(available, rows.toList(), preferredGap = 36, minGap = 18)

    @Test
    fun everyFuelFitsOnOneLineIn360Dp() {
        assertEquals(List(2) { ShareColumns(234, gap = 36) }, columns(ethanol, regular))
        assertEquals(List(3) { ShareColumns(234, gap = 18) }, columns(premium, ethanol, regular))
    }

    /** R$ 1.888,88 tem 276 px: a linha longa só cabe com a coluna do próprio valor. */
    @Test
    fun alignmentGivesWayBeforeALineIsStacked() {
        val rows = columns(ethanol.copy(value = 276), premium)

        assertEquals(listOf(ShareColumns(276, gap = 18), ShareColumns(234, gap = 18)), rows)
    }

    @Test
    fun onlyTheLineThatCannotFitIsStacked() {
        assertEquals(
            listOf(ShareColumns(234, gap = 18), null),
            columns(ethanol, premium.copy(value = 276))
        )
    }
}
