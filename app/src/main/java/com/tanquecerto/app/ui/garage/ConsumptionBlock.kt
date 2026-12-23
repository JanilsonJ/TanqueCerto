package com.tanquecerto.app.ui.garage

import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.DiscardedStretch
import com.tanquecerto.app.domain.history.Refuel

/** De quantos trechos, e de quantos km somados, saiu um consumo medido. */
data class MeasurementBasis(val stretches: Int, val km: Int)

/** A coluna "medido" de um combustível. */
sealed interface MeasuredCell {
    /** Pode ir para o cadastro. */
    data class Ready(val kmPerLiter: Double, val basis: MeasurementBasis) : MeasuredCell

    /** O cadastro já está com este valor. */
    data class InUse(val kmPerLiter: Double) : MeasuredCell

    /** Um trecho só. */
    data class NeedsMore(val kmPerLiter: Double) : MeasuredCell

    /** Há trecho de outro combustível, e nenhum deste. */
    data object Missing : MeasuredCell
}

/** [measured] é nulo quando a coluna não aparece. */
data class ConsumptionRow(val type: FuelType, val registered: Double?, val measured: MeasuredCell?)

/** A tabela de consumo do veículo em uso. */
data class ConsumptionBlock(
    /** Um por combustível do motor. */
    val rows: List<ConsumptionRow>,
    /** Os abastecimentos foram lidos e nenhum trecho serve, nem de combustível que o motor já não aceita. */
    val nothingMeasured: Boolean,
    /** Do mais novo ao mais antigo. */
    val discarded: List<DiscardedStretch>
)

/** Um botão de usar o medido; [namesFuel] quando há mais de um e o texto precisa dizer qual. */
data class UseButton(val type: FuelType, val kmPerLiter: Double, val basis: MeasurementBasis, val namesFuel: Boolean)

/** [refuels] são os do próprio carro; nulo enquanto carregam ou quando o banco falhou. */
fun consumptionBlock(car: Vehicle, refuels: List<Refuel>?): ConsumptionBlock {
    val consumption = refuels?.let { carConsumption(car, it) }
    // Combustível que o motor deixou de aceitar não tem linha onde aparecer.
    val lines = consumption?.lines.orEmpty()
        .filter { it.use != MeasuredUse.NOT_ACCEPTED }
        .associateBy { it.measured.type }
    return ConsumptionBlock(
        rows = car.engine.fuelTypes.map { type ->
            val measured = if (lines.isEmpty()) null else lines[type]?.let(::cellOf) ?: MeasuredCell.Missing
            ConsumptionRow(type, car.kmPerLiter(type), measured)
        },
        nothingMeasured = consumption != null && consumption.lines.isEmpty(),
        discarded = consumption?.discarded.orEmpty()
    )
}

private fun cellOf(line: MeasuredLine): MeasuredCell {
    val value = line.measured.kmPerLiter
    return when (line.use) {
        MeasuredUse.OFFER ->
            MeasuredCell.Ready(value, MeasurementBasis(line.measured.recent.size, line.measured.km))
        MeasuredUse.IN_USE -> MeasuredCell.InUse(value)
        MeasuredUse.NEEDS_MORE -> MeasuredCell.NeedsMore(value)
        MeasuredUse.NOT_ACCEPTED -> MeasuredCell.Missing
    }
}

fun ConsumptionBlock.useButtons(): List<UseButton> {
    val ready = rows.mapNotNull { row -> (row.measured as? MeasuredCell.Ready)?.let { row.type to it } }
    return ready.map { (type, cell) -> UseButton(type, cell.kmPerLiter, cell.basis, namesFuel = ready.size > 1) }
}
