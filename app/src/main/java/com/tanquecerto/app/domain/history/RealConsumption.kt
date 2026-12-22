package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.FuelType

/** O que limita um consumo plausível do veículo. */
data class ConsumptionLimits(
    /** A faixa que o cadastro aceita para este tipo de veículo. */
    val accepted: ClosedRange<Double>,
    /** O consumo cadastrado por tipo. Tipo ausente fica só com a faixa. */
    val registered: Map<FuelType, Double> = emptyMap()
)

/** Por que um trecho não serve para medir. */
enum class DiscardReason {
    /** A pessoa marcou que faltou registro: há litros que não conhecemos. */
    MISSED_REFUEL,

    /** Havia outro tipo de combustível no tanque. */
    MIXED_FUEL,
    ODOMETER_NOT_GROWING,

    /** Fora da faixa que o veículo aceita. */
    OUT_OF_RANGE,

    /** Longe demais do consumo cadastrado: é mais provável um erro de digitação. */
    FAR_FROM_REGISTERED
}

/**
 * De um tanque cheio com km até o próximo. [refuels] traz os dois e o que houve entre eles: o
 * primeiro só marca a partida, e os litros dos demais são o que foi gasto.
 */
data class Stretch(val refuels: List<Refuel>) {
    init {
        require(refuels.size >= 2 && refuels.first().closesTank && refuels.last().closesTank) {
            "O trecho vai de um tanque cheio com km a outro"
        }
    }

    val types: Set<FuelType> get() = refuels.mapTo(mutableSetOf()) { it.fuel.type }

    /** Zero ou negativo quando o hodômetro foi digitado errado. */
    val km: Int get() = requireNotNull(refuels.last().odometerKm) - requireNotNull(refuels.first().odometerKm)
    val milliliters: Long get() = refuels.drop(1).sumOf { it.milliliters }
    val kmPerLiter: Double get() = kmPerLiter(km, milliliters)
}

data class DiscardedStretch(val stretch: Stretch, val reason: DiscardReason)

/** O consumo medido com um tipo de combustível. Só existe com ao menos um trecho aceito. */
data class MeasuredConsumption(
    val type: FuelType,
    /** Todos os aceitos, do mais antigo ao mais novo. */
    val stretches: List<Stretch>
) {
    /** Os que entram na média: o consumo muda com o uso e com a idade do veículo. */
    val recent: List<Stretch> get() = stretches.takeLast(RealConsumption.RECENT_STRETCHES)
    val km: Int get() = recent.sumOf { it.km }
    val milliliters: Long get() = recent.sumOf { it.milliliters }

    /** Somar km e litros já é a média ponderada pelos litros. */
    val kmPerLiter: Double get() = kmPerLiter(km, milliliters)

    /** Um trecho só mostra o número; trocar o consumo do veículo pede confirmação por outro. */
    val canUpdateVehicle: Boolean get() = stretches.size >= RealConsumption.STRETCHES_TO_UPDATE_VEHICLE
}

/** O que os registros de um veículo permitem medir. */
data class RealConsumption(
    val measured: Map<FuelType, MeasuredConsumption>,
    /** Do mais antigo ao mais novo. */
    val discarded: List<DiscardedStretch>
) {
    operator fun get(type: FuelType): MeasuredConsumption? = measured[type]

    companion object {
        const val RECENT_STRETCHES = 5
        const val STRETCHES_TO_UPDATE_VEHICLE = 2
        private const val MIN_SHARE_OF_REGISTERED = 0.5
        private const val MAX_SHARE_OF_REGISTERED = 1.6

        /** [refuels] é de um veículo só, em qualquer ordem. */
        fun of(refuels: List<Refuel>, limits: ConsumptionLimits): RealConsumption {
            require(refuels.distinctBy { it.vehicleId }.size <= 1) { "Consumo medido com mais de um veículo" }
            val ordered = refuels.sortedWith(Refuel.chronological)
            val ends = ordered.indices.filter { ordered[it].closesTank }
            val accepted = mutableListOf<Stretch>()
            val discarded = mutableListOf<DiscardedStretch>()
            for ((start, end) in ends.zipWithNext()) {
                val stretch = Stretch(ordered.subList(start, end + 1).toList())
                val reason = discardReason(stretch, before = sinceLastFullTank(ordered.subList(0, start)), limits)
                if (reason == null) accepted += stretch else discarded += DiscardedStretch(stretch, reason)
            }
            val measured = accepted.groupBy { it.types.single() }
                .mapValues { (type, stretches) -> MeasuredConsumption(type, stretches) }
            return RealConsumption(measured, discarded)
        }

        /**
         * O que ainda pode estar no tanque que abre o trecho: completar não tira o que restava, e só
         * um tanque cheio do mesmo tipo antes dele limpa a mistura.
         */
        private fun sinceLastFullTank(earlier: List<Refuel>): List<Refuel> =
            earlier.drop(earlier.indexOfLast { it.fullTank }.coerceAtLeast(0))

        /** Os motivos vão da causa mais certa à mais suposta: o primeiro que valer é o mostrado. */
        private fun discardReason(stretch: Stretch, before: List<Refuel>, limits: ConsumptionLimits): DiscardReason? {
            // O que faltou antes do primeiro cheio não importa: o tanque cheio zera a conta.
            if (stretch.refuels.drop(1).any { it.missedPrevious }) return DiscardReason.MISSED_REFUEL
            val type = stretch.types.singleOrNull() ?: return DiscardReason.MIXED_FUEL
            if (before.any { it.fuel.type != type }) return DiscardReason.MIXED_FUEL
            if (stretch.km <= 0 || !stretch.refuels.hasGrowingOdometer()) return DiscardReason.ODOMETER_NOT_GROWING
            val measured = stretch.kmPerLiter
            if (measured !in limits.accepted) return DiscardReason.OUT_OF_RANGE
            val registered = limits.registered[type] ?: return null
            val plausible = registered * MIN_SHARE_OF_REGISTERED..registered * MAX_SHARE_OF_REGISTERED
            return if (measured in plausible) null else DiscardReason.FAR_FROM_REGISTERED
        }
    }
}

private const val MILLILITERS_PER_LITER = 1_000.0

/** Cheio sem km não fecha a conta: vale como mais um abastecimento no meio do trecho. */
private val Refuel.closesTank: Boolean get() = fullTank && odometerKm != null

private fun kmPerLiter(km: Int, milliliters: Long): Double = km * MILLILITERS_PER_LITER / milliliters
