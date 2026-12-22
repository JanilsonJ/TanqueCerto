package com.tanquecerto.app.domain

/** O que dá para dizer do veículo antes de haver preços. */
sealed interface CarCutoff {
    /** Até que fração do preço da gasolina o etanol compensa. */
    data class Known(val ratio: Double) : CarCutoff

    /** Motor de um combustível só: não há corte, só o consumo. */
    data class SingleFuel(val type: FuelType, val kmPerLiter: Double) : CarCutoff

    /** Falta o consumo destes tipos. */
    data class Missing(val types: Set<FuelType>) : CarCutoff
}

fun carCutoff(vehicle: Vehicle): CarCutoff {
    val known = vehicle.engine.fuelTypes.mapNotNull { type -> vehicle.kmPerLiter(type)?.let { type to it } }
    val missing = vehicle.engine.fuelTypes - known.map { it.first }.toSet()
    if (missing.isNotEmpty()) return CarCutoff.Missing(missing.toSet())
    return FuelComparator.ethanolCutoff(vehicle)?.let(CarCutoff::Known)
        ?: known.first().let { (type, kmPerLiter) -> CarCutoff.SingleFuel(type, kmPerLiter) }
}
