package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.NumberInput

enum class PriceError { MISSING_ETHANOL, MISSING_GASOLINE, OUT_OF_RANGE }

/** O que está escrito na gaveta "Comparar preços". */
data class CompareForm(private val texts: Map<Fuel, String>) {
    private fun text(fuel: Fuel) = texts[fuel].orEmpty().trim()

    /** Erro de formato de um campo preenchido; campo vazio não é erro de formato. */
    fun formatError(fuel: Fuel): PriceError? =
        PriceError.OUT_OF_RANGE.takeIf { text(fuel).isNotEmpty() && NumberInput.parsePrice(text(fuel)) == null }

    /** Etanol e ao menos uma gasolina. A falta das duas é apontada na comum. */
    fun errors(): Map<Fuel, PriceError> = Fuel.entries.mapNotNull { fuel ->
        val error = formatError(fuel) ?: when {
            fuel == Fuel.ETHANOL && text(fuel).isEmpty() -> PriceError.MISSING_ETHANOL
            fuel == Fuel.REGULAR && text(Fuel.REGULAR).isEmpty() && text(Fuel.PREMIUM).isEmpty() ->
                PriceError.MISSING_GASOLINE
            else -> null
        }
        error?.let { fuel to it }
    }.toMap()

    /** Nulo enquanto houver erro. */
    fun prices(): FuelPrices? {
        if (errors().isNotEmpty()) return null
        return FuelPrices(
            Fuel.entries.mapNotNull { fuel -> NumberInput.parsePrice(text(fuel))?.let { fuel to it } }.toMap()
        )
    }
}
