package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** O volume e o valor de um abastecimento: um foi informado, o outro foi calculado. */
data class RefuelAmount(val milliliters: Long, val totalCents: Long)

/** Contas entre volume, preço e valor, arredondadas meio para cima. O informado nunca muda. */
object RefuelMath {
    /** Mililitros × milésimos de real por litro, para dar um centavo. */
    internal const val UNITS_PER_CENT = 10_000L

    fun fromLiters(milliliters: Long, price: PricePerLiter) =
        RefuelAmount(milliliters, totalCents(milliliters, price))

    fun fromTotal(totalCents: Long, price: PricePerLiter) =
        RefuelAmount(milliliters(totalCents, price), totalCents)

    fun totalCents(milliliters: Long, price: PricePerLiter): Long =
        divide(milliliters.toBigDecimal() * price.thousandths.toBigDecimal(), UNITS_PER_CENT.toBigDecimal())

    fun milliliters(totalCents: Long, price: PricePerLiter): Long =
        divide(totalCents.toBigDecimal() * UNITS_PER_CENT.toBigDecimal(), price.thousandths.toBigDecimal())

    /** Se os três valores são do mesmo abastecimento, com folga de um centavo e de um mililitro. */
    internal fun matches(milliliters: Long, totalCents: Long, price: PricePerLiter): Boolean =
        abs(milliliters * price.thousandths - totalCents * UNITS_PER_CENT) <= UNITS_PER_CENT + price.thousandths

    private fun divide(value: BigDecimal, by: BigDecimal): Long =
        value.divide(by, 0, RoundingMode.HALF_UP).longValueExact()
}
