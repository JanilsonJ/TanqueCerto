package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.withKmPerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeShortcutTest {
    private val flex = Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3))
    private val moto = Vehicle("cg", "CG 160", EngineType.GASOLINE, Consumption.of(gasoline = 40.0))

    private val both = prices(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190)
    private val onlyGasoline = prices(Fuel.REGULAR to 6190)
    private val onlyDiesel = prices(Fuel.DIESEL to 5990)

    private fun prices(vararg prices: Pair<Fuel, Int>) =
        FuelPrices(prices.associate { it.first to PricePerLiter(it.second) })

    private fun needs(car: Vehicle?, prices: FuelPrices?) =
        HomeShortcut.entries.associateWith { missingFor(it, car, prices) }.filterValues { it != null }

    @Test
    fun withEverythingNoShortcutIsBlocked() {
        assertEquals(emptyMap<HomeShortcut, ShortcutNeed>(), needs(flex, both))
        assertEquals(emptyMap<HomeShortcut, ShortcutNeed>(), needs(moto, onlyGasoline))
    }

    @Test
    fun withoutAVehicleOnlyThePriceHistoryOpens() {
        val blocked = HomeShortcut.entries.minus(HomeShortcut.PRICE_HISTORY).associateWith { ShortcutNeed.VEHICLE }

        assertEquals(blocked, needs(null, null))
        assertEquals(blocked, needs(null, both))
    }

    @Test
    fun theCalculatorsNeedPrices() {
        val blocked = listOf(HomeShortcut.BUDGET, HomeShortcut.MONTHLY, HomeShortcut.DETOUR)
            .associateWith { ShortcutNeed.PRICES }

        assertEquals(blocked, needs(flex, null))
        // Preço de um combustível que o motor não usa não serve.
        assertEquals(blocked, needs(flex, onlyDiesel))
        assertEquals(blocked, needs(moto, prices(Fuel.ETHANOL to 4090)))
    }

    @Test
    fun onlyTheDetourNeedsBothPricesOfAFlex() {
        assertEquals(mapOf(HomeShortcut.DETOUR to ShortcutNeed.PRICES), needs(flex, onlyGasoline))
    }

    @Test
    fun onlyTheDetourNeedsTheConsumption() {
        val incomplete = flex.withKmPerLiter(FuelType.ETHANOL, null)

        assertEquals(mapOf(HomeShortcut.DETOUR to ShortcutNeed.CONSUMPTION), needs(incomplete, both))
    }

    @Test
    fun pricesAreAskedBeforeTheConsumption() {
        val incomplete = flex.withKmPerLiter(FuelType.ETHANOL, null)

        assertEquals(ShortcutNeed.PRICES, missingFor(HomeShortcut.DETOUR, incomplete, null))
        assertEquals(ShortcutNeed.PRICES, missingFor(HomeShortcut.DETOUR, incomplete, onlyGasoline))
        assertEquals(ShortcutNeed.CONSUMPTION, missingFor(HomeShortcut.DETOUR, incomplete, both))
    }

    @Test
    fun aTieDoesNotBlockTheDetour() {
        // Mesmo custo por km: 9,3 e 13,3 km/L.
        val tie = prices(Fuel.ETHANOL to 4650, Fuel.REGULAR to 6650)

        assertNull(missingFor(HomeShortcut.DETOUR, flex, tie))
    }
}
