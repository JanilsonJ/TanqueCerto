package com.tanquecerto.app.ui.common

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.PricePerLiter

/** "R$ 6,19 o litro", ou "R$ 6,19 o litro, cashback de R$ 0,20": o da bomba e o que volta, sem somar os dois. */
fun Context.pumpPriceText(price: PricePerLiter, cashback: PricePerLiter?): String = listOfNotNull(
    getString(R.string.home_price_per_liter, Formatters.price(price)),
    cashback?.let(::cashbackText)
).joinToString(", ")

fun Context.cashbackText(cashback: PricePerLiter): String = getString(R.string.cashback_of, Formatters.price(cashback))
