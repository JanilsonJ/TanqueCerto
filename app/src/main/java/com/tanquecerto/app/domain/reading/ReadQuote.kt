package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote

/** Preços atribuídos a um rótulo. [sources] são os textos de onde eles vieram. */
internal class ReadQuote(val label: Token, val sources: List<Token>, val isAdditive: Boolean = label.isAdditive) {
    private val prices: List<PricePerLiter> = sources.flatMap { it.prices }.distinct().take(MAX_PRICES)

    val isFull: Boolean get() = prices.size == MAX_PRICES

    fun with(source: Token) = ReadQuote(label, sources + source, isAdditive)

    fun without(source: Token) = ReadQuote(label, sources - source, isAdditive)

    /** O "Aditivado" veio em um texto depois do nome. */
    fun additive() = ReadQuote(label, sources, isAdditive = true)

    /** `null` quando não há preço ou quando os dois lidos não podem ser do mesmo litro. */
    fun toPriceQuote(): PriceQuote? {
        val highest = prices.maxOrNull() ?: return null
        val lowest = prices.min()
        return when {
            lowest == highest || lowest.isBelow(MAX_DISCOUNT_RATIO, highest) -> PriceQuote(highest)
            lowest.isBelow(MIN_SAME_FUEL_RATIO, highest) -> null
            else -> PriceQuote(highest, lowest)
        }
    }

    companion object {
        /** O normal e o promocional. */
        private const val MAX_PRICES = 2

        /**
         * Dois preços do mesmo combustível não se afastam mais que isto. Nos postos lidos, o
         * promocional fica acima de 80% do normal.
         */
        private const val MIN_SAME_FUEL_RATIO = 0.7

        /** Até esta fração, o valor menor é o tamanho de um desconto; entre as duas, não se sabe. */
        private const val MAX_DISCOUNT_RATIO = 0.4

        private fun PricePerLiter.isBelow(ratio: Double, reference: PricePerLiter) =
            thousandths < reference.thousandths * ratio

        /**
         * Falso quando os valores de um produto variam demais para serem todos preço do litro dele. É
         * sinal de preços trocados entre os nomes, e por isso a tela inteira fica suspeita. A gasolina de
         * alta octanagem não se compara com a aditivada: custa bem mais.
         */
        fun arePlausibleTogether(quotes: List<ReadQuote>): Boolean =
            quotes.groupBy { it.label.label }.values.all { sameProduct ->
                val prices = sameProduct.mapNotNull { it.toPriceQuote()?.regularPrice }
                val highest = prices.maxOrNull()
                highest == null || prices.none { it.isBelow(MIN_SAME_FUEL_RATIO, highest) }
            }
    }
}
