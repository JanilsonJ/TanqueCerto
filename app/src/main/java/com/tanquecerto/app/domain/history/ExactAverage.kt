package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Média de preços. Compara com a soma, e não com a média arredondada, para o limite de 2% ser exato. */
internal class ExactAverage(prices: List<PricePerLiter>) {
    private val count = prices.size
    private val sum = prices.sumOf { it.thousandths.toLong() }

    init {
        require(sum > 0) { "Média sem preço" }
    }

    val rounded: PricePerLiter get() = PricePerLiter(divide(sum, count.toLong()))

    fun levelOf(price: PricePerLiter): PriceLevel {
        val difference = scaledDifference(price)
        return when {
            abs(difference) * PERCENT <= sum * TOLERANCE_PERCENT -> PriceLevel.AVERAGE
            difference < 0 -> PriceLevel.BELOW
            else -> PriceLevel.ABOVE
        }
    }

    /** Sem sinal: o sentido é o de [levelOf]. */
    fun differencePercent(price: PricePerLiter): Int = divide(abs(scaledDifference(price)) * PERCENT, sum)

    /** A diferença para a média, multiplicada pela quantidade de preços. */
    private fun scaledDifference(price: PricePerLiter): Long = price.thousandths.toLong() * count - sum

    private fun divide(value: Long, by: Long): Int =
        BigDecimal.valueOf(value).divide(BigDecimal.valueOf(by), 0, RoundingMode.HALF_UP).intValueExact()

    private companion object {
        /** Diferença, para mais ou para menos, que ainda é "na média". */
        const val TOLERANCE_PERCENT = 2L
        const val PERCENT = 100L
    }
}
