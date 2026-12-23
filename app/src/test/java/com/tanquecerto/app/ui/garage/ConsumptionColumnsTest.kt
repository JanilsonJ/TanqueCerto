package com.tanquecerto.app.ui.garage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionColumnsTest {
    private val main = ColumnNeed(preferred = 120, minimum = 100)
    private val registered = ColumnNeed(preferred = 60, minimum = 50)
    private val measured = ColumnNeed(preferred = 80, minimum = 45)

    private fun columns(available: Int, measured: ColumnNeed? = this.measured) =
        consumptionColumns(available, main, registered, measured, gap = ColumnNeed(preferred = 12, minimum = 8))

    @Test
    fun everythingStaysInOneLineWhenThereIsRoom() {
        assertEquals(ConsumptionColumns(60, 80, 12), columns(284))
    }

    @Test
    fun theGapGivesWayBeforeTheTitleBreaks() {
        assertEquals(ConsumptionColumns(60, 80, 8), columns(283))
        assertEquals(ConsumptionColumns(60, 80, 8), columns(276))
    }

    @Test
    fun theTitleBreaksBeforeTheValues() {
        assertEquals(ConsumptionColumns(60, 80, 12), columns(275))
    }

    @Test
    fun valuesWrapBetweenWordsBeforeGivingUpTheColumns() {
        assertEquals(ConsumptionColumns(50, 45, 8), columns(255))
        assertEquals(ConsumptionColumns(50, 45, 8), columns(211))
        assertNull(columns(210))
    }

    @Test
    fun aMissingColumnTakesNeitherWidthNorGap() {
        assertEquals(ConsumptionColumns(60, 0, 12), columns(192, measured = null))
        assertEquals(ConsumptionColumns(50, 0, 8), columns(158, measured = null))
        assertNull(columns(157, measured = null))
    }
}
