package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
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
    /** O da bomba, sem descontar o cashback. */
    val price: PricePerLiter? = null,
    val cashback: PricePerLiter? = null,
    /** O melhor preço do outro tipo de combustível, base da economia. Só vale junto de [fuel]. */
    val other: OtherOption? = null
) : Serializable

/** Um combustível que a pessoa podia ter escolhido. */
data class OtherOption(
    val fuel: Fuel,
    /** Já sem o cashback, se havia. */
    val price: PricePerLiter
) : Serializable

/** Como o formulário terminou. Sair sem salvar não tem resultado. */
sealed interface RefuelOutcome : Serializable {
    data class Saved(val refuel: Refuel, val isNew: Boolean) : RefuelOutcome

    /** Já foi apagado; salvar [refuel] de novo desfaz. */
    data class Deleted(val refuel: Refuel) : RefuelOutcome
}
