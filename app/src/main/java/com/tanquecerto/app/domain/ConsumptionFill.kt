package com.tanquecerto.app.domain

import java.io.Serializable

/**
 * Consumos que o formulário preencheu sozinho, pelo catálogo ou pelo carro já salvo, e o tipo de
 * uso a que pertencem. Corrigidos à mão, deixam de representar um tipo de uso.
 */
data class ConsumptionFill(
    val gasolineKmPerLiter: Double,
    val ethanolKmPerLiter: Double,
    val usage: UsageProfile?
) : Serializable {
    fun usageFor(gasoline: Double, ethanol: Double): UsageProfile? =
        usage.takeIf { gasoline == gasolineKmPerLiter && ethanol == ethanolKmPerLiter }
}
