package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionFillTest {
    private val fill = ConsumptionFill(gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3, usage = UsageProfile.ROAD)

    @Test
    fun untouchedValuesKeepTheUsage() {
        assertEquals(UsageProfile.ROAD, fill.usageFor(13.3, 9.3))
    }

    @Test
    fun correctingEitherValueByHandDropsTheUsage() {
        assertNull(fill.usageFor(13.4, 9.3))
        assertNull(fill.usageFor(13.3, 9.4))
    }

    @Test
    fun handTypedCarStaysWithoutUsage() {
        assertNull(fill.copy(usage = null).usageFor(13.3, 9.3))
    }
}
