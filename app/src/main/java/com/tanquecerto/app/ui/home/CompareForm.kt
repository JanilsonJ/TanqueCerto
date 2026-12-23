package com.tanquecerto.app.ui.home

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.basicFuel
import com.tanquecerto.app.domain.history.CashbackInput
import com.tanquecerto.app.domain.history.RefuelInput
import com.tanquecerto.app.domain.history.localDay
import java.time.ZoneId

sealed interface PriceError {
    /** Nenhum preço do tipo foi preenchido. */
    data class Missing(val type: FuelType) : PriceError

    data object OutOfRange : PriceError
}

enum class CashbackError {
    FORMAT,
    NOT_BELOW_PRICE,

    /** O combustível está sem preço: não há do que descontar. */
    NO_PRICE
}

/** O que está escrito na gaveta "Comparar preços", que só tem os campos do [engine]. */
data class CompareForm(
    private val texts: Map<Fuel, String>,
    private val engine: EngineType,
    private val cashbackTexts: Map<Fuel, String> = emptyMap()
) {
    private fun text(fuel: Fuel) = texts[fuel].orEmpty().trim()

    private fun cashback(fuel: Fuel, price: PricePerLiter?): CashbackInput =
        RefuelInput.parseCashback(cashbackTexts[fuel].orEmpty(), price)

    /** Erro de formato de um campo preenchido; campo vazio não é erro de formato. */
    fun formatError(fuel: Fuel): PriceError? =
        PriceError.OutOfRange.takeIf { text(fuel).isNotEmpty() && NumberInput.parsePrice(text(fuel)) == null }

    /** Ao menos um preço de cada tipo. A falta é apontada no combustível básico: na comum, por exemplo. */
    fun errors(): Map<Fuel, PriceError> = engine.fuels.mapNotNull { fuel ->
        val typeIsEmpty = engine.fuels.none { it.type == fuel.type && text(it).isNotEmpty() }
        val error = formatError(fuel)
            ?: PriceError.Missing(fuel.type).takeIf { typeIsEmpty && fuel == fuel.type.basicFuel }
        error?.let { fuel to it }
    }.toMap()

    fun cashbackErrors(): Map<Fuel, CashbackError> = engine.fuels.mapNotNull { fuel ->
        cashbackError(fuel)?.let { fuel to it }
    }.toMap()

    fun cashbackError(fuel: Fuel): CashbackError? = when (cashback(fuel, price = null)) {
        CashbackInput.None -> null
        CashbackInput.Invalid -> CashbackError.FORMAT
        is CashbackInput.PerLiter -> {
            val price = NumberInput.parsePrice(text(fuel))
            when {
                text(fuel).isEmpty() -> CashbackError.NO_PRICE
                // O preço errado já tem a própria mensagem.
                price != null && cashback(fuel, price) == CashbackInput.Invalid -> CashbackError.NOT_BELOW_PRICE
                else -> null
            }
        }
    }

    /** Nulo enquanto houver erro. */
    fun prices(): FuelPrices? {
        if (errors().isNotEmpty() || cashbackErrors().isNotEmpty()) return null
        val prices = engine.fuels.mapNotNull { fuel -> NumberInput.parsePrice(text(fuel))?.let { fuel to it } }.toMap()
        return FuelPrices(
            prices,
            prices.mapNotNull { (fuel, price) ->
                (cashback(fuel, price) as? CashbackInput.PerLiter)?.let { fuel to it.value }
            }.toMap()
        )
    }
}

/**
 * A leitura que passa a valer com os preços do formulário; `null` se a [last] continua valendo, porque
 * é do mesmo dia e nada mudou. Em outro dia, mandar os mesmos preços é confirmá-los agora.
 *
 * Pôr ou tirar só o cashback não torna "digitados agora" os preços da [last], que continuam com o app
 * e a hora deles.
 */
fun readingWith(
    prices: FuelPrices,
    last: LastReading?,
    engine: EngineType,
    nowMillis: Long,
    zone: ZoneId
): LastReading? {
    val typed = LastReading(prices, nowMillis, null, ReadingSource.TYPED)
    val before = last?.prices?.acceptedBy(engine)
    if (last == null || before?.byFuel != prices.byFuel) return typed
    if (before.cashback == prices.cashback) {
        return typed.takeIf { localDay(last.readAtMillis, zone) != localDay(nowMillis, zone) }
    }
    val others = last.prices.cashback.filterKeys { it !in engine.fuels }
    return last.copy(prices = last.prices.copy(cashback = others + prices.cashback))
}
