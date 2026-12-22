package com.tanquecerto.app.domain

import java.io.Serializable

/** Consumos em km/L na mesma condição de uso, um por tipo de combustível. */
data class Consumption(val byType: Map<FuelType, Double> = emptyMap()) : Serializable {
    /** `null` quando não informado; zero e negativo contam como não informado. */
    operator fun get(type: FuelType): Double? = byType[type]?.takeIf { it > 0 }

    /** Verdadeiro se dá para comparar todos os tipos que o motor aceita. */
    fun covers(engine: EngineType): Boolean = engine.fuelTypes.all { this[it] != null }

    companion object {
        /** O que vier `null` fica de fora. */
        fun of(ethanol: Double? = null, gasoline: Double? = null, diesel: Double? = null) = Consumption(
            listOfNotNull(
                ethanol?.let { FuelType.ETHANOL to it },
                gasoline?.let { FuelType.GASOLINE to it },
                diesel?.let { FuelType.DIESEL to it }
            ).toMap()
        )
    }
}
