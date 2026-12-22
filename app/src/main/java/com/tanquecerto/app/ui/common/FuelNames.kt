package com.tanquecerto.app.ui.common

import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel

/** "Etanol", "Gasolina comum" ou "Gasolina aditivada". */
@get:StringRes
val Fuel.fullName: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
    }
