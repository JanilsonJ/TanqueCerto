package com.tanquecerto.app.domain

import java.math.BigDecimal
import java.math.RoundingMode

enum class UsageProfile { CITY, MIXED, ROAD }

enum class CarColor { WHITE, SILVER, GRAY, BLACK, RED, BLUE, GREEN, BROWN }

data class Vehicle(
    val id: String,
    val name: String,
    val engine: EngineType,
    val consumption: Consumption,
    val brand: String = "",
    val model: String = "",
    val version: String = "",
    /** `null` quando não informado; a conta usa [tankOrDefaultLiters]. */
    val tankLiters: Int? = null,
    /** `null` quando o consumo foi informado à mão ou medido. */
    val usage: UsageProfile? = null,
    val body: VehicleBody = VehicleBody.HATCH,
    val color: CarColor = CarColor.RED,
    /** `null` quando o veículo usa o desenho. */
    val photoPath: String? = null,
    /** Cidade pela tabela; `null` em quem não veio dela. */
    val city: Consumption? = null,
    /** Estrada: pela tabela quando há [city]; sem ele, foi digitado. */
    val road: Consumption? = null,
    /** De quantos em quantos km o manual pede um tanque de gasolina. Só faz sentido em flex. */
    val gasolineReminderKm: Int? = null
) {
    val kind: VehicleKind get() = body.kind

    val tankOrDefaultLiters: Int get() = tankLiters ?: kind.defaultTankLiters

    /**
     * O consumo salvo, como a pessoa o vê; `null` se faltar ou se o motor não aceitar o combustível.
     * Para contas, use [pumpKmPerLiter].
     */
    fun kmPerLiter(type: FuelType): Double? = consumption.accepted(type)

    /**
     * O consumo esperado com o combustível do posto. Só o da gasolina vinda da tabela ([usage]
     * preenchido) é corrigido: o digitado foi a pessoa que escolheu.
     */
    fun pumpKmPerLiter(type: FuelType): Double? = kmPerLiter(type)?.let {
        if (usage != null) corrected(type, it) else it
    }

    /** Consumo esperado na cidade. Sem a tabela, vale o consumo salvo, se ele não for de estrada. */
    fun cityPumpKmPerLiter(type: FuelType): Double? = when {
        city != null -> city.accepted(type)?.let { corrected(type, it) }
        usage == null || usage == UsageProfile.CITY -> pumpKmPerLiter(type)
        else -> null
    }

    /** Consumo esperado na estrada; `null` quando falta informar. */
    fun roadPumpKmPerLiter(type: FuelType): Double? = when {
        road != null -> road.accepted(type)?.let { if (city != null) corrected(type, it) else it }
        usage == UsageProfile.ROAD -> pumpKmPerLiter(type)
        else -> null
    }

    /**
     * Passa a usar um consumo medido na vida real. O veículo deixa de seguir a tabela, e com isso a
     * correção da mistura sai de cena: o outro tipo é gravado já corrigido, para o resultado dele não
     * mudar. [city] e [road] continuam, porque o medido não separa um do outro.
     */
    fun withMeasuredConsumption(type: FuelType, kmPerLiter: Double): Vehicle {
        require(type in engine.fuelTypes) { "O motor não aceita o combustível medido" }
        require(kmPerLiter > 0) { "Consumo medido precisa ser positivo" }
        val inUse = engine.fuelTypes.mapNotNull { other ->
            val value = if (other == type) twoDecimals(kmPerLiter) else storedPumpKmPerLiter(other)
            value?.let { other to it }
        }
        return copy(consumption = Consumption(inUse.toMap()), usage = null)
    }

    /** O que não precisa de correção fica exatamente como foi salvo, sem arredondar. */
    private fun storedPumpKmPerLiter(type: FuelType): Double? {
        val pump = pumpKmPerLiter(type) ?: return null
        return if (pump == kmPerLiter(type)) pump else twoDecimals(pump)
    }

    private fun Consumption.accepted(type: FuelType): Double? = if (type in engine.fuelTypes) this[type] else null

    private fun corrected(type: FuelType, fromTable: Double): Double =
        if (type == FuelType.GASOLINE) fromTable * FuelRules.PUMP_GASOLINE_YIELD else fromTable

    private fun twoDecimals(value: Double): Double =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toDouble()
}
