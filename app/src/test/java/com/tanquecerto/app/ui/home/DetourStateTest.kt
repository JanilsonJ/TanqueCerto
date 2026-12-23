package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetourStateTest {
    private fun state(price: String = "", km: String = "", liters: String = "40") =
        detourState(DetourForm(price, km, liters), priceHere = PricePerLiter(6_000), kmPerLiter = 10.0)

    @Test
    fun waitsForEveryFieldWithoutComplainingOfTheEmptyOnes() {
        assertEquals(DetourState(emptySet(), result = null), state())
        assertEquals(DetourState(emptySet(), result = null), state(price = "5,80"))
        assertNull(state(price = "5,80", km = "4", liters = " ").result)
    }

    @Test
    fun comparesTheSavingWithTheFuelOfTheDetour() {
        val result = state(price = "5,80", km = "4").result!!

        // 40 L x 0,20 menos 4 km a 10 km/L pagos a 5,80.
        assertEquals(800L, result.savingsCents)
        assertEquals(232L, result.detourCents)
        assertTrue(result.isWorthIt)
    }

    @Test
    fun pointsOnlyWhatDoesNotServe() {
        val wrong = state(price = "58", km = "0", liters = "9000")

        assertEquals(DetourField.entries.toSet(), wrong.invalid)
        assertNull(wrong.result)
        assertEquals(setOf(DetourField.DISTANCE), state(price = "5,80", km = "muito").invalid)
    }
}
