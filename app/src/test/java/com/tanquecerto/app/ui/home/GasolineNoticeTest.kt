package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ReminderDismissal
import com.tanquecerto.app.domain.history.refuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GasolineNoticeTest {
    private val car = Vehicle("carro", "Onix", EngineType.FLEX, Consumption(), gasolineReminderKm = 10_000)
    private val gasoline = refuel("2026-01-10", km = 20_000, id = "gasolina")
    private val ethanol = refuel("2026-10-10", km = 30_500, fuel = Fuel.ETHANOL, id = "etanol")

    @Test
    fun appearsOnlyWhenTheIntervalIsOver() {
        assertEquals(
            GasolineNotice(10_500, 10_000, ReminderDismissal("etanol", 10_000)),
            gasolineNotice(car, listOf(ethanol, gasoline), dismissed = null)
        )
        assertNull(gasolineNotice(car, listOf(gasoline, ethanol.copy(odometerKm = 29_999)), dismissed = null))
        assertNull(gasolineNotice(car.copy(gasolineReminderKm = null), listOf(gasoline, ethanol), dismissed = null))
    }

    @Test
    fun whatCannotBeCountedIsNotAnAlarm() {
        assertNull(gasolineNotice(car, emptyList(), dismissed = null))
        assertNull(gasolineNotice(car, listOf(ethanol), dismissed = null))
        assertNull(gasolineNotice(car, listOf(gasoline.copy(odometerKm = null), ethanol), dismissed = null))
    }

    @Test
    fun staysDismissedUntilAnotherRefuelOrInterval() {
        val refuels = listOf(gasoline, ethanol)
        val dismissed = gasolineNotice(car, refuels, dismissed = null)?.dismissal
        val next = refuel("2026-10-20", km = 30_900, fuel = Fuel.ETHANOL, id = "outro")

        assertNull(gasolineNotice(car, refuels, dismissed))
        assertNotNull(gasolineNotice(car, refuels + next, dismissed))
        assertNotNull(gasolineNotice(car.copy(gasolineReminderKm = 8_000), refuels, dismissed))
    }
}
