package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.history.GasolineReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberInputTest {
    @Test
    fun reminderIntervalIsAWholeNumberInsideTheRange() {
        assertEquals(1_000, NumberInput.parseReminderInterval(" 1000 "))
        assertEquals(50_000, NumberInput.parseReminderInterval("50000"))
        listOf("", "999", "50001", "10.000", "5000,5", "mil").forEach {
            assertNull(it, NumberInput.parseReminderInterval(it))
        }
        assertTrue(GasolineReminder.DEFAULT_INTERVAL_KM in GasolineReminder.INTERVAL_RANGE_KM)
    }

    @Test
    fun priceAcceptsCommaAndDotWithinRange() {
        assertEquals(PricePerLiter(4090), NumberInput.parsePrice(" 4,09 "))
        assertEquals(PricePerLiter(4199), NumberInput.parsePrice("4.199"))
        assertEquals(PricePerLiter(4000), NumberInput.parsePrice("4,"))
        assertEquals(PricePerLiter(1000), NumberInput.parsePrice("1"))
        assertEquals(PricePerLiter(15000), NumberInput.parsePrice("15,00"))
    }

    @Test
    fun priceRejectsOutOfRangeAndMalformedText() {
        val invalid = listOf("", "0,999", "15,001", "4,0999", "-4", "+4", "1e1", "NaN", "4,0,9", "99999999999")

        for (text in invalid) assertNull(text, NumberInput.parsePrice(text))
    }

    @Test
    fun consumptionHasItsOwnRange() {
        assertEquals(13.3, NumberInput.parseConsumption("13,3", VehicleKind.CAR)!!, 0.0)
        assertEquals(7.25, NumberInput.parseConsumption(" 7,25 ", VehicleKind.CAR)!!, 0.0)
        assertEquals(3.0, NumberInput.parseConsumption("3", VehicleKind.CAR)!!, 0.0)
        assertEquals(30.0, NumberInput.parseConsumption("30.0", VehicleKind.CAR)!!, 0.0)
        for (text in listOf("", "0", "2,99", "30,01", "NaN", "Infinity", "1e1", "10d")) {
            assertNull(text, NumberInput.parseConsumption(text, VehicleKind.CAR))
        }
    }

    @Test
    fun motorcyclesHaveTheirOwnRanges() {
        assertEquals(65.0, NumberInput.parseConsumption("65", VehicleKind.MOTORCYCLE)!!, 0.0)
        assertEquals(9.4, NumberInput.parseConsumption("9,4", VehicleKind.MOTORCYCLE)!!, 0.0)
        for (text in listOf("7,9", "80,1")) assertNull(text, NumberInput.parseConsumption(text, VehicleKind.MOTORCYCLE))

        assertEquals(TankInput.Liters(4), NumberInput.parseTank("4", VehicleKind.MOTORCYCLE))
        assertEquals(TankInput.Liters(30), NumberInput.parseTank("30", VehicleKind.MOTORCYCLE))
        for (text in listOf("2", "41")) {
            assertEquals(text, TankInput.Invalid, NumberInput.parseTank(text, VehicleKind.MOTORCYCLE))
        }
    }

    @Test
    fun amountAcceptsCommaOrDotWithinRange() {
        assertEquals(100.0, NumberInput.parseAmount("100")!!, 0.0)
        assertEquals(50.5, NumberInput.parseAmount("50,50")!!, 0.0)
        assertEquals(10_000.0, NumberInput.parseAmount("10000.00")!!, 0.0)
        for (text in listOf("", "0", "0,99", "10001", "1.000", "abc")) {
            assertNull(text, NumberInput.parseAmount(text))
        }
    }

    @Test
    fun distanceAcceptsOneDecimalWithinRange() {
        assertEquals(12.5, NumberInput.parseDistance("12,5")!!, 0.0)
        assertEquals(20_000.0, NumberInput.parseDistance("20000")!!, 0.0)
        for (text in listOf("", "0", "20001", "1,25", "abc")) assertNull(text, NumberInput.parseDistance(text))
    }

    @Test
    fun emptyFeeIsZeroAndBadFeeIsRejected() {
        assertEquals(0L, NumberInput.parseFeeCents("  "))
        assertEquals(1_250L, NumberInput.parseFeeCents("12,50"))
        for (text in listOf("-1", "10001", "1,234", "abc")) assertNull(text, NumberInput.parseFeeCents(text))
    }

    @Test
    fun tankDistinguishesEmptyFromInvalid() {
        assertEquals(TankInput.Empty, NumberInput.parseTank("  ", VehicleKind.CAR))
        assertEquals(TankInput.Liters(5), NumberInput.parseTank("5", VehicleKind.CAR))
        assertEquals(TankInput.Liters(250), NumberInput.parseTank(" 250 ", VehicleKind.CAR))
        for (text in listOf("4", "251", "44,5", "-44", "+44", "abc", "99999999999")) {
            assertEquals(text, TankInput.Invalid, NumberInput.parseTank(text, VehicleKind.CAR))
        }
    }
}
