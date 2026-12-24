package com.tanquecerto.app.ui.home

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.refuel
import com.tanquecerto.app.domain.withKmPerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStateTest {
    private val onix = Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44)

    private fun state(
        car: Vehicle? = onix,
        hasReading: Boolean = false,
        hasStoredPrices: Boolean = false,
        widget: WidgetStatus = WidgetStatus.ON,
        apps: List<String>? = listOf("Rede Avenida"),
        refuels: List<Refuel>? = null
    ) = homeState(HomeInput(car, hasReading, hasStoredPrices, widget, apps, refuels, dismissedReminder = null))

    private fun withCar(state: HomeState) = state.body as HomeBody.WithCar

    @Test
    fun withoutAVehicleTheHistoryIsOfferedOnlyWithSomethingToSee() {
        fun offered(hasReading: Boolean, hasStoredPrices: Boolean) =
            state(car = null, hasReading = hasReading, hasStoredPrices = hasStoredPrices).body

        assertEquals(HomeBody.FirstUse(offersHistory = false), offered(hasReading = false, hasStoredPrices = false))
        assertEquals(HomeBody.FirstUse(offersHistory = true), offered(hasReading = true, hasStoredPrices = false))
        // Um backup restaurado traz o histórico, mas não a última leitura.
        assertEquals(HomeBody.FirstUse(offersHistory = true), offered(hasReading = false, hasStoredPrices = true))
        assertEquals(HomeBody.FirstUse(offersHistory = true), offered(hasReading = true, hasStoredPrices = true))
    }

    @Test
    fun havingComparedChangesNothingWithACar() {
        assertEquals(state(), state(hasReading = true, hasStoredPrices = true))
    }

    @Test
    fun aCarShowsItsCutoff() {
        val body = withCar(state())

        assertEquals(9.3 / 13.3, (body.cutoff as CarCutoff.Known).ratio, 1e-9)
    }

    @Test
    fun aCarWithoutOneConsumptionSaysWhichIsMissing() {
        val body = withCar(state(car = onix.withKmPerLiter(FuelType.ETHANOL, null)))

        assertEquals(CarCutoff.Missing(setOf(FuelType.ETHANOL)), body.cutoff)
    }

    @Test
    fun aVehicleOfOneFuelShowsItsConsumption() {
        val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val body = withCar(state(car = hilux))

        assertEquals(CarCutoff.SingleFuel(FuelType.DIESEL, 10.0), body.cutoff)
    }

    @Test
    fun onlyAnEngineOfTwoFuelsComparesThem() {
        val cg = Vehicle("cg", "CG 160", EngineType.GASOLINE, Consumption.of(gasoline = 40.0))

        assertTrue(withCar(state()).comparesTypes)
        assertFalse(withCar(state(car = cg)).comparesTypes)
    }

    @Test
    fun theReminderWaitsForTheRefuels() {
        val reminded = onix.copy(gasolineReminderKm = 10_000)
        val due = listOf(refuel("2026-01-10", km = 20_000), refuel("2026-10-10", km = 30_000, fuel = Fuel.ETHANOL))

        assertEquals(10_000, withCar(state(car = reminded, refuels = due)).reminder?.kmSince)
        assertNull(withCar(state(car = reminded, refuels = null)).reminder)
    }

    @Test
    fun theWidgetCardFollowsTheRealServiceState() {
        assertEquals(WidgetCard.On(listOf("Rede Avenida")), state().widget)
        assertEquals(WidgetCard.On(null), state(apps = null).widget)
        assertEquals(WidgetCard.Off, state(widget = WidgetStatus.OFF).widget)
        assertEquals(WidgetCard.Blocked, state(widget = WidgetStatus.BLOCKED).widget)
        assertFalse(state(widget = WidgetStatus.BLOCKED).stalled)
        val stalled = state(widget = WidgetStatus.STALLED)
        assertEquals(WidgetCard.Hidden, stalled.widget)
        assertTrue(stalled.stalled)
    }

    @Test
    fun theWidgetCardDoesNotDependOnAVehicle() {
        WidgetStatus.entries.forEach { widget ->
            assertEquals(state(widget = widget).widget, state(car = null, widget = widget).widget)
        }
    }
}
