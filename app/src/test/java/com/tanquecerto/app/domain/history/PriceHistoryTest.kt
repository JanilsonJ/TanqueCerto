package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PriceHistoryTest {
    private fun reading(date: String, price: Int, app: String = "posto", fuel: Fuel = Fuel.ETHANOL) =
        PriceReading(app, fuel, PricePerLiter(price), noon(date))

    /** Média 4,000 em cinco leituras de quatro dias. */
    private val history = listOf(
        reading("2026-12-01", 3_900),
        reading("2026-12-02", 4_100),
        reading("2026-12-02", 4_000),
        reading("2026-12-05", 3_950),
        reading("2026-12-08", 4_050)
    )

    private fun assess(price: Int, history: List<PriceReading> = this.history, date: String = "2026-12-20") =
        PriceHistory.assess(reading(date, price), history, zone)

    private fun known(level: PriceLevel, average: Int = 4_000, readings: Int = 5) =
        PriceAssessment.Known(level, PricePerLiter(average), readings)

    @Test
    fun upToTwoPercentIsAverage() {
        assertEquals(known(PriceLevel.AVERAGE), assess(4_000))
        assertEquals(known(PriceLevel.AVERAGE), assess(3_920))
        assertEquals(known(PriceLevel.AVERAGE), assess(4_080))
        assertEquals(known(PriceLevel.BELOW), assess(3_919))
        assertEquals(known(PriceLevel.ABOVE), assess(4_081))
    }

    @Test
    fun needsFiveReadingsInThreeDays() {
        assertEquals(PriceAssessment.NotEnoughData(0, 0), assess(4_000, emptyList()))
        assertEquals(PriceAssessment.NotEnoughData(4, 3), assess(4_000, history.drop(1)))

        val twoDays = listOf(3_900, 4_000, 4_100).map { reading("2026-12-01", it) } +
            listOf(3_900, 4_100).map { reading("2026-12-02", it) }
        assertEquals(PriceAssessment.NotEnoughData(5, 2), assess(4_000, twoDays))
    }

    @Test
    fun samePriceOnTheSameDayCountsOnce() {
        val repeated = List(4) { reading("2026-12-01", 3_900).copy(atMillis = noon("2026-12-01") + it) }

        assertEquals(known(PriceLevel.AVERAGE), assess(4_000, history + repeated))
    }

    @Test
    fun currentReadingNeverEntersItsOwnAverage() {
        val now = reading("2026-12-20", 5_000)
        val savedNow = history + now
        val savedAnHourAgo = history + now.copy(atMillis = now.atMillis - Duration.ofHours(1).toMillis())

        assertEquals(known(PriceLevel.ABOVE), PriceHistory.assess(now, savedNow, zone))
        assertEquals(known(PriceLevel.ABOVE), PriceHistory.assess(now, savedAnHourAgo, zone))
        assertEquals(PriceAssessment.NotEnoughData(4, 3), PriceHistory.assess(now, savedNow.drop(1), zone))
    }

    @Test
    fun anotherPriceOnTheSameDayCounts() {
        val earlier = reading("2026-12-20", 4_600).copy(atMillis = noon("2026-12-20") - 1)

        assertEquals(known(PriceLevel.AVERAGE, average = 4_100, readings = 6), assess(4_100, history + earlier))
    }

    @Test
    fun otherAppsFuelsAndOldReadingsStayOut() {
        val others = history + listOf(
            reading("2026-12-10", 9_000, app = "outro"),
            reading("2026-12-10", 9_000, fuel = Fuel.REGULAR),
            reading("2026-09-20", 9_000)
        )

        assertEquals(known(PriceLevel.AVERAGE), assess(4_000, others))
    }

    @Test
    fun windowIncludesTheNinetiethDay() {
        val limit = reading("2026-09-21", 4_600)

        assertEquals(known(PriceLevel.AVERAGE, average = 4_100, readings = 6), assess(4_100, history + limit))
    }

    @Test
    fun averageRoundsToTheThousandth() {
        // (20.000 + 4.004) / 6 = 4.000,67.
        assertEquals(
            known(PriceLevel.AVERAGE, average = 4_001, readings = 6),
            assess(4_000, history + reading("2026-12-09", 4_004))
        )
    }

    @Test
    fun readingRejectsIncoherentValues() {
        val valid = history.first()
        val invalid = listOf<() -> PriceReading>(
            { valid.copy(appPackage = "") },
            { valid.copy(price = PricePerLiter(0)) },
            { valid.copy(atMillis = 0) }
        )

        invalid.forEach { build -> assertThrows(IllegalArgumentException::class.java) { build() } }
    }
}
