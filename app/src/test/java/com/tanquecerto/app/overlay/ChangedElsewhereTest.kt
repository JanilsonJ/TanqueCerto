package com.tanquecerto.app.overlay

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangedElsewhereTest {
    private val prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4_090), Fuel.REGULAR to PricePerLiter(6_190)))
    private val read = LastReading(prices, readAtMillis = 1_000, appPackage = "posto", source = ReadingSource.SCREEN)
    private val withCashback = read.copy(prices = prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200))))

    @Test
    fun cashbackFromTheSheetIsNotOverwritten() {
        assertTrue(changedElsewhere(byCard = read, stored = withCashback))
    }

    @Test
    fun whatTheCardSavedLastIsItsOwn() {
        assertFalse(changedElsewhere(byCard = read, stored = read))
        // Corrigido depois da gaveta, o cartão guardou de novo por cima dela.
        val corrected = read.copy(
            prices = FuelPrices(prices.byFuel + (Fuel.ETHANOL to PricePerLiter(4_190))),
            source = ReadingSource.TYPED
        )
        assertFalse(changedElsewhere(byCard = corrected, stored = corrected))
    }

    /** Preços digitados na gaveta são outra comparação: a do cartão também entra no histórico. */
    @Test
    fun anotherReadingDoesNotKeepTheCardFromSaving() {
        val typed = withCashback.copy(readAtMillis = 2_000, appPackage = null, source = ReadingSource.TYPED)

        assertFalse(changedElsewhere(byCard = read, stored = typed))
        assertFalse(changedElsewhere(byCard = read, stored = null))
        assertFalse(changedElsewhere(byCard = null, stored = read))
    }
}
