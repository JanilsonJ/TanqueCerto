package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Texto dos números mostrados na tela, sempre em pt-BR. Arredonda meio para cima. */
object Formatters {
    private val locale = Locale.forLanguageTag("pt-BR")

    // O espaço é do que não quebra: "R$" e o valor, ou o número e a unidade, ficam na mesma linha.
    private const val CURRENCY = "R$\u00A0"
    private const val LITERS = "\u00A0L"
    private const val KILOMETERS = "\u00A0km"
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
    fun estimateRatio(ratio: Double): String = wholePercent(ratio)

    /** "12%". */
    fun wholePercent(ratio: Double): String = number(percent(ratio), 0) + "%"

    /** "13,3"; "10,0"; até duas casas, o que cobre a média do uso misto. */
    fun consumption(kmPerLiter: Double): String {
        val exact = BigDecimal.valueOf(kmPerLiter)
            .setScale(MAX_CONSUMPTION_DECIMALS, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return number(exact, exact.scale().coerceAtLeast(MIN_CONSUMPTION_DECIMALS))
    }

    /** Valor guardado em centavos. */
    fun cents(cents: Long): String = CURRENCY + number(BigDecimal.valueOf(cents, MONEY_DECIMALS), MONEY_DECIMALS)

    /** Valor em centavos mostrado sem eles: "R$ 483". */
    fun wholeReais(cents: Long): String = CURRENCY + number(BigDecimal.valueOf(cents, MONEY_DECIMALS), 0)

    /** O valor sem "R$" nem separador de milhar, para campos de edição: "1250,00". */
    fun centsValue(cents: Long): String = plain(BigDecimal.valueOf(cents, MONEY_DECIMALS))

    /** Litros exatos, sem unidade nem zeros à direita, para campos de edição: "38,521", "40". */
    fun litersValue(milliliters: Long): String =
        plain(BigDecimal.valueOf(milliliters, FINE_DECIMALS).stripTrailingZeros())

    /** "24,4 L". */
    fun liters(liters: Double): String = number(BigDecimal.valueOf(liters), 1) + LITERS

    /** "244 km", sem casas: é uma estimativa. */
    fun distance(km: Double): String = number(BigDecimal.valueOf(km), 0) + KILOMETERS

    /** "dezembro". */
    fun monthName(month: YearMonth): String = month.month.getDisplayName(TextStyle.FULL, locale)

    /** "dezembro de 2026". */
    fun month(month: YearMonth): String = "${monthName(month)} de ${month.year}"

    /** "dez". O Android e o Java discordam sobre o ponto da abreviatura. */
    fun shortMonth(month: YearMonth): String =
        month.month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")

    /** "13 dez", ou "13 dez 2025" para uma data de outro ano. */
    fun shortDate(date: LocalDate, showYear: Boolean): String {
        val day = "${date.dayOfMonth} ${shortMonth(YearMonth.from(date))}"
        return if (showYear) "$day ${date.year}" else day
    }

    private fun percent(ratio: Double): BigDecimal = BigDecimal.valueOf(ratio).movePointRight(2)

    /** Só o que os leitores de campo aceitam: vírgula e algarismos. */
    private fun plain(value: BigDecimal): String = value.toPlainString().replace('.', ',')

    private fun number(value: BigDecimal, decimals: Int): String =
        String.format(locale, "%,.${decimals}f", value)
}
