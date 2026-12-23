package com.tanquecerto.app.data.history

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryMappingTest {
    private val complete = Refuel(
        id = "id",
        vehicleId = "carro",
        atMillis = 1_766_400_000_000L,
        fuel = Fuel.ETHANOL,
        price = PricePerLiter(4_199),
        cashback = PricePerLiter(200),
        milliliters = 35_217,
        totalCents = 14_788,
        odometerKm = 45_300,
        fullTank = true,
        missedPrevious = true,
        compared = ComparedFuel(Fuel.REGULAR, PricePerLiter(6_190), 1.43)
    )
    private val minimal = complete.copy(
        cashback = null, odometerKm = null, fullTank = false, missedPrevious = false, compared = null
    )
    private val reading = PriceReading("com.exemplo.posto", Fuel.PREMIUM, PricePerLiter(6_399), 1_766_400_000_000L)
    private val comparison = PriceComparison(
        id = "id",
        atMillis = 1_766_400_000_000L,
        source = ReadingSource.SCREEN,
        appPackage = "com.exemplo.posto",
        prices = FuelPrices(
            mapOf(Fuel.ETHANOL to PricePerLiter(4_199), Fuel.REGULAR to PricePerLiter(6_190)),
            mapOf(Fuel.ETHANOL to PricePerLiter(200))
        ),
        best = Fuel.ETHANOL
    )

    @Test
    fun refuelRoundTrips() {
        assertEquals(complete, complete.toEntity().toDomain())
        assertEquals(minimal, minimal.toEntity().toDomain())
    }

    @Test
    fun priceReadingRoundTrips() {
        assertEquals(reading, reading.toEntity(ZoneOffset.UTC).toDomain())
    }

    @Test
    fun storedFuelNamesNeverChange() {
        // Mudar um destes textos esconde o histórico já gravado.
        assertEquals("ETHANOL", complete.toEntity().fuel)
        assertEquals("REGULAR", complete.toEntity().comparedFuel)
        assertEquals("PREMIUM", reading.toEntity(ZoneOffset.UTC).fuel)
        assertEquals("ETHANOL", comparison.toEntity().comparison.bestFuel)
        assertEquals(listOf("ETHANOL", "REGULAR"), comparison.toEntity().prices.map { it.fuel })
    }

    @Test
    fun storedSourceNamesNeverChange() {
        // Mudar um destes textos esconde as comparações já gravadas.
        assertEquals(
            listOf("SCREEN", "TYPED", "SCREENSHOT"),
            listOf(ReadingSource.SCREEN, ReadingSource.TYPED, ReadingSource.SCREENSHOT)
                .map { comparison.copy(source = it).toEntity().comparison.source }
        )
    }

    @Test
    fun readingDayIsTheOneInTheZone() {
        val lateEvening = reading.copy(atMillis = Instant.parse("2026-12-02T01:00:00Z").toEpochMilli())

        assertEquals(
            LocalDate.of(2026, 12, 1).toEpochDay(),
            lateEvening.toEntity(ZoneId.of("America/Sao_Paulo")).epochDay
        )
        assertEquals(LocalDate.of(2026, 12, 2).toEpochDay(), lateEvening.toEntity(ZoneOffset.UTC).epochDay)
    }

    @Test
    fun unknownOrIncoherentRefuelIsNull() {
        val valid = complete.toEntity()
        val invalid = listOf(
            valid.copy(fuel = "HIDROGENIO"),
            valid.copy(fuel = "ethanol"),
            valid.copy(priceThousandths = 0),
            valid.copy(totalCents = 1),
            valid.copy(milliliters = Long.MAX_VALUE),
            valid.copy(comparedFuel = "HIDROGENIO"),
            valid.copy(comparedPriceThousandths = null),
            valid.copy(comparedFuel = null),
            valid.copy(comparedRelativeYield = 0.0)
        )

        invalid.forEach { assertNull("$it", it.toDomain()) }
    }

    @Test
    fun unknownPriceReadingIsNull() {
        val valid = reading.toEntity(ZoneOffset.UTC)

        assertNull(valid.copy(fuel = "HIDROGENIO").toDomain())
        assertNull(valid.copy(priceThousandths = -1).toDomain())
    }

    @Test
    fun comparisonRoundTrips() {
        val minimal = comparison.copy(
            source = ReadingSource.TYPED,
            appPackage = null,
            prices = FuelPrices(mapOf(Fuel.DIESEL to PricePerLiter(5_990))),
            best = null
        )

        listOf(comparison, minimal).forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    /** Um preço que não dá para ler esconde a comparação inteira: mostrar só os outros seria mentir. */
    @Test
    fun unknownOrIncoherentComparisonIsNull() {
        val valid = comparison.toEntity()
        fun row(change: ComparisonEntity.() -> ComparisonEntity) = valid.copy(comparison = valid.comparison.change())
        fun price(change: ComparisonPriceEntity.() -> ComparisonPriceEntity) =
            valid.copy(prices = listOf(valid.prices.first(), valid.prices.last().change()))
        val invalid = listOf(
            row { copy(source = "RADIO") },
            row { copy(appPackage = null) },
            row { copy(bestFuel = "HIDROGENIO") },
            row { copy(bestFuel = "PREMIUM") },
            row { copy(atMillis = 0) },
            price { copy(fuel = "HIDROGENIO") },
            price { copy(priceThousandths = 0) },
            price { copy(cashbackThousandths = priceThousandths) },
            valid.copy(prices = emptyList())
        )

        invalid.forEach { assertNull("$it", it.toDomain()) }
    }

    @Test
    fun aReadingBecomesAComparisonForTheCar() {
        val flex = Vehicle("carro", "Carro", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
        val lastReading = LastReading(
            comparison.prices.copy(byFuel = comparison.prices.byFuel + (Fuel.DIESEL to PricePerLiter(5_990))),
            comparison.atMillis,
            comparison.appPackage,
            comparison.source
        )

        assertEquals(comparison, lastReading.toComparison("id", flex))
        assertEquals(comparison.copy(best = null), lastReading.toComparison("id", vehicle = null))
        val dieselOnly = lastReading.copy(prices = FuelPrices(mapOf(Fuel.DIESEL to PricePerLiter(5_990))))
        assertNull(dieselOnly.toComparison("id", flex))
        assertNull(lastReading.copy(appPackage = null).toComparison("id", flex))
    }

    @Test
    fun insertedOnesAreMatchedByPosition() {
        assertEquals(listOf("a", "c"), listOf("a", "b", "c").insertedIn(listOf(7L, -1L, 8L)))
    }

    @Test
    fun decodingCountsWhatWasLeftOut() {
        val valid = complete.toEntity()

        assertEquals(
            Decoded(listOf(complete), unreadable = 2),
            listOf(valid.copy(fuel = "X"), valid, valid.copy(atMillis = 0)).decode(RefuelEntity::toDomain)
        )
    }
}
