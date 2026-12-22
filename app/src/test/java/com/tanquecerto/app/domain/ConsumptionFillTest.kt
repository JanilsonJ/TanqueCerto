package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionFillTest {
    private val filled = Consumption.of(ethanol = 9.3, gasoline = 13.3)
    private val fill = ConsumptionFill(filled, UsageProfile.ROAD)

    @Test
    fun untouchedValuesKeepTheUsage() {
        assertEquals(UsageProfile.ROAD, fill.usageFor(filled))
    }

    @Test
    fun correctingEitherValueByHandDropsTheUsage() {
        assertNull(fill.usageFor(Consumption.of(ethanol = 9.3, gasoline = 13.4)))
        assertNull(fill.usageFor(Consumption.of(ethanol = 9.4, gasoline = 13.3)))
    }

    @Test
    fun handTypedCarStaysWithoutUsage() {
        assertNull(fill.copy(usage = null).usageFor(filled))
    }
}
