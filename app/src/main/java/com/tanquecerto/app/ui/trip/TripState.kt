package com.tanquecerto.app.ui.trip

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.TripCalculator
import com.tanquecerto.app.domain.TripCost
import com.tanquecerto.app.domain.TripPlan
import com.tanquecerto.app.domain.Vehicle

/** O que está na tela da viagem, como a pessoa escreveu. */
data class TripInput(
    val car: Vehicle,
    val distance: String,
    val roundTrip: Boolean,
    val fuel: Fuel,
    val price: String,
    /** Consumo de estrada; falso é o de cidade. */
    val road: Boolean,
    /** Só vale quando o carro não tem o consumo pedido. */
    val typedConsumption: String,
    val toll: String,
    val parking: String
)

enum class TripField { DISTANCE, PRICE, CONSUMPTION, TOLL, PARKING }

data class TripState(
    /** Consumo que o carro já tem; nulo pede o valor à pessoa. */
    val carKmPerLiter: Double?,
    /** Campos preenchidos com valor que não serve. Vazio não é erro. */
    val invalid: Set<TripField>,
    /** Nulo enquanto faltar distância, preço ou consumo, ou houver campo inválido. */
    val cost: TripCost?
)

fun tripState(input: TripInput): TripState {
    val type = input.fuel.type
    val carKmPerLiter = if (input.road) {
        input.car.roadPumpKmPerLiter(type)
    } else {
        input.car.cityPumpKmPerLiter(type)
    }

    val distance = NumberInput.parseDistance(input.distance)
    val price = NumberInput.parsePrice(input.price)
    val typed = NumberInput.parseConsumption(input.typedConsumption)
    val toll = NumberInput.parseFeeCents(input.toll)
    val parking = NumberInput.parseFeeCents(input.parking)

    val invalid = buildSet {
        if (input.distance.isNotBlank() && distance == null) add(TripField.DISTANCE)
        if (input.price.isNotBlank() && price == null) add(TripField.PRICE)
        if (carKmPerLiter == null && input.typedConsumption.isNotBlank() && typed == null) {
            add(TripField.CONSUMPTION)
        }
        if (toll == null) add(TripField.TOLL)
        if (parking == null) add(TripField.PARKING)
    }

    val kmPerLiter = carKmPerLiter ?: typed
    val cost = if (distance == null || price == null || kmPerLiter == null || toll == null || parking == null) {
        null
    } else {
        TripCalculator.cost(
            TripPlan(distance, input.roundTrip, price, kmPerLiter, input.car.tankLiters, toll, parking)
        )
    }
    return TripState(carKmPerLiter, invalid, cost)
}
