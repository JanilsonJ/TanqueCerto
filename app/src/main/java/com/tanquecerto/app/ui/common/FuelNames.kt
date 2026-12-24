package com.tanquecerto.app.ui.common

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType

/** "Etanol", "Gasolina comum", "Diesel S10". */
@get:StringRes
val Fuel.fullName: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
        Fuel.DIESEL -> R.string.fuel_diesel
        Fuel.DIESEL_S10 -> R.string.fuel_diesel_s10
    }

/** Para onde há pouca largura: "Comum" no lugar de "Gasolina comum". */
@get:StringRes
val Fuel.shortName: Int
    get() = when (this) {
        Fuel.REGULAR -> R.string.fuel_regular_short
        Fuel.PREMIUM -> R.string.fuel_premium_short
        Fuel.ETHANOL, Fuel.DIESEL, Fuel.DIESEL_S10 -> fullName
    }

/** Fixa nos dois temas. Vem sempre junto da letra ou do nome. */
@get:ColorRes
val Fuel.fuelColor: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.color.fuel_ethanol
        Fuel.REGULAR -> R.color.fuel_regular
        Fuel.PREMIUM -> R.color.fuel_premium
        Fuel.DIESEL -> R.color.fuel_diesel
        Fuel.DIESEL_S10 -> R.color.fuel_diesel_s10
    }

/** "Etanol", "Gasolina" ou "Diesel": o tipo, sem distinguir a comum da aditivada. */
@get:StringRes
val FuelType.fullName: Int
    get() = when (this) {
        FuelType.ETHANOL -> R.string.fuel_ethanol
        FuelType.GASOLINE -> R.string.fuel_gasoline
        FuelType.DIESEL -> R.string.fuel_diesel
    }

/** "Falta o preço do etanol". */
@get:StringRes
val FuelType.missingPriceTitle: Int
    get() = when (this) {
        FuelType.ETHANOL -> R.string.verdict_missing_ethanol_price
        FuelType.GASOLINE -> R.string.verdict_missing_gasoline_price
        FuelType.DIESEL -> R.string.verdict_missing_diesel_price
    }

/** "Falta o consumo do etanol". */
@get:StringRes
val FuelType.missingConsumptionTitle: Int
    get() = when (this) {
        FuelType.ETHANOL -> R.string.verdict_missing_ethanol_consumption
        FuelType.GASOLINE -> R.string.verdict_missing_gasoline_consumption
        FuelType.DIESEL -> R.string.verdict_missing_diesel_consumption
    }

/** O que falta informar de um veículo: um tipo, ou o consumo inteiro. */
@StringRes
fun missingConsumptionTitle(types: Set<FuelType>): Int =
    types.singleOrNull()?.missingConsumptionTitle ?: R.string.verdict_missing_consumption
