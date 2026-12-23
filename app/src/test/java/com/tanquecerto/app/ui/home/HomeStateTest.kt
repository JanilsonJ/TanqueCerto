package com.tanquecerto.app.ui.home

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.refuel
import com.tanquecerto.app.domain.withKmPerLiter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStateTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = millis(2026, 12, 22, 9, 0)
    private val onix = Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44)

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun reading(
        vararg prices: Pair<Fuel, Int>,
        source: ReadingSource = ReadingSource.SCREEN,
        at: Long = millis(2026, 12, 22, 8, 42)
    ) = LastReading(
        FuelPrices(prices.associate { it.first to PricePerLiter(it.second) }),
        at,
        "br.rede".takeIf { source == ReadingSource.SCREEN },
        source
    )

    private fun example(source: ReadingSource = ReadingSource.SCREEN) =
        reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190, Fuel.PREMIUM to 6390, source = source)

    private fun state(
        car: Vehicle? = onix,
        reading: LastReading? = null,
        widget: WidgetStatus = WidgetStatus.ON,
        apps: List<String>? = listOf("Rede Avenida"),
        appName: String? = "Rede Avenida",
        pastPrices: List<PriceReading>? = null,
        refuels: List<Refuel>? = null
    ) = homeState(
        HomeInput(car, reading, widget, apps, appName, pastPrices, refuels, dismissedReminder = null, now, zone)
    )

    @Test
    fun firstUseShowsTheStepsAndNothingElse() {
        val state = state(car = null, widget = WidgetStatus.OFF)

        assertEquals(HomeBody.FirstUse(widgetOn = false), state.body)
        assertEquals(WidgetCard.Hidden, state.widget)
        assertNull(state.car)
        assertNull(state.origin)
        assertFalse(state.stalled)
    }

    @Test
    fun firstUseMarksTheWidgetStepOnlyWhenTheServiceRuns() {
        assertEquals(HomeBody.FirstUse(widgetOn = true), state(car = null).body)

        val stalled = state(car = null, widget = WidgetStatus.STALLED)
        assertEquals(HomeBody.FirstUse(widgetOn = false), stalled.body)
        assertTrue(stalled.stalled)
    }

    @Test
    fun withoutCarAReadingBecomesTheEstimate() {
        val state = state(car = null, reading = example(), widget = WidgetStatus.OFF)

        val comparison = (state.body as HomeBody.Comparing).comparison as Comparison.Estimate
        assertEquals(FuelType.ETHANOL, comparison.likely)
        assertEquals(WidgetCard.Off, state.widget)
    }

    @Test
    fun aCarWithoutReadingShowsItsCutoff() {
        val body = state().body as HomeBody.NoReading

        assertEquals(9.3 / 13.3, (body.cutoff as CarCutoff.Known).ratio, 1e-9)
    }

    @Test
    fun aCarWithoutOneConsumptionSaysWhichIsMissing() {
        val body = state(car = onix.withKmPerLiter(FuelType.ETHANOL, null)).body as HomeBody.NoReading

        assertEquals(CarCutoff.Missing(setOf(FuelType.ETHANOL)), body.cutoff)
    }

    @Test
    fun aVehicleOfOneFuelShowsItsConsumptionAndCost() {
        val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val empty = state(car = hilux).body as HomeBody.NoReading
        assertEquals(CarCutoff.SingleFuel(FuelType.DIESEL, 10.0), empty.cutoff)

        val everything = reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190, Fuel.DIESEL_S10 to 6000)
        val body = state(car = hilux, reading = everything).body as HomeBody.Comparing
        assertEquals(listOf(Fuel.DIESEL_S10), (body.comparison as Comparison.SingleFuel).ranking.map { it.fuel })
        assertEquals(setOf(Fuel.DIESEL_S10), body.prices.byFuel.keys)
    }

    @Test
    fun aReadingOfOtherEnginesLeavesNoUsefulPrice() {
        val body = state(reading = reading(Fuel.DIESEL to 5990)).body as HomeBody.Comparing

        assertEquals(Comparison.MissingPrice(FuelType.ETHANOL, FuelPrices()), body.comparison)
        assertTrue(body.prices.isEmpty)
    }

    @Test
    fun comparingCarriesTheTypedResult() {
        val winner = (state(reading = example()).body as HomeBody.Comparing).comparison as Comparison.Winner

        assertEquals(Fuel.ETHANOL, winner.ranking.first().fuel)
        assertEquals(10.49, winner.savingsPerTank, 0.005)
    }

    @Test
    fun tieSingleFuelTypeAndMissingConsumptionAreTheirOwnBodies() {
        val tie = reading(Fuel.ETHANOL to 4330, Fuel.REGULAR to 6190)
        assertTrue((state(reading = tie).body as HomeBody.Comparing).comparison is Comparison.Tie)

        val alone = reading(Fuel.ETHANOL to 4090)
        val missing = (state(reading = alone).body as HomeBody.Comparing).comparison as Comparison.MissingPrice
        assertEquals(FuelType.GASOLINE, missing.missing)

        val noConsumption = state(car = onix.withKmPerLiter(FuelType.GASOLINE, null), reading = example())
        assertEquals(
            Comparison.MissingConsumption(FuelType.GASOLINE),
            (noConsumption.body as HomeBody.Comparing).comparison
        )
    }

    private fun past(fuel: Fuel, vararg prices: Int) = prices.mapIndexed { index, price ->
        PriceReading("br.rede", fuel, PricePerLiter(price), millis(2026, 12, 1 + index, 9, 0))
    }

    private fun level(reading: LastReading, past: List<PriceReading>?, car: Vehicle? = onix) =
        (state(car = car, reading = reading, pastPrices = past).body as HomeBody.Comparing).level

    @Test
    fun theRecommendedFuelIsComparedWithTheAverageOfItsApp() {
        val ethanol = past(Fuel.ETHANOL, 4_400, 4_400, 4_500, 4_600, 4_600)

        assertEquals(PriceAssessment.Known(PriceLevel.BELOW, PricePerLiter(4_500), 5), level(example(), ethanol))
        assertEquals(PriceAssessment.NotEnoughData(0, 0), level(example(), past(Fuel.REGULAR, 6_000)))
        assertNull(level(example(), past = null))
    }

    @Test
    fun thePriceIsOnlyJudgedWhenItWasReadAndOneFuelIsRecommended() {
        val ethanol = past(Fuel.ETHANOL, 4_400, 4_400, 4_500, 4_600, 4_600)

        assertNull(level(example(ReadingSource.TYPED), ethanol))
        assertNull(level(example(ReadingSource.SCREENSHOT), ethanol))
        assertNull(level(reading(Fuel.ETHANOL to 4330, Fuel.REGULAR to 6190), ethanol))
        assertNull(level(example(), ethanol, car = null))
        assertNull(level(reading(Fuel.ETHANOL to 4090), ethanol))
    }

    @Test
    fun theReminderDoesNotDependOnPrices() {
        val reminded = onix.copy(gasolineReminderKm = 10_000)
        val due = listOf(refuel("2026-01-10", km = 20_000), refuel("2026-10-10", km = 30_000, fuel = Fuel.ETHANOL))

        assertEquals(10_000, state(car = reminded, refuels = due).reminder?.kmSince)
        assertNull(state(car = reminded, refuels = null).reminder)
        assertNull(state(car = null, refuels = due).reminder)
    }

    @Test
    fun theWidgetCardFollowsTheRealServiceState() {
        assertEquals(WidgetCard.On(listOf("Rede Avenida")), state().widget)
        assertEquals(WidgetCard.On(null), state(apps = null).widget)
        assertEquals(WidgetCard.Off, state(widget = WidgetStatus.OFF).widget)
        val stalled = state(widget = WidgetStatus.STALLED)
        assertEquals(WidgetCard.Hidden, stalled.widget)
        assertTrue(stalled.stalled)
    }

    @Test
    fun theOriginNamesTheAppOnlyForPricesReadFromTheScreen() {
        assertEquals("Rede Avenida", state(reading = example()).origin?.appName)
        assertNull(state(reading = example(), appName = null).origin?.appName)

        val typed = state(reading = example(ReadingSource.TYPED)).origin!!
        assertEquals(ReadingSource.TYPED, typed.source)
        assertNull(typed.appName)
    }

    @Test
    fun theDateIsRelativeUntilYesterday() {
        fun moment(at: Long) = readingMoment(at, now, zone)

        assertEquals(ReadingMoment.Today(LocalTime.of(8, 42)), moment(millis(2026, 12, 22, 8, 42)))
        assertEquals(ReadingMoment.Yesterday(LocalTime.of(18, 10)), moment(millis(2026, 12, 21, 18, 10)))
        // Menos de 24 horas atrás, mas já é outro dia.
        assertEquals(ReadingMoment.Yesterday(LocalTime.of(23, 59)), moment(millis(2026, 12, 21, 23, 59)))
        assertEquals(
            ReadingMoment.OnDate(LocalDate.of(2026, 12, 20), showYear = false),
            moment(millis(2026, 12, 20, 9, 0))
        )
        assertEquals(
            ReadingMoment.OnDate(LocalDate.of(2025, 12, 20), showYear = true),
            moment(millis(2025, 12, 20, 9, 0))
        )
    }

    @Test
    fun formatsClockAndDate() {
        assertEquals("8h42", clockText(LocalTime.of(8, 42)))
        assertEquals("18h05", clockText(LocalTime.of(18, 5)))
        assertEquals("0h00", clockText(LocalTime.MIDNIGHT))
        assertEquals("05/01", dateText(ReadingMoment.OnDate(LocalDate.of(2026, 1, 5), showYear = false)))
        assertEquals("20/12/2025", dateText(ReadingMoment.OnDate(LocalDate.of(2025, 12, 20), showYear = true)))
    }
}
