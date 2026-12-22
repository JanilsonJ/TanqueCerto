package com.tanquecerto.app.ui.trip

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.CostSplit
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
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
    val parking: String,
    /** Vazio não divide. */
    val people: String = "",
    val driverPays: Boolean = true
)

enum class TripField { DISTANCE, PRICE, CONSUMPTION, TOLL, PARKING, PEOPLE }

data class TripState(
    /** Consumo que o carro já tem; nulo pede o valor à pessoa. */
    val carKmPerLiter: Double?,
    /** Campos preenchidos com valor que não serve. Vazio não é erro. */
    val invalid: Set<TripField>,
    /** Nulo enquanto faltar distância, preço ou consumo, ou houver campo inválido. */
    val cost: TripCost?,
    val split: CostSplit? = null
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
    val typed = NumberInput.parseConsumption(input.typedConsumption, input.car.kind)
    val toll = NumberInput.parseFeeCents(input.toll)
    val parking = NumberInput.parseFeeCents(input.parking)
    val people = NumberInput.parsePeople(input.people)

    val invalid = buildSet {
        if (input.distance.isNotBlank() && distance == null) add(TripField.DISTANCE)
        if (input.price.isNotBlank() && price == null) add(TripField.PRICE)
        if (carKmPerLiter == null && input.typedConsumption.isNotBlank() && typed == null) {
            add(TripField.CONSUMPTION)
        }
        if (toll == null) add(TripField.TOLL)
        if (parking == null) add(TripField.PARKING)
        if (input.people.isNotBlank() && people == null) add(TripField.PEOPLE)
    }

    val kmPerLiter = carKmPerLiter ?: typed
    val cost = if (distance == null || price == null || kmPerLiter == null || toll == null || parking == null) {
        null
    } else {
        TripCalculator.cost(
            TripPlan(distance, input.roundTrip, price, kmPerLiter, input.car.tankOrDefaultLiters, toll, parking)
        )
    }
    val split = if (cost != null && people != null) {
        CostSplit.of(cost.totalCents, people, input.driverPays)
    } else {
        null
    }
    return TripState(carKmPerLiter, invalid, cost, split)
}

/**
 * O combustível com que a tela abre: o que o Início recomenda; sem recomendação, o primeiro lido que
 * o motor aceita, com o etanol por último.
 */
fun suggestedFuel(prices: FuelPrices?, car: Vehicle): Fuel {
    val comparison = prices?.let { FuelComparator.compare(it, car) }
    val recommended = when (comparison) {
        is Comparison.Winner -> comparison.ranking.first().fuel
        is Comparison.Tie -> comparison.ranking.first().fuel
        // De um tipo só não há recomendação: entre dois diesel, o app não escolhe.
        is Comparison.SingleFuel, is Comparison.Estimate, is Comparison.MissingPrice, is Comparison.MissingConsumption,
        Comparison.NoPrices, null -> null
    }
    if (recommended != null) return recommended
    val byPreference = car.engine.fuels.sortedBy { it == Fuel.ETHANOL }
    return byPreference.firstOrNull { prices?.get(it) != null } ?: byPreference.first()
}

/** Total da mesma viagem em um carro; nulo quando falta o consumo dele. */
data class CarCost(val car: Vehicle, val totalCents: Long?)

/**
 * A viagem da tela refeita com cada veículo da garagem que aceita o combustível, do mais barato ao
 * mais caro. O consumo digitado vale só para o que está em uso; quem não tem consumo fica no fim.
 */
fun carCosts(input: TripInput, cars: List<Vehicle>): List<CarCost> = cars
    .filter { input.fuel in it.engine.fuels }
    .map { car ->
        val typed = input.typedConsumption.takeIf { car.id == input.car.id }.orEmpty()
        CarCost(car, tripState(input.copy(car = car, typedConsumption = typed)).cost?.totalCents)
    }
    .sortedWith(compareBy(nullsLast<Long>()) { it.totalCents })
