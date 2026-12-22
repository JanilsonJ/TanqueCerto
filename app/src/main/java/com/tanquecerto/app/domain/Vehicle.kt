package com.tanquecerto.app.domain

enum class UsageProfile { CITY, MIXED, ROAD }

enum class CarBody { HATCH, SEDAN, SUV, PICKUP, WAGON, MINIVAN }

enum class CarColor { WHITE, SILVER, GRAY, BLACK, RED, BLUE, GREEN, BROWN }

/** Consumos em km/L dos dois combustíveis na mesma condição de uso. */
data class ConsumptionPair(val ethanolKmPerLiter: Double, val gasolineKmPerLiter: Double) {
    fun of(type: FuelType): Double = when (type) {
        FuelType.ETHANOL -> ethanolKmPerLiter
        FuelType.GASOLINE -> gasolineKmPerLiter
    }
}

data class Vehicle(
    val id: String,
    val name: String,
    val gasolineKmPerLiter: Double?,
    val ethanolKmPerLiter: Double?,
    val brand: String = "",
    val model: String = "",
    val version: String = "",
    /** `null` quando não informado; o cálculo usa [FuelRules.DEFAULT_TANK_LITERS]. */
    val tankLiters: Int? = null,
    /** `null` quando o consumo foi informado à mão. */
    val usage: UsageProfile? = null,
    val body: CarBody = CarBody.HATCH,
    val color: CarColor = CarColor.RED,
    /** `null` quando o carro usa o desenho. */
    val photoPath: String? = null,
    /** Cidade pela tabela. Preenchido só em carro da tabela; `null` no digitado. */
    val city: ConsumptionPair? = null,
    /** Estrada: pela tabela quando há [city]; sem ele, foi digitado. */
    val road: ConsumptionPair? = null
) {
    /** O consumo salvo, como a pessoa o vê. Para contas, use [pumpKmPerLiter]. */
    fun kmPerLiter(type: FuelType): Double? = when (type) {
        FuelType.ETHANOL -> ethanolKmPerLiter
        FuelType.GASOLINE -> gasolineKmPerLiter
    }?.takeIf { it > 0 }

    /**
     * O consumo esperado com o combustível do posto. Só o da gasolina vinda da tabela ([usage]
     * preenchido) é corrigido: o digitado foi a pessoa que escolheu.
     */
    fun pumpKmPerLiter(type: FuelType): Double? = kmPerLiter(type)?.let {
        if (usage != null) corrected(type, it) else it
    }

    /** Consumo esperado na cidade. Sem a tabela, vale o consumo salvo, se ele não for de estrada. */
    fun cityPumpKmPerLiter(type: FuelType): Double? = when {
        city != null -> corrected(type, city.of(type))
        usage == null || usage == UsageProfile.CITY -> pumpKmPerLiter(type)
        else -> null
    }

    /** Consumo esperado na estrada; `null` quando falta informar. */
    fun roadPumpKmPerLiter(type: FuelType): Double? = when {
        road != null -> if (city != null) corrected(type, road.of(type)) else road.of(type)
        usage == UsageProfile.ROAD -> pumpKmPerLiter(type)
        else -> null
    }

    private fun corrected(type: FuelType, fromTable: Double): Double =
        if (type == FuelType.GASOLINE) fromTable * FuelRules.PUMP_GASOLINE_YIELD else fromTable
}
