package com.tanquecerto.app.domain.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OdometerCheckTest {
    private val early = refuel("2026-12-01", km = 10_000)
    private val late = refuel("2026-12-20", km = 10_900)
    private val withoutKm = refuel("2026-12-05")
    private val others = listOf(late, withoutKm, early)

    private fun conflict(km: Int, date: String) = OdometerCheck.conflict(km, noon(date), others)

    @Test
    fun growingOdometerIsFine() {
        assertNull(conflict(10_500, "2026-12-10"))
        assertNull(conflict(10_000, "2026-12-10"))
        assertNull(conflict(1, "2026-11-01"))
    }

    @Test
    fun belowAnEarlierRefuel() {
        assertEquals(OdometerConflict.BelowEarlier(early), conflict(9_999, "2026-12-10"))
        assertEquals(OdometerConflict.BelowEarlier(late), conflict(10_500, "2026-12-21"))
    }

    @Test
    fun aboveALaterRefuelWhenRegisteredOutOfOrder() {
        assertEquals(OdometerConflict.AboveLater(late), conflict(11_000, "2026-12-10"))
    }

    @Test
    fun sameInstantHasNoOrderToContradict() {
        assertNull(OdometerCheck.conflict(5, early.atMillis, listOf(early)))
    }
}
