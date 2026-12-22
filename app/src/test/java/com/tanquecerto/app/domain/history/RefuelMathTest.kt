package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefuelMathTest {
    @Test
    fun litersGiveTheTotalRoundedToTheCent() {
        // 35,217 L × 5,799 = 204,223383.
        assertEquals(RefuelAmount(35_217, 20_422), RefuelMath.fromLiters(35_217, PricePerLiter(5_799)))
        // 1 L × 4,005 = 4,005: meio centavo sobe.
        assertEquals(401L, RefuelMath.totalCents(1_000, PricePerLiter(4_005)))
    }

    @Test
    fun totalGivesTheVolumeAndKeepsEveryCent() {
        // R$ 100,00 / 5,79 = 17,27115 L.
        assertEquals(RefuelAmount(17_271, 10_000), RefuelMath.fromTotal(10_000, PricePerLiter(5_790)))
        assertEquals(RefuelAmount(20_000, 10_000), RefuelMath.fromTotal(10_000, PricePerLiter(5_000)))
    }

    @Test
    fun whatIsCalculatedAlwaysMatches() {
        for (thousandths in 1_000..15_000 step 7) {
            val price = PricePerLiter(thousandths)
            for (typed in listOf(100L, 1_999L, 10_000L, 33_333L, 99_999L)) {
                val byTotal = RefuelMath.fromTotal(typed, price)
                val byLiters = RefuelMath.fromLiters(typed, price)

                assertTrue("$typed a $price", RefuelMath.matches(byTotal.milliliters, byTotal.totalCents, price))
                assertTrue("$typed a $price", RefuelMath.matches(byLiters.milliliters, byLiters.totalCents, price))
            }
        }
    }

    @Test
    fun mismatchBeyondRoundingIsRefused() {
        val price = PricePerLiter(5_000)

        assertTrue(RefuelMath.matches(20_000, 10_001, price))
        assertFalse(RefuelMath.matches(20_000, 10_002, price))
        assertFalse(RefuelMath.matches(20_000, 9_998, price))
    }
}
