package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ConsumptionLimits
import com.tanquecerto.app.domain.history.DiscardedStretch
import com.tanquecerto.app.domain.history.MeasuredConsumption
import com.tanquecerto.app.domain.history.RealConsumption
import com.tanquecerto.app.domain.history.Refuel

/** O consumo medido de um carro, com todos os registros dele, e não só os do mês. */
data class CarConsumption(
    val car: Vehicle,
    /** Na ordem dos combustíveis; vazio enquanto não há trecho que sirva. */
    val lines: List<MeasuredLine>,
    /** Do mais novo ao mais antigo. */
    val discarded: List<DiscardedStretch>
)

data class MeasuredLine(val measured: MeasuredConsumption, val use: MeasuredUse)

/** O que dá para fazer com o consumo medido. */
enum class MeasuredUse {
    /** Um trecho só ainda não basta para trocar o do cadastro. */
    NEEDS_MORE,
    OFFER,

    /** O cadastro já está com este valor. */
    IN_USE,

    /** O motor foi corrigido no cadastro e não aceita mais este combustível. */
    NOT_ACCEPTED
}

fun carConsumption(car: Vehicle, refuels: List<Refuel>): CarConsumption {
    val real = RealConsumption.of(refuels, consumptionLimits(car))
    return CarConsumption(
        car = car,
        lines = FuelType.entries.mapNotNull { type -> real[type]?.let { MeasuredLine(it, measuredUse(car, it)) } },
        discarded = real.discarded.asReversed()
    )
}

/**
 * O medido vem do combustível do posto. Por isso é comparado com o consumo esperado com ele
 * ([Vehicle.pumpKmPerLiter]), e não com o da tabela, que supõe uma gasolina com menos etanol.
 */
private fun consumptionLimits(car: Vehicle) = ConsumptionLimits(
    accepted = car.kind.consumptionRange,
    registered = FuelType.entries.mapNotNull { type -> car.pumpKmPerLiter(type)?.let { type to it } }.toMap()
)

private fun measuredUse(car: Vehicle, measured: MeasuredConsumption): MeasuredUse = when {
    measured.type !in car.engine.fuelTypes -> MeasuredUse.NOT_ACCEPTED
    !measured.canUpdateVehicle -> MeasuredUse.NEEDS_MORE
    consumptionChange(car, measured.type, measured.kmPerLiter).changesNothing -> MeasuredUse.IN_USE
    else -> MeasuredUse.OFFER
}

/** O que muda no cadastro ao usar o consumo medido, para a pessoa confirmar sabendo. */
data class ConsumptionChange(
    /** O carro como fica. */
    val updated: Vehicle,
    /** O que o cadastro mostra hoje; `null` se não estava informado. */
    val current: Double?,
    val new: Double,
    val leavesTable: Boolean,
    /** Os outros combustíveis cujo valor mostrado muda, com o que passam a mostrar. */
    val adjusted: Map<FuelType, Double>
) {
    val changesNothing: Boolean get() = !leavesTable && current == new && adjusted.isEmpty()
}

fun consumptionChange(car: Vehicle, type: FuelType, kmPerLiter: Double): ConsumptionChange {
    val updated = car.withMeasuredConsumption(type, kmPerLiter)
    return ConsumptionChange(
        updated = updated,
        current = car.kmPerLiter(type),
        new = requireNotNull(updated.kmPerLiter(type)) { "O consumo medido não foi para o carro" },
        leavesTable = car.usage != null,
        adjusted = car.engine.fuelTypes
            .filter { it != type && updated.kmPerLiter(it) != car.kmPerLiter(it) }
            .mapNotNull { other -> updated.kmPerLiter(other)?.let { other to it } }
            .toMap()
    )
}
