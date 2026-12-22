package com.tanquecerto.app.domain

import java.io.Serializable

/**
 * Consumos que o formulário preencheu sozinho, pelo catálogo ou pelo carro já salvo, e o tipo de
 * uso a que pertencem. Corrigidos à mão, deixam de representar um tipo de uso.
 */
data class ConsumptionFill(val consumption: Consumption, val usage: UsageProfile?) : Serializable {
    fun usageFor(typed: Consumption): UsageProfile? = usage.takeIf { typed == consumption }
}
