package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal

/** O que a pessoa escolheu informar; o outro é calculado pelo preço. */
enum class AmountKind { LITERS, TOTAL }

/** Hodômetro digitado. É opcional: vazio precisa ser distinto de inválido. */
sealed interface OdometerInput {
    data object Empty : OdometerInput

    data class Km(val value: Int) : OdometerInput

    data object Invalid : OdometerInput
}

/** Cashback por litro digitado. Vazio e zero são a mesma coisa: não há. */
sealed interface CashbackInput {
    data object None : CashbackInput

    data class PerLiter(val value: PricePerLiter) : CashbackInput

    data object Invalid : CashbackInput
}

/** Leitura do que a pessoa digita num abastecimento. Aceita vírgula ou ponto. */
object RefuelInput {
    val MILLILITERS_RANGE: LongRange = 100L..Refuel.MAX_MILLILITERS
    val TOTAL_CENTS_RANGE: LongRange = 100L..Refuel.MAX_TOTAL_CENTS
    val ODOMETER_RANGE: IntRange = 0..Refuel.MAX_ODOMETER_KM

    // As casas são as que o app guarda: uma a mais seria perdida em silêncio.
    private val millesimalFormat = Regex("\\d+([.,]\\d{0,3})?")
    private val centsFormat = Regex("\\d+([.,]\\d{0,2})?")

    // O separador só vale de três em três: em "45,3" ele é decimal, e o hodômetro é inteiro.
    private val odometerFormat = Regex("\\d+|\\d{1,3}([.,]\\d{3})+")

    fun parseMilliliters(text: String): Long? =
        parseScaled(text, millesimalFormat, 3)?.takeIf { it in MILLILITERS_RANGE }

    fun parseTotalCents(text: String): Long? =
        parseScaled(text, centsFormat, 2)?.takeIf { it in TOTAL_CENTS_RANGE }

    /** `null` também quando o informado é possível, mas o calculado a partir dele não é. */
    fun parseAmount(text: String, kind: AmountKind, price: PricePerLiter): RefuelAmount? = when (kind) {
        AmountKind.LITERS -> parseMilliliters(text)?.let { RefuelMath.fromLiters(it, price) }
        AmountKind.TOTAL -> parseTotalCents(text)?.let { RefuelMath.fromTotal(it, price) }
    }?.takeIf { it.milliliters in 1..Refuel.MAX_MILLILITERS && it.totalCents in 1..Refuel.MAX_TOTAL_CENTS }

    fun parseOdometer(text: String): OdometerInput {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return OdometerInput.Empty
        val km = trimmed.takeIf(odometerFormat::matches)
            ?.filter(Char::isDigit)
            ?.toIntOrNull()
            ?.takeIf { it in ODOMETER_RANGE }
        return km?.let { OdometerInput.Km(it) } ?: OdometerInput.Invalid
    }

    /** [price] é o da bomba; sem ele, por ainda não ser válido, só o formato é conferido. */
    fun parseCashback(text: String, price: PricePerLiter?): CashbackInput {
        if (text.isBlank()) return CashbackInput.None
        val thousandths = parseScaled(text, millesimalFormat, 3) ?: return CashbackInput.Invalid
        if (thousandths == 0L) return CashbackInput.None
        val limit = price?.thousandths ?: Int.MAX_VALUE
        return if (thousandths < limit) {
            CashbackInput.PerLiter(PricePerLiter(thousandths.toInt()))
        } else {
            CashbackInput.Invalid
        }
    }

    /** O número em inteiros de 10^-[decimals]; `null` se o texto não serve ou não cabe. */
    private fun parseScaled(text: String, format: Regex, decimals: Int): Long? =
        text.trim().takeIf(format::matches)
            ?.replace(',', '.')
            ?.toBigDecimal()
            ?.movePointRight(decimals)
            ?.takeIf { it <= maxScaled }
            ?.longValueExact()

    private val maxScaled = BigDecimal.valueOf(Long.MAX_VALUE)
}
