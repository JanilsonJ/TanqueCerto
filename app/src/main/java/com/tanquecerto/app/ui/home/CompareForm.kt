package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.basicFuel

sealed interface PriceError {
    /** Nenhum preço do tipo foi preenchido. */
    data class Missing(val type: FuelType) : PriceError

    data object OutOfRange : PriceError
}

/** O que está escrito na gaveta "Comparar preços", que só tem os campos do [engine]. */
data class CompareForm(private val texts: Map<Fuel, String>, private val engine: EngineType) {
    private fun text(fuel: Fuel) = texts[fuel].orEmpty().trim()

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

    /** Nulo enquanto houver erro. */
    fun prices(): FuelPrices? {
        if (errors().isNotEmpty()) return null
        return FuelPrices(
            engine.fuels.mapNotNull { fuel -> NumberInput.parsePrice(text(fuel))?.let { fuel to it } }.toMap()
        )
    }
}
