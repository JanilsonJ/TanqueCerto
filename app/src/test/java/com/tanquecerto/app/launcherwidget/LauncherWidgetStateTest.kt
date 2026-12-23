package com.tanquecerto.app.launcherwidget

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.withKmPerLiter
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherWidgetStateTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val readAt = LocalDateTime.of(2026, 12, 20, 8, 42)
    private val flex = Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
    private val gasolineCar = Vehicle("up", "Up", EngineType.GASOLINE, Consumption.of(gasoline = 10.0))

    private fun reading(vararg prices: Pair<Fuel, Int>, source: ReadingSource = ReadingSource.SCREEN) = LastReading(
        FuelPrices(prices.associate { it.first to PricePerLiter(it.second) }),
        readAt.atZone(zone).toInstant().toEpochMilli(),
        "br.rede".takeIf { source == ReadingSource.SCREEN },
        source
    )

    private fun state(vehicle: Vehicle?, reading: LastReading?) = launcherWidgetState(vehicle, reading, zone)

    @Test
    fun withoutVehicleThePricesDoNotMatter() {
        assertEquals(LauncherWidgetState.NoVehicle, state(null, reading(Fuel.REGULAR to 6190)))
    }

    @Test
    fun flexShowsHowMuchEthanolIsWorthAtTheLastGasolinePrice() {
        val expected = LauncherWidgetState.EthanolLimit(
            vehicle = flex,
            // 6,19 x 0,7 = 4,333: o limite desce para o centavo.
            limit = PricePerLiter(4330),
            gasoline = Fuel.REGULAR,
            gasolinePrice = PricePerLiter(6190),
            origin = PriceOrigin(readAt, ReadingSource.SCREEN, "br.rede")
        )

        assertEquals(expected, state(flex, reading(Fuel.ETHANOL to 4990, Fuel.REGULAR to 6190, Fuel.PREMIUM to 6390)))
    }

    @Test
    fun premiumIsTheBaseOnlyWithoutTheRegular() {
        val limit = state(flex, reading(Fuel.PREMIUM to 6000)) as LauncherWidgetState.EthanolLimit

        assertEquals(Fuel.PREMIUM, limit.gasoline)
        assertEquals(PricePerLiter(4200), limit.limit)
    }

    @Test
    fun flexWithoutAGasolinePriceAsksForIt() {
        val missing = LauncherWidgetState.MissingPrice(flex, FuelType.GASOLINE)

        assertEquals(missing, state(flex, null))
        assertEquals(missing, state(flex, reading(Fuel.ETHANOL to 4090, Fuel.DIESEL to 5990)))
    }

    @Test
    fun missingConsumptionComesBeforeTheMissingPrice() {
        val car = flex.withKmPerLiter(FuelType.ETHANOL, null)

        assertEquals(LauncherWidgetState.MissingConsumption(car, setOf(FuelType.ETHANOL)), state(car, null))
    }

    @Test
    fun singleTypeEngineShowsTheCostPerKmOfItsOwnFuels() {
        val cost = state(
            gasolineCar,
            reading(Fuel.ETHANOL to 4090, Fuel.PREMIUM to 6500, Fuel.REGULAR to 6000, source = ReadingSource.TYPED)
        ) as LauncherWidgetState.RunningCost

        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), cost.ranking.map { it.fuel })
        assertEquals(0.60, cost.ranking.first().costPerKm, 0.0001)
        assertEquals(PriceOrigin(readAt, ReadingSource.TYPED, null), cost.origin)
    }

    @Test
    fun theCashbackOfTheLastStationIsLeftOut() {
        val pump = reading(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6000)
        val withCashback = pump.copy(
            prices = pump.prices.copy(cashback = mapOf(Fuel.REGULAR to PricePerLiter(300)))
        )

        assertEquals(PricePerLiter(4200), (state(flex, withCashback) as LauncherWidgetState.EthanolLimit).limit)
        assertEquals(state(flex, pump), state(flex, withCashback))
        assertEquals(state(gasolineCar, pump), state(gasolineCar, withCashback))
    }

    @Test
    fun singleTypeEngineWithoutAUsablePriceAsksForItsOwnFuel() {
        val diesel = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption(mapOf(FuelType.DIESEL to 9.0)))

        assertEquals(
            LauncherWidgetState.MissingPrice(diesel, FuelType.DIESEL),
            state(diesel, reading(Fuel.REGULAR to 6190))
        )
        assertTrue(state(gasolineCar, null) is LauncherWidgetState.MissingPrice)
    }
}
