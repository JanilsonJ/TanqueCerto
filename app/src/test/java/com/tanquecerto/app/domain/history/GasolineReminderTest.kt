package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.history.GasolineReminder.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GasolineReminderTest {
    private fun remind(vararg refuels: Refuel) = GasolineReminder.of(refuels.toList(), intervalKm = 10_000)

    private fun ethanol(date: String, km: Int?) = refuel(date, km = km, fuel = Fuel.ETHANOL)

    @Test
    fun countsFromTheLastFullGasolineTankToTheLastOdometer() {
        val result = remind(
            ethanol("2026-12-20", km = 24_000),
            refuel("2026-08-01", km = 5_000),
            refuel("2026-10-01", km = 16_000, fuel = Fuel.PREMIUM),
            ethanol("2026-12-21", km = null)
        )

        assertEquals(GasolineReminder.Known(kmSince = 8_000, intervalKm = 10_000), result)
    }

    @Test
    fun isDueWhenTheIntervalIsReached() {
        val before = GasolineReminder.Known(kmSince = 9_999, intervalKm = 10_000)
        val reached = GasolineReminder.Known(kmSince = 10_000, intervalKm = 10_000)
        val passed = GasolineReminder.Known(kmSince = 12_000, intervalKm = 10_000)

        assertFalse(before.isDue)
        assertEquals(1, before.remainingKm)
        assertTrue(reached.isDue)
        assertTrue(passed.isDue)
        assertEquals(0, passed.remainingKm)
    }

    @Test
    fun justRefueledWithGasolineIsZero() {
        assertEquals(
            GasolineReminder.Known(0, 10_000),
            remind(ethanol("2026-10-01", km = 1_000), refuel("2026-12-01", km = 9_000))
        )
    }

    @Test
    fun partialGasolineIsNotATank() {
        val result = remind(
            ethanol("2026-10-01", km = 1_000),
            refuel("2026-12-01", liters = 10.0, km = 9_000, full = false)
        )

        assertEquals(GasolineReminder.Unknown(Reason.NO_FULL_GASOLINE_TANK), result)
        assertEquals(GasolineReminder.Unknown(Reason.NO_FULL_GASOLINE_TANK), remind())
    }

    @Test
    fun lastGasolineWithoutKmIsNotReplacedByAnOlderOne() {
        val result = remind(
            refuel("2026-08-01", km = 5_000),
            refuel("2026-10-01", km = null),
            ethanol("2026-12-20", km = 24_000)
        )

        assertEquals(GasolineReminder.Unknown(Reason.GASOLINE_WITHOUT_ODOMETER), result)
    }

    @Test
    fun wrongOdometerIsUnknown() {
        val result = remind(
            refuel("2026-08-01", km = 5_000),
            ethanol("2026-10-01", km = 60_000),
            ethanol("2026-12-20", km = 7_000)
        )

        assertEquals(GasolineReminder.Unknown(Reason.ODOMETER_NOT_GROWING), result)
    }

    @Test
    fun refusesMoreThanOneVehicle() {
        assertThrows(IllegalArgumentException::class.java) {
            remind(refuel("2026-12-01"), refuel("2026-12-02", vehicle = "outro"))
        }
    }
}
