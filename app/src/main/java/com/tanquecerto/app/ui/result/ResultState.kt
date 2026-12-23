package com.tanquecerto.app.ui.result

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.history.toComparison
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.ui.home.ReadingOrigin
import com.tanquecerto.app.ui.home.readingMoment
import java.time.ZoneId

/** O botão cheio da tela: registrar o abastecimento ou o que falta para haver resultado. */
enum class NextStep { REFUEL, REGISTER_CAR, COMPLETE_PRICES, FILL_CONSUMPTION }

sealed interface ResultState {
    /** Não há preços guardados. */
    data object Empty : ResultState

    data class Comparing(
        /** Nulo na estimativa, que é de quem não tem carro. */
        val carId: String?,
        val comparison: Comparison,
        /** Só os que servem ao motor; a leitura pode não ter nenhum. */
        val prices: FuelPrices,
        /** Como está o preço do primeiro da lista; nulo quando não cabe dizer. */
        val level: PriceAssessment?,
        val origin: ReadingOrigin,
        val nextStep: NextStep,
        /** Nulo enquanto o histórico não chega ou se ele não abriu: a tela só afirma o que sabe. */
        val inHistory: Boolean?
    ) : ResultState
}

/** Tudo que o Resultado mostra, já lido do aparelho. */
data class ResultInput(
    val car: Vehicle?,
    val reading: LastReading?,
    /** Nome do app de onde veio a leitura; nulo se digitada, desinstalado ou ainda carregando. */
    val readingAppName: String?,
    /** Os preços já lidos no app da leitura; nulo enquanto não chegam. */
    val pastPrices: List<PriceReading>?,
    /** As comparações guardadas; nulo enquanto não chegam. */
    val comparisons: List<PriceComparison>?,
    val nowMillis: Long,
    val zone: ZoneId
)

fun resultState(input: ResultInput): ResultState {
    val reading = input.reading ?: return ResultState.Empty
    val comparison = FuelComparator.compare(reading.prices, input.car)
    return ResultState.Comparing(
        carId = input.car?.id,
        comparison = comparison,
        prices = reading.prices.acceptedBy(input.car.engineOrFlex),
        level = priceLevel(comparison, reading, input),
        origin = ReadingOrigin(
            source = reading.source,
            moment = readingMoment(reading.readAtMillis, input.nowMillis, input.zone),
            appName = input.readingAppName.takeIf { reading.source == ReadingSource.SCREEN }
        ),
        nextStep = when (comparison) {
            is Comparison.Winner, is Comparison.Tie, is Comparison.SingleFuel -> NextStep.REFUEL
            is Comparison.Estimate -> NextStep.REGISTER_CAR
            is Comparison.MissingPrice -> NextStep.COMPLETE_PRICES
            is Comparison.MissingConsumption -> NextStep.FILL_CONSUMPTION
            Comparison.NoPrices -> return ResultState.Empty
        },
        inHistory = input.comparisons?.let { isInHistory(reading, input.car, it) }
    )
}

/**
 * Se o que está na tela é uma das [comparisons] guardadas. Vale o que serve ao motor de agora: com
 * outro veículo em uso, os preços comparados podem não ser os que foram guardados.
 */
private fun isInHistory(reading: LastReading, car: Vehicle?, comparisons: List<PriceComparison>): Boolean {
    // O id não entra na conta: a leitura não guarda o do registro dela.
    val shown = reading.toComparison(id = "shown", car) ?: return false
    return comparisons.any(shown::isSameReadingAs)
}

/** No empate não há um recomendado para avaliar, e preço digitado ou de um print não diz de que app é. */
private fun priceLevel(comparison: Comparison, reading: LastReading, input: ResultInput): PriceAssessment? {
    val best = when (comparison) {
        is Comparison.Winner -> comparison.ranking.first()
        is Comparison.SingleFuel -> comparison.ranking.first()
        is Comparison.Tie, is Comparison.Estimate, is Comparison.MissingPrice, is Comparison.MissingConsumption,
        Comparison.NoPrices -> return null
    }
    val appPackage = when (reading.source) {
        ReadingSource.SCREEN -> reading.appPackage ?: return null
        ReadingSource.TYPED, ReadingSource.SCREENSHOT -> return null
    }
    val past = input.pastPrices ?: return null
    return PriceHistory.assess(
        PriceReading(appPackage, best.fuel, best.price, reading.readAtMillis), past, input.zone
    )
}
