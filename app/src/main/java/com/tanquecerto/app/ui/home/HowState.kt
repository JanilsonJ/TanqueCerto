package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle

/** O consumo que entrou na conta e de onde ele veio. */
sealed interface ConsumptionSource {
    val type: FuelType

    /** Tabela do Inmetro, usado como está. */
    data class Table(override val type: FuelType, val kmPerLiter: Double) : ConsumptionSource

    /** Gasolina da tabela, corrigida pela mistura do posto. */
    data class Adjusted(override val type: FuelType, val tableKmPerLiter: Double, val pumpKmPerLiter: Double) :
        ConsumptionSource

    /** Informado pela pessoa: usado sem correção. */
    data class Typed(override val type: FuelType, val kmPerLiter: Double) : ConsumptionSource
}

sealed interface Explanation {
    /** [tankInformed] é falso quando a conta usou o tanque padrão. */
    data class ByCar(
        val consumption: List<ConsumptionSource>,
        val costs: List<FuelCost>,
        val tankLiters: Int,
        val tankInformed: Boolean,
        val tie: Boolean
    ) : Explanation

    /** Sem carro: [ratio] contra o limite [limit]. */
    data class ByRule(val ratio: Double, val limit: Double) : Explanation
}

/** `null` quando não houve conta a explicar. */
fun explain(comparison: Comparison, car: Vehicle?): Explanation? = when (comparison) {
    is Comparison.Winner -> car?.let { byCar(it, comparison.ranking, tie = false) }
    is Comparison.Tie -> car?.let { byCar(it, comparison.ranking, tie = true) }
    is Comparison.Estimate -> Explanation.ByRule(comparison.ratio, FuelRules.ETHANOL_RULE_OF_THUMB)
    is Comparison.MissingPrice, is Comparison.MissingConsumption, Comparison.NoPrices -> null
}

private fun byCar(car: Vehicle, costs: List<FuelCost>, tie: Boolean) = Explanation.ByCar(
    consumption = FuelType.entries.map { source(car, it) },
    costs = costs,
    tankLiters = car.tankLiters ?: FuelRules.DEFAULT_TANK_LITERS,
    tankInformed = car.tankLiters != null,
    tie = tie
)

private fun source(car: Vehicle, type: FuelType): ConsumptionSource {
    val saved = requireNotNull(car.kmPerLiter(type)) { "Comparação sem consumo" }
    val used = requireNotNull(car.pumpKmPerLiter(type))
    return when {
        car.usage == null -> ConsumptionSource.Typed(type, saved)
        used != saved -> ConsumptionSource.Adjusted(type, saved, used)
        else -> ConsumptionSource.Table(type, saved)
    }
}
