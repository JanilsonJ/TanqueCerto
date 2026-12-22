package com.tanquecerto.app.ui.common

import android.content.Context
import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelType

/**
 * "Gasolina comum: R$ 0,45 por km" ou, com dois preços, "Gasolina: de R$ 0,45 a R$ 0,48 por km". A
 * faixa informa sem apontar um vencedor.
 */
fun Context.singleFuelTitle(ranking: List<FuelCost>): String {
    val costs = Formatters.costsPerKm(ranking.map { it.costPerKm })
    val fuel = ranking.first().fuel
    val name = getString(if (ranking.size == 1) fuel.fullName else fuel.type.fullName)
    return if (costs.first() == costs.last()) {
        getString(R.string.verdict_single_fuel, name, costs.first())
    } else {
        getString(R.string.verdict_single_fuel_range, name, costs.first(), costs.last())
    }
}

/** O cuidado que acompanha o custo, quando há um. */
@StringRes
fun singleFuelNote(ranking: List<FuelCost>): Int? {
    val fuels = ranking.map { it.fuel }
    return when (fuels.first().type) {
        FuelType.GASOLINE -> R.string.single_fuel_note_gasoline.takeIf { fuels.size > 1 }
        FuelType.DIESEL -> R.string.single_fuel_note_diesel.takeIf { Fuel.DIESEL in fuels }
        // Há um etanol só, e nenhum motor que use apenas ele.
        FuelType.ETHANOL -> null
    }
}
