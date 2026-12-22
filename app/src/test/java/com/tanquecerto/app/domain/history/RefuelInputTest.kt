package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RefuelInputTest {
    private val price = PricePerLiter(5_000)

    @Test
    fun litersAcceptCommaOrDotUpToTheMilliliter() {
        assertEquals(35_217L, RefuelInput.parseMilliliters(" 35,217 "))
        assertEquals(35_200L, RefuelInput.parseMilliliters("35.2"))
        assertEquals(100L, RefuelInput.parseMilliliters("0,1"))
        assertEquals(500_000L, RefuelInput.parseMilliliters("500"))
        for (text in listOf("", "0", "0,099", "500,001", "35,2174", "-3", "1e1", "abc", "9".repeat(40))) {
            assertNull(text, RefuelInput.parseMilliliters(text))
        }
    }

    @Test
    fun totalAcceptsCommaOrDotUpToTheCent() {
        assertEquals(15_050L, RefuelInput.parseTotalCents("150,5"))
        assertEquals(100L, RefuelInput.parseTotalCents("1."))
        assertEquals(1_000_000L, RefuelInput.parseTotalCents("10000"))
        for (text in listOf("", "0,99", "10000,01", "1,234", "R$ 10", "+5")) {
            assertNull(text, RefuelInput.parseTotalCents(text))
        }
    }

    @Test
    fun amountCalculatesTheOtherSide() {
        assertEquals(RefuelAmount(20_000, 10_000), RefuelInput.parseAmount("20", AmountKind.LITERS, price))
        assertEquals(RefuelAmount(20_000, 10_000), RefuelInput.parseAmount("100", AmountKind.TOTAL, price))
        assertNull(RefuelInput.parseAmount("", AmountKind.TOTAL, price))
    }

    @Test
    fun amountRefusesAnImpossibleCalculatedSide() {
        // R$ 5.000,00 é um valor aceito, mas a R$ 5,00 daria 1.000 litros.
        assertNull(RefuelInput.parseAmount("5000", AmountKind.TOTAL, price))
    }

    @Test
    fun odometerAcceptsThousandsSeparatorAndEmpty() {
        assertEquals(OdometerInput.Empty, RefuelInput.parseOdometer("  "))
        assertEquals(OdometerInput.Km(123_456), RefuelInput.parseOdometer("123456"))
        assertEquals(OdometerInput.Km(123_456), RefuelInput.parseOdometer(" 123.456 "))
        assertEquals(OdometerInput.Km(1_234_567), RefuelInput.parseOdometer("1.234.567"))
        assertEquals(OdometerInput.Km(45_300), RefuelInput.parseOdometer("45,300"))
        assertEquals(OdometerInput.Km(0), RefuelInput.parseOdometer("0"))
        for (text in listOf("45,3", "1234.567", "12.34", "-1", "2000000", "99999999999", "12 km", ".")) {
            assertEquals(text, OdometerInput.Invalid, RefuelInput.parseOdometer(text))
        }
    }

    @Test
    fun cashbackMustBeLowerThanThePrice() {
        assertEquals(CashbackInput.None, RefuelInput.parseCashback("", price))
        assertEquals(CashbackInput.None, RefuelInput.parseCashback("0,00", price))
        assertEquals(CashbackInput.PerLiter(PricePerLiter(200)), RefuelInput.parseCashback("0,20", price))
        assertEquals(CashbackInput.PerLiter(PricePerLiter(4_999)), RefuelInput.parseCashback("4.999", price))
        for (text in listOf("5", "6", "-1", "0,2000", "abc", "9".repeat(40))) {
            assertEquals(text, CashbackInput.Invalid, RefuelInput.parseCashback(text, price))
        }
    }

    @Test
    fun withoutAValidPriceCashbackOnlyChecksTheFormat() {
        assertEquals(CashbackInput.PerLiter(PricePerLiter(6_000)), RefuelInput.parseCashback("6", null))
        assertEquals(CashbackInput.Invalid, RefuelInput.parseCashback("x", null))
    }
}
