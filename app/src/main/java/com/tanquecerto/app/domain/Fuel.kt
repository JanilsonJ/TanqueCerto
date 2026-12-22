package com.tanquecerto.app.domain

enum class FuelType { ETHANOL, GASOLINE }

/** Diesel e GNV são reconhecidos pelo leitor e descartados: não entram na comparação. */
enum class Fuel(val type: FuelType) {
    ETHANOL(FuelType.ETHANOL),
    REGULAR(FuelType.GASOLINE),
    PREMIUM(FuelType.GASOLINE)
}
