package com.tanquecerto.app.data.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.ComparedFuel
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
    fun decodingCountsWhatWasLeftOut() {
        val valid = complete.toEntity()

        assertEquals(
            Decoded(listOf(complete), unreadable = 2),
            listOf(valid.copy(fuel = "X"), valid, valid.copy(atMillis = 0)).decode(RefuelEntity::toDomain)
        )
    }
}
