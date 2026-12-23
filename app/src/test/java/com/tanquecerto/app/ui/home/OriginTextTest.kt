package com.tanquecerto.app.ui.home

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class OriginTextTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = millis(2026, 12, 22, 9, 0)

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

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
