package com.tanquecerto.app.domain

enum class FuelType { ETHANOL, GASOLINE, DIESEL }

/** [DIESEL] é o comum, S500. GNV é reconhecido pelo leitor e descartado. */
enum class Fuel(val type: FuelType) {
    ETHANOL(FuelType.ETHANOL),
    REGULAR(FuelType.GASOLINE),
    PREMIUM(FuelType.GASOLINE),
    DIESEL(FuelType.DIESEL),
    DIESEL_S10(FuelType.DIESEL)
}

/** O que representa o tipo quando ele aparece sozinho: a comum pelas gasolinas, o S500 pelos dois diesel. */
val FuelType.basicFuel: Fuel get() = Fuel.entries.first { it.type == this }

/** O que o motor aceita. [fuelTypes] e [fuels] estão na ordem em que aparecem na tela. */
enum class EngineType(val fuelTypes: List<FuelType>) {
    FLEX(listOf(FuelType.ETHANOL, FuelType.GASOLINE)),
    GASOLINE(listOf(FuelType.GASOLINE)),
    DIESEL(listOf(FuelType.DIESEL));

    val fuels: List<Fuel> = Fuel.entries.filter { it.type in fuelTypes }
}

/** Sem veículo cadastrado, a comparação é a de um flex. */
val Vehicle?.engineOrFlex: EngineType get() = this?.engine ?: EngineType.FLEX
