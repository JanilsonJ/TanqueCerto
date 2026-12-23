package com.tanquecerto.app.domain

import java.io.Serializable

/** Preço do litro em milésimos de real: 4,09 é 4090 e 4,199 é 4199. */
@JvmInline
value class PricePerLiter(val thousandths: Int) : Comparable<PricePerLiter>, Serializable {
    val reais: Double get() = thousandths / 1000.0

    override fun compareTo(other: PricePerLiter): Int = thousandths.compareTo(other.thousandths)

    operator fun minus(discount: PricePerLiter) = PricePerLiter(thousandths - discount.thousandths)
}

/** Uma aparição de um combustível na tela. Com dois preços, o menor é o promocional. */
data class PriceQuote(val regularPrice: PricePerLiter, val promoPrice: PricePerLiter? = null) : Serializable {
    val lowest: PricePerLiter get() = promoPrice ?: regularPrice
}

/** O que foi lido da tela. As cotações de cada combustível ficam na ordem em que apareceram. */
data class ScreenReading(val quotes: Map<Fuel, List<PriceQuote>>) : Serializable

/** Um preço por combustível, já escolhido. */
data class FuelPrices(
    /** Os da bomba. */
    val byFuel: Map<Fuel, PricePerLiter> = emptyMap(),
    /**
     * O que volta por litro depois de pagar. Não é o preço promocional, que já é o da bomba. Quem não
     * tem cashback fica de fora.
     */
    val cashback: Map<Fuel, PricePerLiter> = emptyMap()
) : Serializable {
    init {
        cashback.forEach { (fuel, value) ->
            val price = requireNotNull(byFuel[fuel]) { "Cashback sem o preço de $fuel" }
            require(value.thousandths > 0 && value < price) { "Cashback fora do preço de $fuel" }
        }
    }

    val isEmpty: Boolean get() = byFuel.isEmpty()

    operator fun get(fuel: Fuel): PricePerLiter? = byFuel[fuel]

    /** A gasolina que serve de base para o etanol: a comum ou, sem ela, a aditivada. */
    val referenceGasoline: Fuel? get() = listOf(Fuel.REGULAR, Fuel.PREMIUM).firstOrNull(byFuel::containsKey)

    /** Quanto o litro custa no fim, sem o cashback: é com este que se compara. */
    fun net(fuel: Fuel): PricePerLiter? = byFuel[fuel]?.minusCashback(cashback[fuel])

    /** O mais barato de um tipo, já sem o cashback. */
    fun cheapest(type: FuelType): Fuel? = byFuel.keys.filter { it.type == type }.minByOrNull { net(it)!! }

    /** Só os preços que o motor aceita. */
    fun acceptedBy(engine: EngineType) =
        FuelPrices(byFuel.filterKeys { it in engine.fuels }, cashback.filterKeys { it in engine.fuels })
}

internal fun PricePerLiter.minusCashback(cashback: PricePerLiter?): PricePerLiter =
    if (cashback == null) this else this - cashback
