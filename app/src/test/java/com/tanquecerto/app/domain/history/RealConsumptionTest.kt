package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RealConsumptionTest {
    private val limits = ConsumptionLimits(3.0..30.0, mapOf(FuelType.GASOLINE to 12.0, FuelType.ETHANOL to 8.0))

    private fun measure(vararg refuels: Refuel, limits: ConsumptionLimits = this.limits) =
        RealConsumption.of(refuels.toList(), limits)

    private fun RealConsumption.reasons() = discarded.map { it.reason }

    @Test
    fun litersOfTheFirstFullTankDoNotCount() {
        val result = measure(
            refuel("2026-12-01", liters = 50.0, km = 10_000),
            refuel("2026-12-10", liters = 40.0, km = 10_480)
        )

        val gasoline = result[FuelType.GASOLINE]!!
        assertEquals(12.0, gasoline.kmPerLiter, DELTA)
        assertEquals(480, gasoline.km)
        assertEquals(40_000L, gasoline.milliliters)
        assertNull(result[FuelType.ETHANOL])
        assertTrue(result.discarded.isEmpty())
    }

    @Test
    fun nothingIsMeasuredWithoutTwoFullTanksWithKm() {
        assertEquals(RealConsumption(emptyMap(), emptyList()), measure())
        assertEquals(
            RealConsumption(emptyMap(), emptyList()),
            measure(
                refuel("2026-12-01", km = 10_000),
                refuel("2026-12-05", km = 10_300, full = false),
                refuel("2026-12-10", km = null)
            )
        )
    }

    @Test
    fun oneStretchShowsAndTwoCanUpdateTheVehicle() {
        val first = refuel("2026-12-01", km = 10_000)
        val second = refuel("2026-12-10", km = 10_480)
        val third = refuel("2026-12-20", km = 10_960)

        assertFalse(measure(first, second)[FuelType.GASOLINE]!!.canUpdateVehicle)
        assertTrue(measure(first, second, third)[FuelType.GASOLINE]!!.canUpdateVehicle)
    }

    @Test
    fun partialTankAndRecordWithoutKmAddTheirLiters() {
        val result = measure(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-03", liters = 10.0, km = 10_100, full = false),
            refuel("2026-12-05", liters = 10.0, km = null, full = false),
            refuel("2026-12-10", liters = 20.0, km = 10_480)
        )

        val gasoline = result[FuelType.GASOLINE]!!
        assertEquals(1, gasoline.stretches.size)
        assertEquals(12.0, gasoline.kmPerLiter, DELTA)
    }

    @Test
    fun fullTankWithoutKmDoesNotCloseTheStretch() {
        val result = measure(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-05", liters = 20.0, km = null),
            refuel("2026-12-10", liters = 20.0, km = 10_480)
        )

        assertEquals(12.0, result[FuelType.GASOLINE]!!.kmPerLiter, DELTA)
    }

    @Test
    fun orderOfTheListDoesNotMatter() {
        val refuels = listOf(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-10", km = 10_480),
            refuel("2026-12-20", km = 11_000)
        )

        assertEquals(RealConsumption.of(refuels, limits), RealConsumption.of(refuels.reversed(), limits))
    }

    @Test
    fun sameInstantIsOrderedByOdometer() {
        val result = measure(
            refuel("2026-12-10", liters = 20.0, km = 10_720, id = "a"),
            refuel("2026-12-10", liters = 40.0, km = 10_480, id = "b"),
            refuel("2026-12-01", km = 10_000)
        )

        assertEquals(listOf(480, 240), result[FuelType.GASOLINE]!!.stretches.map { it.km })
    }

    @Test
    fun regularAndPremiumAreTheSameType() {
        val result = measure(
            refuel("2026-12-01", km = 10_000, fuel = Fuel.REGULAR),
            refuel("2026-12-10", km = 10_480, fuel = Fuel.PREMIUM)
        )

        assertEquals(12.0, result[FuelType.GASOLINE]!!.kmPerLiter, DELTA)
    }

    @Test
    fun changingFuelDiscardsUntilTheTankIsOnlyTheNewOne() {
        val result = measure(
            refuel("2026-12-01", km = 10_000, fuel = Fuel.ETHANOL),
            refuel("2026-12-05", km = 10_320, fuel = Fuel.ETHANOL),
            refuel("2026-12-10", km = 10_700, fuel = Fuel.REGULAR),
            // Ainda resta etanol sob o primeiro tanque de gasolina.
            refuel("2026-12-15", km = 11_180, fuel = Fuel.REGULAR),
            refuel("2026-12-20", km = 11_660, fuel = Fuel.REGULAR)
        )

        assertEquals(listOf(320), result[FuelType.ETHANOL]!!.stretches.map { it.km })
        assertEquals(listOf(480), result[FuelType.GASOLINE]!!.stretches.map { it.km })
        assertEquals(listOf(DiscardReason.MIXED_FUEL, DiscardReason.MIXED_FUEL), result.reasons())
        assertEquals(setOf(FuelType.ETHANOL, FuelType.GASOLINE), result.discarded.first().stretch.types)
    }

    @Test
    fun partialDoesNotClearTheFuelThatWasInTheTank() {
        val result = measure(
            refuel("2026-12-01", km = 10_000, fuel = Fuel.ETHANOL),
            refuel("2026-12-05", liters = 5.0, full = false),
            // O anterior a este já é gasolina, mas sobre um tanque de etanol.
            refuel("2026-12-06", km = 10_300),
            refuel("2026-12-15", km = 10_780),
            refuel("2026-12-25", km = 11_260)
        )

        assertEquals(listOf(DiscardReason.MIXED_FUEL, DiscardReason.MIXED_FUEL), result.reasons())
        assertEquals(1, result[FuelType.GASOLINE]!!.stretches.size)
    }

    @Test
    fun partialOfAnotherTypeInTheMiddleDiscards() {
        val result = measure(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-05", liters = 5.0, km = null, full = false, fuel = Fuel.ETHANOL),
            refuel("2026-12-10", km = 10_480)
        )

        assertEquals(listOf(DiscardReason.MIXED_FUEL), result.reasons())
    }

    @Test
    fun missedRecordDiscardsAnywhereAfterTheFirstFullTank() {
        val start = refuel("2026-12-01", km = 10_000)
        val middle = refuel("2026-12-05", liters = 10.0, full = false)
        val end = refuel("2026-12-10", liters = 30.0, km = 10_480)
        val missed = listOf(DiscardReason.MISSED_REFUEL)

        assertEquals(missed, measure(start, middle.copy(missedPrevious = true), end).reasons())
        assertEquals(missed, measure(start, middle, end.copy(missedPrevious = true)).reasons())
        // Antes do primeiro cheio não faz diferença.
        assertEquals(emptyList<DiscardReason>(), measure(start.copy(missedPrevious = true), middle, end).reasons())
    }

    @Test
    fun odometerThatDoesNotGrowDiscards() {
        val start = refuel("2026-12-01", km = 10_000)
        val end = refuel("2026-12-10", km = 10_480)
        val wrong = listOf(DiscardReason.ODOMETER_NOT_GROWING)

        assertEquals(wrong, measure(start, end.copy(odometerKm = 9_999)).reasons())
        assertEquals(wrong, measure(start, end.copy(odometerKm = 10_000)).reasons())
        // Um parcial com km impossível mostra que algum dos números está errado.
        val middle = refuel("2026-12-05", liters = 1.0, km = 10_900, full = false)
        assertEquals(wrong, measure(start, middle, end).reasons())
    }

    @Test
    fun wrongOdometerDoesNotSpoilTheOtherStretches() {
        val result = measure(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-05", km = 1_048),
            refuel("2026-12-10", km = 10_960),
            refuel("2026-12-15", km = 11_440)
        )

        assertEquals(listOf(DiscardReason.ODOMETER_NOT_GROWING, DiscardReason.OUT_OF_RANGE), result.reasons())
        assertEquals(listOf(480), result[FuelType.GASOLINE]!!.stretches.map { it.km })
    }

    @Test
    fun resultFarFromTheRegisteredIsDiscarded() {
        fun reasonsFor(km: Int) =
            measure(refuel("2026-12-01", km = 10_000), refuel("2026-12-10", km = 10_000 + km)).reasons()

        // 40 L com 12 km/L cadastrados: aceita de 6 a 19,2 km/L, limites incluídos.
        assertEquals(emptyList<DiscardReason>(), reasonsFor(240))
        assertEquals(emptyList<DiscardReason>(), reasonsFor(768))
        assertEquals(listOf(DiscardReason.FAR_FROM_REGISTERED), reasonsFor(239))
        assertEquals(listOf(DiscardReason.FAR_FROM_REGISTERED), reasonsFor(769))
        assertEquals(listOf(DiscardReason.OUT_OF_RANGE), reasonsFor(1_201))
    }

    @Test
    fun withoutARegisteredConsumptionOnlyTheRangeLimits() {
        val result = measure(
            refuel("2026-12-01", km = 10_000),
            refuel("2026-12-10", km = 11_100),
            limits = ConsumptionLimits(3.0..30.0)
        )

        assertEquals(27.5, result[FuelType.GASOLINE]!!.kmPerLiter, DELTA)
    }

    @Test
    fun averageIsWeightedByLitersOverTheLastFive() {
        val result = measure(
            refuel("2026-11-01", km = 0),
            // Fora da média: é o sexto de trás para a frente.
            refuel("2026-11-05", liters = 40.0, km = 280),
            refuel("2026-11-10", liters = 10.0, km = 430),
            refuel("2026-11-15", liters = 10.0, km = 580),
            refuel("2026-11-20", liters = 10.0, km = 730),
            refuel("2026-11-25", liters = 10.0, km = 880),
            refuel("2026-11-30", liters = 40.0, km = 1_280)
        )

        val gasoline = result[FuelType.GASOLINE]!!
        assertEquals(6, gasoline.stretches.size)
        assertEquals(1_000, gasoline.km)
        assertEquals(80_000L, gasoline.milliliters)
        // Quatro trechos a 15 e um, com metade dos litros, a 10. A média simples daria 14.
        assertEquals(12.5, gasoline.kmPerLiter, DELTA)
    }

    @Test
    fun refusesMoreThanOneVehicle() {
        assertThrows(IllegalArgumentException::class.java) {
            measure(refuel("2026-12-01", km = 1), refuel("2026-12-02", km = 2, vehicle = "outro"))
        }
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
