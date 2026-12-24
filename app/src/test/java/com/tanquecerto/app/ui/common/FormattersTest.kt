package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.PricePerLiter
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun priceShowsThirdDecimalOnlyWhenPresent() {
        assertEquals("R$\u00A04,09", Formatters.price(PricePerLiter(4090)))
        assertEquals("R$\u00A04,199", Formatters.price(PricePerLiter(4199)))
        assertEquals("6,00", Formatters.priceValue(PricePerLiter(6000)))
    }

    @Test
    fun moneyHasTwoDecimalsAndThousandsSeparator() {
        assertEquals("R$\u00A010,49", Formatters.money(10.4872))
        assertEquals("R$\u00A016,64", Formatters.money(16.6406))
        assertEquals("R$\u00A00,00", Formatters.money(0.0))
        assertEquals("R$\u00A01.250,50", Formatters.money(1250.5))
    }

    @Test
    fun wholeReaisHaveNoCents() {
        assertEquals("R$\u00A0483", Formatters.wholeReais(48_269))
        assertEquals("R$\u00A0482", Formatters.wholeReais(48_249))
        assertEquals("R$\u00A01.250", Formatters.wholeReais(124_950))
    }

    @Test
    fun costsPerKmUseTwoDecimalsWhenAllDiffer() {
        assertEquals(
            listOf("R$\u00A00,44", "R$\u00A00,47", "R$\u00A00,48"),
            Formatters.costsPerKm(listOf(0.43978, 0.46541, 0.48045))
        )
    }

    @Test
    fun costsPerKmAllUseThreeDecimalsWhenTwoCollide() {
        assertEquals(
            listOf("R$\u00A00,401", "R$\u00A00,404", "R$\u00A00,480"),
            Formatters.costsPerKm(listOf(0.4012, 0.4039, 0.48))
        )
    }

    @Test
    fun percentagesAndConsumption() {
        assertEquals("69,9%", Formatters.cutoff(9.3 / 13.3))
        assertEquals("70,0%", Formatters.cutoff(0.7))
        assertEquals("66%", Formatters.estimateRatio(4090.0 / 6190.0))
        assertEquals("13,3", Formatters.consumption(13.3))
        assertEquals("10,0", Formatters.consumption(10.0))
        assertEquals("30,0", Formatters.consumption(30.0))
        assertEquals("10,15", Formatters.consumption((9.3 + 11.0) / 2))
    }

    @Test
    fun editableValuesHaveNoThousandsSeparator() {
        assertEquals("1250,00", Formatters.centsValue(125_000))
        assertEquals("0,05", Formatters.centsValue(5))
        assertEquals("38,521", Formatters.litersValue(38_521))
        assertEquals("40", Formatters.litersValue(40_000))
        assertEquals("0,1", Formatters.litersValue(100))
    }

    @Test
    fun months() {
        assertEquals("dezembro", Formatters.monthName(YearMonth.of(2026, 12)))
        assertEquals("março de 2026", Formatters.month(YearMonth.of(2026, 3)))
    }

    @Test
    fun shortDates() {
        assertEquals("dez", Formatters.shortMonth(YearMonth.of(2026, 12)))
        assertEquals("mai", Formatters.shortMonth(YearMonth.of(2026, 5)))
        assertEquals("13 dez", Formatters.shortDate(LocalDate.of(2026, 12, 13), showYear = false))
        assertEquals("4 dez 2025", Formatters.shortDate(LocalDate.of(2025, 12, 4), showYear = true))
    }

    @Test
    fun formattingIgnoresTheDeviceLocale() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.US)
        try {
            assertEquals("R$\u00A04,09", Formatters.price(PricePerLiter(4090)))
            assertEquals("13,3", Formatters.consumption(13.3))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
