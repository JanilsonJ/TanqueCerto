package com.tanquecerto.app.launcherwidget

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.carCutoff
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * De quando e de onde é o preço. A data é absoluta: ninguém redesenha o widget à meia-noite, e um
 * "hoje" desenhado ontem seria mentira.
 */
data class PriceOrigin(val readAt: LocalDateTime, val source: ReadingSource, val appPackage: String?)

/** O que o widget da tela inicial responde para o veículo em uso. */
sealed interface LauncherWidgetState {
    data object NoVehicle : LauncherWidgetState

    data class MissingConsumption(val vehicle: Vehicle, val types: Set<FuelType>) : LauncherWidgetState

    /** Falta o preço de que a resposta depende: o da gasolina no flex, o do único combustível nos demais. */
    data class MissingPrice(val vehicle: Vehicle, val type: FuelType) : LauncherWidgetState

    /** Até quanto pagar no etanol, com a gasolina ao último preço conhecido. */
    data class EthanolLimit(
        val vehicle: Vehicle,
        val limit: PricePerLiter,
        val gasoline: Fuel,
        val gasolinePrice: PricePerLiter,
        val origin: PriceOrigin
    ) : LauncherWidgetState

    /** Motor de um tipo só: não há limite, há o custo de rodar. */
    data class RunningCost(
        val vehicle: Vehicle,
        val ranking: List<FuelCost>,
        val origin: PriceOrigin
    ) : LauncherWidgetState
}

/**
 * Tudo aqui parte do preço da bomba: o cashback é do posto da última leitura, e o widget serve de
 * referência para qualquer posto.
 */
fun launcherWidgetState(vehicle: Vehicle?, reading: LastReading?, zone: ZoneId): LauncherWidgetState {
    if (vehicle == null) return LauncherWidgetState.NoVehicle
    return when (val cutoff = carCutoff(vehicle)) {
        is CarCutoff.Missing -> LauncherWidgetState.MissingConsumption(vehicle, cutoff.types)
        is CarCutoff.Known -> ethanolLimit(vehicle, reading, zone)
        is CarCutoff.SingleFuel -> runningCost(vehicle, cutoff.type, reading, zone)
    }
}

private fun ethanolLimit(vehicle: Vehicle, reading: LastReading?, zone: ZoneId): LauncherWidgetState {
    val gasoline = reading?.prices?.referenceGasoline
        ?: return LauncherWidgetState.MissingPrice(vehicle, FuelType.GASOLINE)
    val price = reading.prices.byFuel.getValue(gasoline)
    val limit = requireNotNull(FuelComparator.maxEthanolPrice(vehicle, price)) { "Corte conhecido sem consumo" }
    return LauncherWidgetState.EthanolLimit(vehicle, limit, gasoline, price, originOf(reading, zone))
}

private fun runningCost(
    vehicle: Vehicle,
    type: FuelType,
    reading: LastReading?,
    zone: ZoneId
): LauncherWidgetState {
    val prices = FuelPrices(reading?.prices?.byFuel.orEmpty()).acceptedBy(vehicle.engine)
    if (reading == null || prices.isEmpty) return LauncherWidgetState.MissingPrice(vehicle, type)
    // Com preço, consumo e um tipo só, a comparação é sempre o custo de rodar.
    val comparison = FuelComparator.compare(prices, vehicle) as Comparison.SingleFuel
    return LauncherWidgetState.RunningCost(vehicle, comparison.ranking, originOf(reading, zone))
}

private fun originOf(reading: LastReading, zone: ZoneId) = PriceOrigin(
    readAt = Instant.ofEpochMilli(reading.readAtMillis).atZone(zone).toLocalDateTime(),
    source = reading.source,
    appPackage = reading.appPackage
)
