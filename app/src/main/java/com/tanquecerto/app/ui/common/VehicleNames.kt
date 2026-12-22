package com.tanquecerto.app.ui.common

import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.VehicleKind

/** "Carro" ou "Moto". */
@get:StringRes
val VehicleKind.nameRes: Int
    get() = choose(R.string.vehicle_kind_car, R.string.vehicle_kind_motorcycle)

/** "Flex", "Gasolina" ou "Diesel". */
@get:StringRes
val EngineType.nameRes: Int
    get() = when (this) {
        EngineType.FLEX -> R.string.vehicle_engine_flex
        EngineType.GASOLINE -> R.string.fuel_gasoline
        EngineType.DIESEL -> R.string.fuel_diesel
    }

/** O texto do tipo. São dois textos inteiros porque o gênero muda mais de uma palavra da frase. */
@StringRes
fun VehicleKind.choose(@StringRes car: Int, @StringRes motorcycle: Int): Int = when (this) {
    VehicleKind.CAR -> car
    VehicleKind.MOTORCYCLE -> motorcycle
}
