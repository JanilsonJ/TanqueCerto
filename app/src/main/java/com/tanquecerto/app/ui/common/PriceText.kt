package com.tanquecerto.app.ui.common

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceLevel

/** "R$ 6,19 o litro", ou "R$ 6,19 o litro, cashback de R$ 0,20": o da bomba e o que volta, sem somar os dois. */
fun Context.pumpPriceText(price: PricePerLiter, cashback: PricePerLiter?): String = listOfNotNull(
    getString(R.string.home_price_per_liter, Formatters.price(price)),
    cashback?.let(::cashbackText)
).joinToString(", ")

fun Context.cashbackText(cashback: PricePerLiter): String = getString(R.string.cashback_of, Formatters.price(cashback))

/** Diz que a média é do app: o TanqueCerto não sabe de que posto é cada preço. */
fun Context.priceLevelText(fuel: Fuel, assessment: PriceAssessment.Known): String = resources.getQuantityString(
    when (assessment.level) {
        PriceLevel.BELOW -> R.plurals.price_level_below
        PriceLevel.AVERAGE -> R.plurals.price_level_average
        PriceLevel.ABOVE -> R.plurals.price_level_above
    },
    assessment.readings,
    getString(fuel.fullName),
    // A média costuma cair no milésimo, que aqui não diz nada.
    Formatters.money(assessment.average.reais),
    assessment.readings
)
