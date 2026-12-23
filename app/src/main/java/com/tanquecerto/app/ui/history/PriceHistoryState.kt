package com.tanquecerto.app.ui.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PricePoint
import com.tanquecerto.app.domain.history.PriceTrend
import com.tanquecerto.app.domain.history.TrendAverage
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.readingMoment
import java.time.ZoneId

/** O que o Histórico de preços mostra depois de ler o banco. */
sealed interface PriceHistoryState {
    /** Se há algum preço no banco, mesmo que nenhum apareça na lista. */
    val canDelete: Boolean

    data class Empty(override val canDelete: Boolean) : PriceHistoryState

    data class Prices(
        /** Os do motor em uso, na ordem do seletor. */
        val fuels: List<Fuel>,
        val card: FuelCard,
        /** Tudo o que está guardado, da mais nova à mais antiga, de qualquer combustível. */
        val comparisons: List<ComparisonRow>
    ) : PriceHistoryState {
        override val canDelete: Boolean get() = true
    }
}

/** O cartão do combustível escolhido. */
sealed interface FuelCard {
    val fuel: Fuel

    data class NoPrice(override val fuel: Fuel) : FuelCard

    /** Só há preço de antes do período do gráfico. */
    data class Outdated(override val fuel: Fuel, val last: LastPrice) : FuelCard

    data class Recent(
        override val fuel: Fuel,
        val last: LastPrice,
        val average: TrendAverage?,
        val lowest: PricePerLiter,
        val highest: PricePerLiter,
        /** `null` com preços de um dia só. */
        val chart: PriceChart?
    ) : FuelCard
}

data class LastPrice(val price: PricePerLiter, val moment: ReadingMoment)

data class ComparisonRow(
    val id: String,
    val moment: ReadingMoment,
    val source: ReadingSource,
    /** Só no que foi lido da tela; nulo se o app não está mais instalado. */
    val appName: String?,
    /** Na ordem de [Fuel]. */
    val prices: List<RowPrice>
)

data class RowPrice(val fuel: Fuel, val price: PricePerLiter, val best: Boolean)

data class PriceHistoryInput(
    /** Da mais nova à mais antiga. */
    val comparisons: List<PriceComparison>,
    /** As leituras da média por app, que podem ser mais antigas que a primeira comparação. */
    val hasReadings: Boolean,
    /** Por pacote; os que não estão instalados ficam de fora. */
    val appNames: Map<String, String>,
    val vehicle: Vehicle?,
    /** O escolhido no seletor; `null` antes de a pessoa escolher. */
    val fuel: Fuel?,
    val nowMillis: Long,
    val zone: ZoneId
)

fun priceHistoryState(input: PriceHistoryInput): PriceHistoryState {
    if (input.comparisons.isEmpty()) return PriceHistoryState.Empty(canDelete = input.hasReadings)
    val fuels = input.vehicle.engineOrFlex.fuels
    // O escolhido pode não servir ao carro que passou a ser o em uso.
    val fuel = input.fuel?.takeIf { it in fuels } ?: fuels.first()
    return PriceHistoryState.Prices(
        fuels = fuels,
        card = fuelCard(fuel, input),
        comparisons = input.comparisons.map { row(it, input) }
    )
}

private fun fuelCard(fuel: Fuel, input: PriceHistoryInput): FuelCard {
    fun last(point: PricePoint) =
        LastPrice(point.price, readingMoment(point.atMillis, input.nowMillis, input.zone))
    return when (val trend = PriceTrend.of(fuel, input.comparisons, input.nowMillis, input.zone)) {
        PriceTrend.NoPrice -> FuelCard.NoPrice(fuel)
        is PriceTrend.Outdated -> FuelCard.Outdated(fuel, last(trend.last))
        is PriceTrend.Recent -> FuelCard.Recent(
            fuel = fuel,
            last = last(trend.last),
            average = trend.average,
            lowest = trend.lowest,
            highest = trend.highest,
            chart = priceChart(trend)
        )
    }
}

private fun row(comparison: PriceComparison, input: PriceHistoryInput) = ComparisonRow(
    id = comparison.id,
    moment = readingMoment(comparison.atMillis, input.nowMillis, input.zone),
    source = comparison.source,
    // O que a pessoa corrigiu no cartão guarda o app, mas os preços são os que ela digitou.
    appName = comparison.appPackage?.takeIf { comparison.source == ReadingSource.SCREEN }?.let(input.appNames::get),
    prices = Fuel.entries.mapNotNull { fuel ->
        comparison.prices[fuel]?.let { RowPrice(fuel, it, best = fuel == comparison.best) }
    }
)
