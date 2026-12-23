package com.tanquecerto.app.ui.home

import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.os.bundleOf
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.Vehicle

/** Os atalhos do Início, na ordem da grade. Aparecem sempre: o que falta é dito depois do toque. */
enum class HomeShortcut(@param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    REFUEL(R.string.refuel_new_title, R.drawable.ic_pump),
    PRICE_HISTORY(R.string.price_history_title, R.drawable.ic_chart),
    TRIP(R.string.trip_title, R.drawable.ic_route),
    BUDGET(R.string.home_shortcut_budget, R.drawable.ic_gauge),
    MONTHLY(R.string.monthly_title, R.drawable.ic_calendar),
    DETOUR(R.string.home_shortcut_detour, R.drawable.ic_detour);

    fun toBundle(): Bundle = bundleOf(KEY to name)

    companion object {
        private const val KEY = "shortcut"

        /** O de [toBundle], ou nulo em um pedido que não veio de atalho. */
        fun from(bundle: Bundle): HomeShortcut? = bundle.getString(KEY)?.let(::valueOf)
    }
}

/** O que falta para abrir um atalho. */
enum class ShortcutNeed { VEHICLE, PRICES, CONSUMPTION }

/**
 * O primeiro item que falta para abrir o [shortcut] com o carro em uso e os últimos preços, ou nulo se
 * não falta nada. Resolvido um, pode ainda faltar outro.
 */
fun missingFor(shortcut: HomeShortcut, car: Vehicle?, prices: FuelPrices?): ShortcutNeed? = when (shortcut) {
    HomeShortcut.PRICE_HISTORY -> null
    HomeShortcut.REFUEL, HomeShortcut.TRIP -> ShortcutNeed.VEHICLE.takeIf { car == null }
    // Sem o consumo as duas abrem: cada linha diz que ele falta, e "Quanto rodo" ainda mostra os litros.
    HomeShortcut.BUDGET, HomeShortcut.MONTHLY -> when {
        car == null -> ShortcutNeed.VEHICLE
        prices == null || prices.acceptedBy(car.engine).isEmpty -> ShortcutNeed.PRICES
        else -> null
    }
    HomeShortcut.DETOUR -> when {
        car == null -> ShortcutNeed.VEHICLE
        prices == null -> ShortcutNeed.PRICES
        else -> missingToCompare(prices, car)
    }
}

/** O desvio parte do custo por km: precisa da comparação inteira e, no flex, dos dois preços. */
private fun missingToCompare(prices: FuelPrices, car: Vehicle): ShortcutNeed? =
    when (FuelComparator.compare(prices, car)) {
        is Comparison.Winner, is Comparison.Tie, is Comparison.SingleFuel -> null
        is Comparison.MissingPrice, Comparison.NoPrices -> ShortcutNeed.PRICES
        is Comparison.MissingConsumption -> ShortcutNeed.CONSUMPTION
        is Comparison.Estimate -> ShortcutNeed.VEHICLE
    }
