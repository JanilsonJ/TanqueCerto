package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CostSplitTest {
    @Test
    fun exactDivisionHasNobodyPayingMore() {
        assertEquals(CostSplit(4, 3000, 0), CostSplit.of(12_000, people = 4, driverPays = true))
    }

    @Test
    fun driverWhoDoesNotPayLeavesTheTotalToTheOthers() {
        assertEquals(CostSplit(3, 4940, 0), CostSplit.of(14_820, people = 4, driverPays = false))
    }

    @Test
    fun leftoverCentsGoToTheFirstPayersAndTheSumMatches() {
        for (people in 2..20) {
            for (driverPays in listOf(true, false)) {
                val split = CostSplit.of(14_821, people, driverPays)
                val sum = split.higherPayers * split.higherCents + split.basePayers * split.baseCents
                assertEquals(14_821, sum)
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun onePersonIsNotADivision() {
        CostSplit.of(100, people = 1, driverPays = false)
    }
}
