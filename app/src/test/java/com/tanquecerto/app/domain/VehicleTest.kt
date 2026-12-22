package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleTest {
    private val table = Vehicle(
        id = "onix",
        name = "Onix",
        engine = EngineType.FLEX,
        consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3),
        usage = UsageProfile.CITY,
        city = Consumption.of(ethanol = 9.3, gasoline = 13.3),
        road = Consumption.of(ethanol = 11.4, gasoline = 16.5)
    )

    @Test
    fun eachEngineListsItsFuelsInDisplayOrder() {
        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), EngineType.FLEX.fuels)
        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), EngineType.GASOLINE.fuels)
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), EngineType.DIESEL.fuels)
    }

    @Test
    fun theKindComesFromTheBodyAndGivesTheDefaultTank() {
        assertEquals(VehicleKind.CAR, table.kind)
        assertEquals(50, table.tankOrDefaultLiters)

        val biz = table.copy(body = VehicleBody.SCOOTER)
        assertEquals(VehicleKind.MOTORCYCLE, biz.kind)
        assertEquals(12, biz.tankOrDefaultLiters)
        assertEquals(5, biz.copy(tankLiters = 5).tankOrDefaultLiters)
        VehicleKind.entries.forEach { assertTrue(it.name, it.defaultTankLiters in it.tankRange) }
    }

    @Test
    fun aFuelTheEngineDoesNotAcceptHasNoConsumption() {
        val gasoline = table.copy(engine = EngineType.GASOLINE)

        assertNull(gasoline.kmPerLiter(FuelType.ETHANOL))
        assertNull(gasoline.pumpKmPerLiter(FuelType.ETHANOL))
        assertNull(gasoline.cityPumpKmPerLiter(FuelType.ETHANOL))
        assertNull(gasoline.roadPumpKmPerLiter(FuelType.ETHANOL))
        assertNull(table.kmPerLiter(FuelType.DIESEL))
        assertEquals(13.3 * FuelRules.PUMP_GASOLINE_YIELD, gasoline.pumpKmPerLiter(FuelType.GASOLINE)!!, 1e-9)
    }

    @Test
    fun dieselFromTheTableIsNotCorrected() {
        val hilux = table.copy(
            engine = EngineType.DIESEL,
            consumption = Consumption.of(diesel = 9.5),
            city = Consumption.of(diesel = 9.5),
            road = Consumption.of(diesel = 11.5)
        )

        assertEquals(9.5, hilux.pumpKmPerLiter(FuelType.DIESEL)!!, 0.0)
        assertEquals(11.5, hilux.roadPumpKmPerLiter(FuelType.DIESEL)!!, 0.0)
    }

    @Test
    fun measuringEthanolKeepsTheGasolineResult() {
        val measured = table.withMeasuredConsumption(FuelType.ETHANOL, 8.456)

        assertEquals(8.46, measured.pumpKmPerLiter(FuelType.ETHANOL)!!, 0.0)
        assertNull(measured.usage)
        // Gravada já corrigida e com duas casas: o que se usa na conta é o mesmo de antes.
        assertEquals(table.pumpKmPerLiter(FuelType.GASOLINE)!!, measured.pumpKmPerLiter(FuelType.GASOLINE)!!, 0.005)
        assertEquals(measured.kmPerLiter(FuelType.GASOLINE), measured.pumpKmPerLiter(FuelType.GASOLINE))
    }

    @Test
    fun measuringGasolineIsNotCorrectedAndKeepsTheEthanol() {
        val measured = table.withMeasuredConsumption(FuelType.GASOLINE, 12.0)

        assertEquals(12.0, measured.pumpKmPerLiter(FuelType.GASOLINE)!!, 0.0)
        assertEquals(9.3, measured.pumpKmPerLiter(FuelType.ETHANOL)!!, 0.0)
    }

    @Test
    fun measuringTwiceOnlyChangesTheMeasuredFuel() {
        val once = table.withMeasuredConsumption(FuelType.ETHANOL, 8.4)
        val twice = once.withMeasuredConsumption(FuelType.ETHANOL, 8.6)

        assertEquals(once.kmPerLiter(FuelType.GASOLINE), twice.kmPerLiter(FuelType.GASOLINE))
        assertEquals(8.6, twice.kmPerLiter(FuelType.ETHANOL)!!, 0.0)
    }

    @Test
    fun aTypedValueWithMoreDecimalsIsNotRoundedByMeasuringTheOther() {
        val typed = table.copy(
            consumption = Consumption.of(ethanol = 9.305, gasoline = 13.333), usage = null, city = null, road = null
        )

        assertEquals(13.333, typed.withMeasuredConsumption(FuelType.ETHANOL, 9.0).kmPerLiter(FuelType.GASOLINE)!!, 0.0)
    }

    @Test
    fun tableRoutesStayAndKeepTheirCorrectionAfterMeasuring() {
        val measured = table.withMeasuredConsumption(FuelType.ETHANOL, 8.4)

        assertEquals(table.city to table.road, measured.city to measured.road)
        FuelType.entries.forEach {
            assertEquals(table.cityPumpKmPerLiter(it), measured.cityPumpKmPerLiter(it))
            assertEquals(table.roadPumpKmPerLiter(it), measured.roadPumpKmPerLiter(it))
        }
    }

    @Test
    fun measuringWorksWithoutTheOtherConsumption() {
        val alone = table.copy(consumption = Consumption(), usage = null)

        val measured = alone.withMeasuredConsumption(FuelType.ETHANOL, 9.0)

        assertEquals(Consumption.of(ethanol = 9.0), measured.consumption)
    }

    @Test
    fun refusesAFuelTheEngineDoesNotAccept() {
        assertThrows(IllegalArgumentException::class.java) { table.withMeasuredConsumption(FuelType.DIESEL, 10.0) }
    }
}
