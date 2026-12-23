package com.tanquecerto.app.ui.history

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.TrendAverage
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.home.dateText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceHistoryStateTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val flex = Vehicle("flex", "Onix", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3))
    private val motorcycle = Vehicle("moto", "CG 160", EngineType.GASOLINE, Consumption.of(gasoline = 35.0))
    private val diesel = Vehicle("diesel", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))

    private fun at(moment: String) = LocalDateTime.parse(moment).atZone(zone).toInstant().toEpochMilli()

    private fun comparison(
        moment: String,
        vararg prices: Pair<Fuel, Int>,
        source: ReadingSource = ReadingSource.TYPED,
        app: String? = null,
        best: Fuel? = null
    ) = PriceComparison(
        id = moment,
        atMillis = at(moment),
        source = source,
        appPackage = app,
        prices = FuelPrices(prices.associate { (fuel, price) -> fuel to PricePerLiter(price) }),
        best = best
    )

    private fun state(
        comparisons: List<PriceComparison>,
        vehicle: Vehicle? = flex,
        fuel: Fuel? = null,
        hasReadings: Boolean = false
    ) = priceHistoryState(
        PriceHistoryInput(
            comparisons = comparisons.sortedByDescending { it.atMillis },
            hasReadings = hasReadings,
            appNames = mapOf("br.rede" to "Rede Avenida"),
            vehicle = vehicle,
            fuel = fuel,
            nowMillis = at("2026-12-23T10:00"),
            zone = zone
        )
    )

    private fun prices(
        comparisons: List<PriceComparison>,
        vehicle: Vehicle? = flex,
        fuel: Fuel? = null
    ) = state(comparisons, vehicle, fuel) as PriceHistoryState.Prices

    /** O exemplo de `dados.md`, igual ao da imagem: nove dias e o preço de hoje. */
    private val example = listOf(
        "2026-10-07" to 4_290, "2026-10-18" to 4_350, "2026-10-30" to 4_450, "2026-11-07" to 4_190,
        "2026-11-17" to 4_240, "2026-11-26" to 4_190, "2026-12-04" to 4_090, "2026-12-13" to 4_590,
        "2026-12-21" to 4_090, "2026-12-23" to 4_090
    ).map { (day, price) -> comparison("${day}T08:42", Fuel.ETHANOL to price, Fuel.REGULAR to 6_190) }

    @Test
    fun showsTheReferenceExample() {
        val card = prices(example).card as FuelCard.Recent

        assertEquals(Fuel.ETHANOL, card.fuel)
        assertEquals(LastPrice(PricePerLiter(4_090), ReadingMoment.Today(LocalTime.of(8, 42))), card.last)
        assertEquals(TrendAverage(PricePerLiter(4_276), PriceLevel.BELOW, differencePercent = 4), card.average)
        assertEquals("R$\u00A04,28", card.average?.price?.reais?.let(Formatters::money))
        assertEquals("R$\u00A04,09", Formatters.price(card.lowest))
        assertEquals("R$\u00A04,59", Formatters.price(card.highest))
        assertEquals(listOf("4,00", "4,20", "4,40", "4,60"), card.chart?.axis?.map(Formatters::priceValue))
        assertEquals(listOf("out", "nov", "dez"), card.chart?.months?.map { Formatters.shortMonth(it.month) })
        assertEquals(card.average?.price, card.chart?.average)
        assertEquals(10, card.chart?.points?.size)
    }

    @Test
    fun selectorHasTheFuelsOfTheEngine() {
        val flexFuels = listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM)

        assertEquals(flexFuels, prices(example).fuels)
        assertEquals(flexFuels, prices(example, vehicle = null).fuels)
        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), prices(example, motorcycle).fuels)
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), prices(example, diesel).fuels)
    }

    @Test
    fun chosenFuelStaysWhileTheEngineAcceptsIt() {
        assertEquals(Fuel.REGULAR, prices(example, flex, Fuel.REGULAR).card.fuel)
        assertEquals(Fuel.REGULAR, prices(example, motorcycle, Fuel.REGULAR).card.fuel)
        assertEquals(Fuel.REGULAR, prices(example, motorcycle, Fuel.ETHANOL).card.fuel)
        assertEquals(Fuel.DIESEL, prices(example, diesel, Fuel.ETHANOL).card.fuel)
    }

    @Test
    fun fuelWithoutPriceKeepsTheWholeList() {
        val state = prices(example, fuel = Fuel.PREMIUM)

        assertEquals(FuelCard.NoPrice(Fuel.PREMIUM), state.card)
        assertEquals(example.size, state.comparisons.size)
    }

    @Test
    fun fewDaysHaveNoChartNorAverage() {
        val card = prices(
            listOf(
                comparison("2026-12-22T09:00", Fuel.ETHANOL to 4_300),
                comparison("2026-12-22T18:10", Fuel.ETHANOL to 4_100)
            )
        ).card as FuelCard.Recent

        assertNull(card.chart)
        assertNull(card.average)
        assertEquals(LastPrice(PricePerLiter(4_100), ReadingMoment.Yesterday(LocalTime.of(18, 10))), card.last)
    }

    /** Mais de 90 dias: o preço aparece com a data, e a lista continua mostrando tudo. */
    @Test
    fun oldPriceShowsOnlyItsDate() {
        val state = prices(listOf(comparison("2026-08-13T09:00", Fuel.ETHANOL to 4_300)))
        val moment = ReadingMoment.OnDate(LocalDate.of(2026, 8, 13), showYear = false)

        assertEquals(FuelCard.Outdated(Fuel.ETHANOL, LastPrice(PricePerLiter(4_300), moment)), state.card)
        assertEquals("13/08", dateText(moment))
        assertEquals(1, state.comparisons.size)
    }

    @Test
    fun rowsKeepTheOrderAndTheirDates() {
        val moments = prices(
            listOf("2025-12-13T09:00", "2026-12-13T09:00", "2026-12-22T18:10", "2026-12-23T08:42")
                .map { comparison(it, Fuel.ETHANOL to 4_100) }
        ).comparisons.map { it.moment }

        assertEquals(
            listOf(
                ReadingMoment.Today(LocalTime.of(8, 42)),
                ReadingMoment.Yesterday(LocalTime.of(18, 10)),
                ReadingMoment.OnDate(LocalDate.of(2026, 12, 13), showYear = false),
                ReadingMoment.OnDate(LocalDate.of(2025, 12, 13), showYear = true)
            ),
            moments
        )
        assertEquals("8h42", clockText((moments[0] as ReadingMoment.Today).time))
        assertEquals("18h10", clockText((moments[1] as ReadingMoment.Yesterday).time))
    }

    @Test
    fun rowMarksOnlyTheWinnerAndIgnoresTheChosenFuel() {
        val won = comparison(
            "2026-12-23T08:42", Fuel.PREMIUM to 6_390, Fuel.REGULAR to 6_190, Fuel.ETHANOL to 4_090, best = Fuel.ETHANOL
        )
        val tied = comparison("2026-12-21T08:42", Fuel.REGULAR to 6_190, Fuel.ETHANOL to 4_300)
        val rows = prices(listOf(won, tied), fuel = Fuel.REGULAR).comparisons

        assertEquals(
            listOf(
                RowPrice(Fuel.ETHANOL, PricePerLiter(4_090), best = true),
                RowPrice(Fuel.REGULAR, PricePerLiter(6_190), best = false),
                RowPrice(Fuel.PREMIUM, PricePerLiter(6_390), best = false)
            ),
            rows[0].prices
        )
        assertTrue(rows[1].prices.none { it.best })
    }

    @Test
    fun appNameIsOnlyForWhatWasReadFromTheScreen() {
        val price = Fuel.ETHANOL to 4_100
        val rows = prices(
            listOf(
                comparison("2026-12-23T09:00", price, source = ReadingSource.SCREEN, app = "br.rede"),
                comparison("2026-12-22T09:00", price, source = ReadingSource.SCREEN, app = "br.desinstalado"),
                comparison("2026-12-21T09:00", price, source = ReadingSource.TYPED, app = "br.rede"),
                comparison("2026-12-20T09:00", price, source = ReadingSource.SCREENSHOT)
            )
        ).comparisons

        assertEquals(listOf("Rede Avenida", null, null, null), rows.map { it.appName })
        assertEquals(
            listOf(ReadingSource.SCREEN, ReadingSource.SCREEN, ReadingSource.TYPED, ReadingSource.SCREENSHOT),
            rows.map { it.source }
        )
    }

    /** Quem veio da versão 3.0 tem leituras de preço sem nenhuma comparação, e precisa poder apagá-las. */
    @Test
    fun onlyAnEmptyDatabaseHasNothingToDelete() {
        assertEquals(PriceHistoryState.Empty(canDelete = false), state(emptyList()))
        assertEquals(PriceHistoryState.Empty(canDelete = true), state(emptyList(), hasReadings = true))
        assertTrue(state(example).canDelete)
    }

    @Test
    fun chartComesFirstAndTheListIsOneCard() {
        val state = prices(example)
        val items = state.items()
        val rows = items.filterIsInstance<HistoryItem.Comparison>()

        assertEquals(HistoryItem.Panel(state.fuels, state.card), items.first())
        assertEquals(HistoryItem.ListTitle, items[1])
        assertEquals(state.comparisons, rows.map { it.row })
        assertTrue(rows.first().first && rows.last().last)
        assertFalse(rows.drop(1).any { it.first } || rows.dropLast(1).any { it.last })
        assertEquals(HistoryItem.Footer, items.last())
    }
}
