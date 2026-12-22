package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Texto dos números mostrados na tela, sempre em pt-BR. Arredonda meio para cima. */
object Formatters {
    private val locale = Locale.forLanguageTag("pt-BR")

    private const val CURRENCY = "R$ "
    private const val MONEY_DECIMALS = 2
    private const val FINE_DECIMALS = 3
    private const val THOUSANDTHS_PER_CENT = 10
    private const val MIN_CONSUMPTION_DECIMALS = 1
    private const val MAX_CONSUMPTION_DECIMALS = 2

    /** "R$ 4,09"; com três casas só quando o preço tem milésimos. */
    fun price(price: PricePerLiter): String = CURRENCY + priceValue(price)

    /** O preço sem "R$", para campos de edição e para "litro a 4,09". */
    fun priceValue(price: PricePerLiter): String {
        val decimals = if (price.thousandths % THOUSANDTHS_PER_CENT == 0) MONEY_DECIMALS else FINE_DECIMALS
        return number(BigDecimal.valueOf(price.thousandths.toLong(), FINE_DECIMALS), decimals)
    }

    /** Valor em reais por tanque. */
    fun money(reais: Double): String = CURRENCY + number(BigDecimal.valueOf(reais), MONEY_DECIMALS)

    /**
     * Recebe a lista inteira porque a precisão é do conjunto: se dois valores ficarem iguais com
     * duas casas, todos saem com três.
     */
    fun costsPerKm(costs: List<Double>): List<String> {
        fun format(decimals: Int) = costs.map { CURRENCY + number(BigDecimal.valueOf(it), decimals) }
        val short = format(MONEY_DECIMALS)
        return if (short.distinct().size == short.size) short else format(FINE_DECIMALS)
    }

    /** Corte do carro (razão de 0 a 1) com uma casa: "69,9%". */
    fun cutoff(ratio: Double): String = number(percent(ratio), 1) + "%"

    /** Razão da estimativa sem carro, inteira: "66%". */
    fun estimateRatio(ratio: Double): String = number(percent(ratio), 0) + "%"

    /** "13,3"; "10,0"; até duas casas, o que cobre a média do uso misto. */
    fun consumption(kmPerLiter: Double): String {
        val exact = BigDecimal.valueOf(kmPerLiter)
            .setScale(MAX_CONSUMPTION_DECIMALS, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return number(exact, exact.scale().coerceAtLeast(MIN_CONSUMPTION_DECIMALS))
    }

    /** Valor guardado em centavos. */
    fun cents(cents: Long): String = CURRENCY + number(BigDecimal.valueOf(cents, MONEY_DECIMALS), MONEY_DECIMALS)

    /** "24,4 L". */
    fun liters(liters: Double): String = number(BigDecimal.valueOf(liters), 1) + " L"

    /** "244 km", sem casas: é uma estimativa. */
    fun distance(km: Double): String = number(BigDecimal.valueOf(km), 0) + " km"

    private fun percent(ratio: Double): BigDecimal = BigDecimal.valueOf(ratio).movePointRight(2)

    private fun number(value: BigDecimal, decimals: Int): String =
        String.format(locale, "%,.${decimals}f", value)
}
