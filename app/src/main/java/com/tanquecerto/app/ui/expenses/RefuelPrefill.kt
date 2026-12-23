package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.history.Refuel
import java.io.Serializable

/**
 * O que quem abre o registro já sabe. Tudo é opcional, aparece preenchido e pode ser corrigido; o
 * que não servir ao carro é ignorado.
 */
data class RefuelPrefill(
    /** `null`, ou um carro que não existe mais, abre com o carro em uso. */
    val vehicleId: String? = null,
    val fuel: Fuel? = null,
    /**
     * Os preços do posto. Deles saem o preço e o cashback do combustível escolhido, mesmo que a pessoa
     * o troque no formulário, e a outra opção, que é o mais barato do outro tipo.
     */
    val prices: FuelPrices = FuelPrices()
) : Serializable

/** O registro que nasce de uma comparação: o primeiro de [costs] vem escolhido, e os outros, à mão. */
fun refuelPrefill(vehicleId: String, costs: List<FuelCost>) = RefuelPrefill(
    vehicleId = vehicleId,
    fuel = costs.first().fuel,
    prices = FuelPrices(
        costs.associate { it.fuel to it.price },
        costs.mapNotNull { cost -> cost.cashback?.let { cost.fuel to it } }.toMap()
    )
)

/** Como o formulário terminou. Sair sem salvar não tem resultado. */
sealed interface RefuelOutcome : Serializable {
    data class Saved(val refuel: Refuel, val isNew: Boolean) : RefuelOutcome

    /** Já foi apagado; salvar [refuel] de novo desfaz. */
    data class Deleted(val refuel: Refuel) : RefuelOutcome
}
