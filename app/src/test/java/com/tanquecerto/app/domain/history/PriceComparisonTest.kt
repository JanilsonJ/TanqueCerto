package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import java.time.Duration
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceComparisonTest {
    private val flex = Vehicle("carro", "Carro", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
    private val prices = pricesOf(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190)
    private val read = PriceComparison("a", noon("2026-12-20"), ReadingSource.SCREEN, "posto", prices, Fuel.ETHANOL)

    private fun pricesOf(vararg prices: Pair<Fuel, Int>, cashback: Map<Fuel, Int> = emptyMap()) =
        FuelPrices(prices.toMap().mapValues { PricePerLiter(it.value) }, cashback.mapValues { PricePerLiter(it.value) })

    private fun compared(prices: FuelPrices, vehicle: Vehicle? = flex) =
        PriceComparison.of("a", read.atMillis, ReadingSource.TYPED, null, prices, vehicle)

    @Test
    fun rejectsIncoherentValues() {
        val invalid = listOf<() -> PriceComparison>(
            { read.copy(id = " ") },
            { read.copy(atMillis = 0) },
            { read.copy(appPackage = null) },
            { read.copy(appPackage = "") },
            { read.copy(source = ReadingSource.TYPED, appPackage = " ") },
            { read.copy(prices = FuelPrices(), best = null) },
            { read.copy(prices = pricesOf(Fuel.ETHANOL to 0, Fuel.REGULAR to 6_190)) },
            { read.copy(best = Fuel.PREMIUM) },
            { read.copy(prices = pricesOf(Fuel.REGULAR to 6_190, Fuel.PREMIUM to 6_390), best = Fuel.REGULAR) }
        )

        invalid.forEachIndexed { index, build ->
            assertThrows("caso $index", IllegalArgumentException::class.java) { build() }
        }
    }

    @Test
    fun onlyTheScreenNeedsAnApp() {
        for (source in listOf(ReadingSource.TYPED, ReadingSource.SCREENSHOT)) {
            assertNull(read.copy(source = source, appPackage = null).appPackage)
        }
    }

    @Test
    fun keepsWhatServesTheEngineAndTheWinner() {
        val withCashback = pricesOf(
            Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190, Fuel.DIESEL to 5_990,
            cashback = mapOf(Fuel.ETHANOL to 200, Fuel.DIESEL to 100)
        )

        val comparison = requireNotNull(compared(withCashback))

        val served = pricesOf(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190, cashback = mapOf(Fuel.ETHANOL to 200))
        assertEquals(served, comparison.prices)
        assertEquals(Fuel.ETHANOL, comparison.best)
        assertEquals(Fuel.REGULAR, compared(pricesOf(Fuel.ETHANOL to 4_590, Fuel.REGULAR to 6_090))?.best)
    }

    @Test
    fun withoutAWinnerThereIsNoBest() {
        val gasolineOnly = flex.copy(engine = EngineType.GASOLINE, consumption = Consumption.of(gasoline = 10.0))
        val cases = mapOf(
            "empate" to compared(pricesOf(Fuel.ETHANOL to 4_200, Fuel.REGULAR to 6_000)),
            "estimativa" to compared(prices, vehicle = null),
            "preço sem par" to compared(pricesOf(Fuel.ETHANOL to 4_090)),
            "sem consumo" to compared(prices, flex.copy(consumption = Consumption())),
            "motor de um tipo só" to compared(pricesOf(Fuel.REGULAR to 6_000, Fuel.PREMIUM to 6_200), gasolineOnly)
        )

        cases.forEach { (name, comparison) -> assertNull(name, requireNotNull(comparison) { name }.best) }
    }

    @Test
    fun pricesOfAnotherEngineAreNotAComparison() {
        assertNull(compared(pricesOf(Fuel.DIESEL to 5_990)))
        assertNull(compared(FuelPrices()))
    }

    @Test
    fun repeatingOnTheSameDayUpdatesTheSavedOne() {
        val again = read.copy(id = "b", atMillis = read.atMillis + 1, best = null)

        assertEquals(again.copy(id = "a"), again.toSaveAfter(read, zone))
    }

    @Test
    fun anyDifferenceIsAnotherComparison() {
        val again = read.copy(id = "b", atMillis = read.atMillis + 1)
        val different = listOf(
            again.copy(atMillis = noon("2026-12-21")),
            again.copy(source = ReadingSource.TYPED),
            again.copy(appPackage = "outro"),
            again.copy(prices = pricesOf(Fuel.ETHANOL to 4_091, Fuel.REGULAR to 6_190)),
            again.copy(prices = prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200))))
        )

        different.forEach { assertEquals(it, it.toSaveAfter(read, zone)) }
        assertEquals(again, again.toSaveAfter(null, zone))
    }

    /** Só o cashback mudou: a leitura é a mesma, em qualquer dia, e o vencedor pode ser outro. */
    @Test
    fun changingOnlyTheCashbackUpdatesTheSameReading() {
        val cashback = pricesOf(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190, cashback = mapOf(Fuel.REGULAR to 900))
        val updated = read.copy(id = "b", prices = cashback, best = Fuel.REGULAR)

        assertEquals(updated.copy(id = "a"), updated.toSaveAfter(read, zone))
        assertEquals(read.copy(id = "b"), read.toSaveAfter(updated, zone))
    }

    @Test
    fun anotherTimeOriginOrPumpPriceIsNotTheSameReading() {
        val different = listOf(
            read.copy(atMillis = read.atMillis + 1),
            read.copy(source = ReadingSource.TYPED),
            read.copy(appPackage = "outro"),
            read.copy(prices = pricesOf(Fuel.ETHANOL to 4_091, Fuel.REGULAR to 6_190)),
            read.copy(prices = pricesOf(Fuel.ETHANOL to 4_090), best = null)
        )

        assertTrue(read.copy(id = "b", best = null).isSameReadingAs(read))
        different.forEach { assertFalse("$it", it.isSameReadingAs(read)) }
    }

    /** 21h em Brasília já é o dia seguinte em UTC: o dia é o de quem compara. */
    @Test
    fun theDayIsTheOneInTheGivenZone() {
        val evening = read.copy(id = "b", atMillis = read.atMillis + Duration.ofHours(9).toMillis())

        assertEquals("a", evening.toSaveAfter(read, zone).id)
        assertEquals("b", evening.toSaveAfter(read, ZoneOffset.UTC).id)
    }

    @Test
    fun orderIsByTimeThenId() {
        val later = read.copy(id = "0", atMillis = read.atMillis + 1)
        val sameTime = read.copy(id = "b")

        assertEquals(
            listOf(read, sameTime, later),
            listOf(later, sameTime, read).sortedWith(PriceComparison.chronological)
        )
    }
}
