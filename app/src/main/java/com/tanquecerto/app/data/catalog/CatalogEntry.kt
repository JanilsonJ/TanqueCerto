package com.tanquecerto.app.data.catalog

import com.tanquecerto.app.domain.UsageProfile
import java.io.Serializable

/** Consumos em km/L de um carro em um tipo de uso. */
data class Consumption(val ethanolKmPerLiter: Double, val gasolineKmPerLiter: Double)

/** Uma versão flex de uma edição da tabela PBEV, com os consumos em km/L. */
data class CatalogEntry(
    val brand: String,
    val model: String,
    /** Edição da tabela, como publicada: "2024" ou "2021/2022". */
    val year: String,
    val version: String,
    val ethanolCity: Double,
    val ethanolRoad: Double,
    val gasolineCity: Double,
    val gasolineRoad: Double
) : Serializable {
    fun consumption(usage: UsageProfile): Consumption = when (usage) {
        UsageProfile.CITY -> Consumption(ethanolCity, gasolineCity)
        UsageProfile.ROAD -> Consumption(ethanolRoad, gasolineRoad)
        UsageProfile.MIXED -> Consumption((ethanolCity + ethanolRoad) / 2, (gasolineCity + gasolineRoad) / 2)
    }
}
