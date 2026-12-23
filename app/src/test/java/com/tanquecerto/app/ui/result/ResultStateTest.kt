package com.tanquecerto.app.ui.result

import com.tanquecerto.app.data.LastReading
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
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.withKmPerLiter
import com.tanquecerto.app.ui.home.ReadingMoment
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultStateTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = millis(2026, 12, 22, 9, 0)
    private val onix = Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44)
    private val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))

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
        reading: LastReading?,
        car: Vehicle? = onix,
        appName: String? = "Rede Avenida",
        pastPrices: List<PriceReading>? = null,
        comparisons: List<PriceComparison>? = null
    ) = resultState(ResultInput(car, reading, appName, pastPrices, comparisons, now, zone))

    private fun comparing(
        reading: LastReading,
        car: Vehicle? = onix,
        appName: String? = "Rede Avenida",
        pastPrices: List<PriceReading>? = null,
        comparisons: List<PriceComparison>? = null
    ) = state(reading, car, appName, pastPrices, comparisons) as ResultState.Comparing

    @Test
    fun withoutPricesThereIsNothingToCompare() {
        assertEquals(ResultState.Empty, state(reading = null))
        assertEquals(ResultState.Empty, state(reading = null, car = null))
        assertEquals(ResultState.Empty, state(reading()))
    }

    @Test
    fun withoutCarAReadingBecomesTheEstimate() {
        val state = comparing(example(), car = null)

        assertEquals(FuelType.ETHANOL, (state.comparison as Comparison.Estimate).likely)
        assertEquals(NextStep.REGISTER_CAR, state.nextStep)
        assertNull(state.carId)
    }

    @Test
    fun aVehicleOfOneFuelShowsItsCost() {
        val everything = reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190, Fuel.DIESEL_S10 to 6000)
        val state = comparing(everything, car = hilux)

        assertEquals(listOf(Fuel.DIESEL_S10), (state.comparison as Comparison.SingleFuel).ranking.map { it.fuel })
        assertEquals(setOf(Fuel.DIESEL_S10), state.prices.byFuel.keys)
        assertEquals(NextStep.REFUEL, state.nextStep)
    }

    @Test
    fun aReadingOfOtherEnginesLeavesNoUsefulPrice() {
        val state = comparing(reading(Fuel.DIESEL to 5990))

        assertEquals(Comparison.MissingPrice(FuelType.ETHANOL, FuelPrices()), state.comparison)
        assertTrue(state.prices.isEmpty)
        assertEquals(NextStep.COMPLETE_PRICES, state.nextStep)
    }

    @Test
    fun comparingCarriesTheTypedResult() {
        val state = comparing(example())
        val winner = state.comparison as Comparison.Winner

        assertEquals(Fuel.ETHANOL, winner.ranking.first().fuel)
        assertEquals(10.49, winner.savingsPerTank, 0.005)
        assertEquals("onix", state.carId)
        assertEquals(NextStep.REFUEL, state.nextStep)
    }

    @Test
    fun tieMissingPriceAndMissingConsumptionAreTheirOwnResults() {
        val tie = comparing(reading(Fuel.ETHANOL to 4330, Fuel.REGULAR to 6190))
        assertTrue(tie.comparison is Comparison.Tie)
        assertEquals(NextStep.REFUEL, tie.nextStep)

        val alone = comparing(reading(Fuel.ETHANOL to 4090))
        assertEquals(FuelType.GASOLINE, (alone.comparison as Comparison.MissingPrice).missing)
        assertEquals(NextStep.COMPLETE_PRICES, alone.nextStep)

        val noConsumption = comparing(example(), car = onix.withKmPerLiter(FuelType.GASOLINE, null))
        assertEquals(Comparison.MissingConsumption(FuelType.GASOLINE), noConsumption.comparison)
        assertEquals(NextStep.FILL_CONSUMPTION, noConsumption.nextStep)
    }

    private fun past(fuel: Fuel, vararg prices: Int) = prices.mapIndexed { index, price ->
        PriceReading("br.rede", fuel, PricePerLiter(price), millis(2026, 12, 1 + index, 9, 0))
    }

    private fun level(reading: LastReading, past: List<PriceReading>?, car: Vehicle? = onix) =
        comparing(reading, car = car, pastPrices = past).level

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
    fun theOriginNamesTheAppOnlyForPricesReadFromTheScreen() {
        val read = comparing(example()).origin
        assertEquals("Rede Avenida", read.appName)
        assertEquals(ReadingMoment.Today(LocalTime.of(8, 42)), read.moment)
        assertNull(comparing(example(), appName = null).origin.appName)

        val typed = comparing(example(ReadingSource.TYPED)).origin
        assertEquals(ReadingSource.TYPED, typed.source)
        assertNull(typed.appName)
    }

    /** O que o histórico guardou desta leitura. */
    private fun saved(reading: LastReading, car: Vehicle? = onix) = requireNotNull(
        PriceComparison.of("saved", reading.readAtMillis, reading.source, reading.appPackage, reading.prices, car)
    )

    private fun inHistory(reading: LastReading, vararg comparisons: PriceComparison, car: Vehicle? = onix) =
        comparing(reading, car = car, comparisons = comparisons.toList()).inHistory

    @Test
    fun aComparisonIsInTheHistoryWhenItsReadingIsThere() {
        val older = saved(reading(Fuel.ETHANOL to 4190, Fuel.REGULAR to 6190, at = millis(2026, 12, 20, 9, 0)))

        assertEquals(true, inHistory(example(), older, saved(example())))
        assertEquals(true, inHistory(example(ReadingSource.TYPED), saved(example(ReadingSource.TYPED))))
        assertEquals(true, inHistory(example(), saved(example(), car = null), car = null))
        assertEquals(false, inHistory(example()))
        assertEquals(false, inHistory(example(), older))
    }

    @Test
    fun anotherTimeSourceAppOrPriceIsAnotherComparison() {
        val shown = example()

        assertEquals(false, inHistory(shown, saved(shown.copy(readAtMillis = shown.readAtMillis + 1))))
        assertEquals(false, inHistory(shown, saved(shown.copy(source = ReadingSource.TYPED))))
        assertEquals(false, inHistory(shown, saved(shown.copy(appPackage = "br.outra"))))
        assertEquals(
            false,
            inHistory(shown, saved(reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190, Fuel.PREMIUM to 6400)))
        )
    }

    @Test
    fun theCashbackIsNotAnotherComparison() {
        val shown = example()
        val withCashback = shown.copy(
            prices = shown.prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(100)))
        )

        assertEquals(true, inHistory(withCashback, saved(shown)))
    }

    @Test
    fun withAnotherEngineTheSavedComparisonIsNotTheOneShown() {
        val everything = reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190, Fuel.DIESEL_S10 to 6000)

        assertEquals(true, inHistory(everything, saved(everything)))
        assertEquals(false, inHistory(everything, saved(everything), car = hilux))
    }

    @Test
    fun nothingIsClaimedAboutTheHistoryUntilItIsLoaded() {
        assertNull(comparing(example(), comparisons = null).inHistory)
    }

    @Test
    fun aReadingTheHistoryRefusesIsNotInIt() {
        val withoutApp = example().copy(appPackage = null)

        assertEquals(false, inHistory(withoutApp, saved(example())))
        assertEquals(false, inHistory(reading(Fuel.DIESEL to 5990), saved(example())))
    }
}
