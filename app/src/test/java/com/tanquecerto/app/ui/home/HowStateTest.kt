package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HowStateTest {
    private val prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4090), Fuel.REGULAR to PricePerLiter(6290)))
    private val typed = Vehicle("a", "Carro", EngineType.FLEX, Consumption.of(ethanol = 9.0, gasoline = 13.0))

    private fun explanation(car: Vehicle?) = explain(FuelComparator.compare(prices, car), car)

    /** Sem vencedor não há valor por tanque, então o tanque não entra na explicação. */
    @Test
    fun oneFuelTypeIsExplainedWithoutTheTank() {
        val gasoline = typed.copy(engine = EngineType.GASOLINE)

        val result = explanation(gasoline) as Explanation.ByCar

        assertEquals(listOf(ConsumptionSource.Typed(FuelType.GASOLINE, 13.0)), result.consumption)
        assertEquals(listOf(Fuel.REGULAR), result.costs.map { it.fuel })
        assertNull(result.tank)
    }

    @Test
    fun typedConsumptionIsUsedAsIsWithDefaultTank() {
        val result = explanation(typed) as Explanation.ByCar

        assertEquals(
            listOf(ConsumptionSource.Typed(FuelType.ETHANOL, 9.0), ConsumptionSource.Typed(FuelType.GASOLINE, 13.0)),
            result.consumption
        )
        assertEquals(TankUsed(VehicleKind.CAR.defaultTankLiters, informed = false), result.tank)
    }

    @Test
    fun tableGasolineIsReportedAsAdjusted() {
        val result = explanation(typed.copy(usage = UsageProfile.CITY, tankLiters = 44)) as Explanation.ByCar

        assertEquals(
            listOf(
                ConsumptionSource.Table(FuelType.ETHANOL, 9.0),
                ConsumptionSource.Adjusted(FuelType.GASOLINE, 13.0, 13.0 * FuelRules.PUMP_GASOLINE_YIELD)
            ),
            result.consumption
        )
        assertEquals(TankUsed(44, informed = true), result.tank)
    }

    @Test
    fun withoutCarExplainsTheRule() {
        val result = explanation(null) as Explanation.ByRule

        assertEquals(4090.0 / 6290.0, result.ratio, 1e-9)
        assertEquals(FuelRules.ETHANOL_RULE_OF_THUMB, result.limit, 0.0)
    }

    @Test
    fun nothingToExplainWithoutBothPrices() {
        val onlyEthanol = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4090)))

        assertNull(explain(FuelComparator.compare(onlyEthanol, typed), typed))
    }
}
