package com.tanquecerto.app.domain

/** Preço do litro em milésimos de real: 4,09 é 4090 e 4,199 é 4199. */
@JvmInline
value class PricePerLiter(val thousandths: Int) : Comparable<PricePerLiter> {
    val reais: Double get() = thousandths / 1000.0

    override fun compareTo(other: PricePerLiter): Int = thousandths.compareTo(other.thousandths)
}

/** Uma aparição de um combustível na tela. Com dois preços, o menor é o promocional. */
data class PriceQuote(val regularPrice: PricePerLiter, val promoPrice: PricePerLiter? = null) {
    val lowest: PricePerLiter get() = promoPrice ?: regularPrice
}

/** O que foi lido da tela. As cotações de cada combustível ficam na ordem em que apareceram. */
data class ScreenReading(val quotes: Map<Fuel, List<PriceQuote>>) {
    val isEmpty: Boolean get() = quotes.values.all { it.isEmpty() }

    /** Primeira cotação de cada combustível, pelo menor preço. */
    fun defaultPrices(): FuelPrices = FuelPrices(
        quotes.mapNotNull { (fuel, list) -> list.firstOrNull()?.let { fuel to it.lowest } }.toMap()
    )
}

/** Um preço por combustível, já escolhido. */
data class FuelPrices(val byFuel: Map<Fuel, PricePerLiter> = emptyMap()) {
    val isEmpty: Boolean get() = byFuel.isEmpty()

    operator fun get(fuel: Fuel): PricePerLiter? = byFuel[fuel]
}
