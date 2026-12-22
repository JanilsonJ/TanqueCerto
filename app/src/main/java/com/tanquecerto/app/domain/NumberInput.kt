package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.history.GasolineReminder
import java.math.BigDecimal

/** Tanque digitado. Vazio é válido (não informado) e precisa ser distinto de inválido. */
sealed interface TankInput {
    data object Empty : TankInput

    data class Liters(val value: Int) : TankInput

    data object Invalid : TankInput
}

/** Leitura do que a pessoa digita. Aceita vírgula ou ponto. */
object NumberInput {
    val PRICE_RANGE: ClosedRange<PricePerLiter> = PricePerLiter(1_000)..PricePerLiter(15_000)
    val AMOUNT_RANGE: ClosedRange<Double> = 1.0..10_000.0
    val DISTANCE_RANGE: ClosedRange<Double> = 1.0..20_000.0
    val PEOPLE_RANGE: IntRange = 2..20
    private val distanceFormat = Regex("\\d+([.,]\\d?)?")
    private val amountFormat = Regex("\\d+([.,]\\d{0,2})?")

    // Até três casas: o preço é guardado em milésimos, e uma quarta casa seria perdida em silêncio.
    private val priceFormat = Regex("\\d+([.,]\\d{0,3})?")
    private val consumptionFormat = Regex("\\d+([.,]\\d*)?")
    private val wholeFormat = Regex("\\d+")

    fun parsePrice(text: String): PricePerLiter? {
        val reais = parseDecimal(text, priceFormat) ?: return null
        val inRange = reais >= PRICE_RANGE.start.toReais() && reais <= PRICE_RANGE.endInclusive.toReais()
        return if (inRange) PricePerLiter(reais.movePointRight(3).intValueExact()) else null
    }

    /** A faixa é a do tipo de veículo. */
    fun parseConsumption(text: String, kind: VehicleKind): Double? =
        parseDecimal(text, consumptionFormat)?.toDouble()?.takeIf { it in kind.consumptionRange }

    /** Quanto a pessoa vai gastar, em reais. */
    fun parseAmount(text: String): Double? =
        parseDecimal(text, amountFormat)?.toDouble()?.takeIf { it in AMOUNT_RANGE }

    fun parseDistance(text: String): Double? =
        parseDecimal(text, distanceFormat)?.toDouble()?.takeIf { it in DISTANCE_RANGE }

    /** Pedágio ou estacionamento, em centavos. Vazio vale zero; nulo é texto que não serve. */
    fun parseFeeCents(text: String): Long? {
        if (text.isBlank()) return 0
        val reais = parseDecimal(text, amountFormat) ?: return null
        if (reais.toDouble() > AMOUNT_RANGE.endInclusive) return null
        return reais.movePointRight(2).longValueExact()
    }

    /** Pessoas no carro, contando o motorista. */
    fun parsePeople(text: String): Int? =
        text.trim().takeIf(wholeFormat::matches)?.toIntOrNull()?.takeIf { it in PEOPLE_RANGE }

    fun parseTank(text: String, kind: VehicleKind): TankInput {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return TankInput.Empty
        val liters = trimmed.takeIf(wholeFormat::matches)?.toIntOrNull()?.takeIf { it in kind.tankRange }
        return liters?.let { TankInput.Liters(it) } ?: TankInput.Invalid
    }

    /** De quantos em quantos km lembrar do tanque de gasolina. */
    fun parseReminderInterval(text: String): Int? =
        text.trim().takeIf(wholeFormat::matches)?.toIntOrNull()?.takeIf { it in GasolineReminder.INTERVAL_RANGE_KM }

    private fun parseDecimal(text: String, format: Regex): BigDecimal? =
        text.trim().takeIf(format::matches)?.replace(',', '.')?.toBigDecimal()

    private fun PricePerLiter.toReais(): BigDecimal = BigDecimal.valueOf(thousandths.toLong(), 3)
}
