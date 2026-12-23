package com.tanquecerto.app.data

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastReadingStoreTest {
    private val preferences = InMemoryPreferences()
    private val failures = mutableListOf<String>()
    private val store = LastReadingStore(preferences, failures::add)

    private val reading = LastReading(
        prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4090), Fuel.PREMIUM to PricePerLiter(6399))),
        readAtMillis = 1_766_400_000_000L,
        appPackage = "com.exemplo.posto",
        source = ReadingSource.SCREEN
    )

    @Test
    fun nothingSavedIsNotAFailure() {
        assertNull(store.get())
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun roundTripsReadingsOfEverySource() {
        store.save(reading)
        assertEquals(reading, LastReadingStore(preferences, failures::add).get())

        listOf(ReadingSource.TYPED, ReadingSource.SCREENSHOT).forEach { source ->
            val withoutApp = reading.copy(appPackage = null, source = source)
            store.save(withoutApp)
            assertEquals(withoutApp, store.get())
        }
    }

    /** Uma leitura gravada por versão anterior continua abrindo. */
    @Test
    fun sourceNamesNeverChange() {
        mapOf(
            "SCREEN" to ReadingSource.SCREEN,
            "TYPED" to ReadingSource.TYPED,
            "SCREENSHOT" to ReadingSource.SCREENSHOT
        ).forEach { (name, source) ->
            preferences.edit().putString("last_reading", "$name|1||ETHANOL=4090").apply()
            assertEquals(source, store.get()?.source)
        }
    }

    @Test
    fun storesOnlyPricesTimePackageAndSource() {
        store.save(reading)

        assertEquals(
            mapOf("last_reading" to "SCREEN|1766400000000|com.exemplo.posto|ETHANOL=4090,PREMIUM=6399"),
            preferences.all
        )
    }

    @Test
    fun keepsPricesOfOtherEngines() {
        val diesel = reading.copy(
            prices = FuelPrices(
                mapOf(
                    Fuel.ETHANOL to PricePerLiter(4090),
                    Fuel.DIESEL to PricePerLiter(5990),
                    Fuel.DIESEL_S10 to PricePerLiter(6190)
                )
            )
        )

        store.save(diesel)

        assertEquals(diesel, store.get())
        assertEquals(
            "SCREEN|1766400000000|com.exemplo.posto|ETHANOL=4090,DIESEL=5990,DIESEL_S10=6190",
            preferences.all["last_reading"]
        )
    }

    @Test
    fun cashbackIsAnExtraFieldThatOldReadingsDoNotHave() {
        val withCashback = reading.copy(
            prices = reading.prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200)))
        )

        store.save(withCashback)

        assertEquals(
            "SCREEN|1766400000000|com.exemplo.posto|ETHANOL=4090,PREMIUM=6399|ETHANOL=200",
            preferences.all["last_reading"]
        )
        assertEquals(withCashback, store.get())
        store.save(reading)
        assertEquals(reading, store.get())
    }

    @Test
    fun readingWithoutPricesKeepsThePreviousOne() {
        store.save(reading)

        store.save(reading.copy(prices = FuelPrices(), readAtMillis = 1L))

        assertEquals(reading, store.get())
    }

    @Test
    fun corruptedValuesReturnNullAndAreReported() {
        val corrupted = listOf(
            "",
            "lixo",
            "OUTRA|1||ETHANOL=4090",
            "SCREEN|ontem||ETHANOL=4090",
            "SCREEN|1||",
            "SCREEN|1||GNV=4090",
            "SCREEN|1||ETHANOL=4,09",
            "SCREEN|1||ETHANOL=0",
            "SCREEN|1||ETHANOL=4090,REGULAR",
            "SCREEN|1||ETHANOL=4090|",
            "SCREEN|1||ETHANOL=4090|REGULAR=200",
            "SCREEN|1||ETHANOL=4090|ETHANOL=4090",
            "SCREEN|1||ETHANOL=4090|ETHANOL=200|sobra"
        )

        corrupted.forEach { value ->
            preferences.edit().putString("last_reading", value).apply()
            assertNull(value, store.get())
        }
        assertEquals(corrupted.size, failures.size)
    }

    @Test
    fun observerHearsNewReadingsUntilCancelled() {
        var calls = 0
        val subscription = store.observe { calls++ }

        store.save(reading)
        assertEquals(1, calls)

        subscription.cancel()
        store.save(reading.copy(readAtMillis = 2L))
        assertEquals(1, calls)
    }
}
