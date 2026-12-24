package com.tanquecerto.app.ui.garage

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.refuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Um teste por linha da tabela da coluna "medido" (docs/dominio-e-leitor.md, "Consumo medido"). */
class ConsumptionBlockTest {
    private val car = Vehicle("carro", "Onix", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))

    private val gasoline = listOf(
        refuel("2026-12-01", km = 10_000),
        refuel("2026-12-05", km = 10_440),
        refuel("2026-12-10", km = 10_880)
    )

    /** O primeiro trecho depois da gasolina fica fora por mistura: sobram dois. */
    private fun ethanolStretches() = listOf(
        refuel("2027-01-01", km = 20_000, fuel = Fuel.ETHANOL),
        refuel("2027-01-05", km = 20_300, fuel = Fuel.ETHANOL),
        refuel("2027-01-10", km = 20_600, fuel = Fuel.ETHANOL),
        refuel("2027-01-15", km = 20_900, fuel = Fuel.ETHANOL)
    )

    private fun measured(car: Vehicle, refuels: List<Refuel>?, type: FuelType) =
        consumptionBlock(car, refuels).rows.single { it.type == type }.measured

    @Test
    fun readyToUseIsOffered() {
        val basis = MeasurementBasis(stretches = 2, km = 880)

        assertEquals(MeasuredCell.Ready(11.0, basis), measured(car, gasoline, FuelType.GASOLINE))
        assertEquals(
            listOf(UseButton(FuelType.GASOLINE, 11.0, basis, namesFuel = false)),
            consumptionBlock(car, gasoline).useButtons()
        )
    }

    @Test
    fun whatTheCarAlreadyHasIsNotOffered() {
        val updated = car.withMeasuredConsumption(FuelType.GASOLINE, 11.0)

        assertEquals(MeasuredCell.InUse(11.0), measured(updated, gasoline, FuelType.GASOLINE))
        assertTrue(consumptionBlock(updated, gasoline).useButtons().isEmpty())
    }

    @Test
    fun oneStretchAsksForAnother() {
        assertEquals(MeasuredCell.NeedsMore(11.0), measured(car, gasoline.take(2), FuelType.GASOLINE))
        assertTrue(consumptionBlock(car, gasoline.take(2)).useButtons().isEmpty())
    }

    @Test
    fun aFuelWithoutStretchStillNeedsMeasuring() {
        assertEquals(MeasuredCell.Missing, measured(car, gasoline, FuelType.ETHANOL))
    }

    @Test
    fun withoutAnyStretchTheColumnGivesWayToTheExplanation() {
        listOf(emptyList(), gasoline.take(1)).forEach { refuels ->
            val block = consumptionBlock(car, refuels)

            assertTrue(block.rows.all { it.measured == null })
            assertTrue(block.nothingMeasured)
        }
    }

    @Test
    fun whileLoadingOrAfterAFailureThereIsNoColumnAndNoMessage() {
        val block = consumptionBlock(car, null)

        assertTrue(block.rows.all { it.measured == null })
        assertFalse(block.nothingMeasured)
        assertTrue(block.discarded.isEmpty())
        assertEquals(listOf(7.0, 10.0), block.rows.map { it.registered })
    }

    @Test
    fun eachFuelOfTheEngineHasARow() {
        assertEquals(listOf(FuelType.ETHANOL, FuelType.GASOLINE), consumptionBlock(car, null).rows.map { it.type })

        val diesel = car.copy(engine = EngineType.DIESEL, consumption = Consumption.of())
        assertEquals(listOf(FuelType.DIESEL), consumptionBlock(diesel, null).rows.map { it.type })
        assertNull(consumptionBlock(diesel, null).rows.single().registered)
    }

    @Test
    fun stretchesOfAFuelTheEngineNoLongerTakesDoNotOpenTheColumn() {
        val block = consumptionBlock(car.copy(engine = EngineType.DIESEL), gasoline)

        assertNull(block.rows.single().measured)
        // Há trechos, só não deste motor: pedir para medir do zero seria falso.
        assertFalse(block.nothingMeasured)
    }

    @Test
    fun theBasisCountsOnlyTheStretchesInTheAverage() {
        val refuels = (0..6).map { refuel("2026-12-0${it + 1}", km = 10_000 + it * 440) }

        assertEquals(MeasurementBasis(stretches = 5, km = 2_200), consumptionBlock(car, refuels).useButtons().single().basis)
    }

    @Test
    fun twoReadyFuelsGetOneButtonEachThatSaysWhichOne() {
        val buttons = consumptionBlock(car, gasoline + ethanolStretches()).useButtons()

        assertEquals(listOf(FuelType.ETHANOL, FuelType.GASOLINE), buttons.map { it.type })
        assertTrue(buttons.all { it.namesFuel })
    }

    @Test
    fun discardedStretchesComeEvenWithoutAnyMeasurement() {
        val block = consumptionBlock(car, listOf(refuel("2026-12-01", km = 10_000), refuel("2026-12-05", km = 9_000)))

        assertTrue(block.nothingMeasured)
        assertEquals(1, block.discarded.size)
    }
}
