package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.PricePerLiter
import java.math.BigDecimal
import java.math.RoundingMode

/** "Vale ir até o outro posto?" Os preços são do mesmo combustível, já sem o cashback. */
data class DetourPlan(
    val priceHere: PricePerLiter,
    val priceThere: PricePerLiter,
    /** Quanto a pessoa vai abastecer, em qualquer um dos dois. */
    val milliliters: Long,
    /**
     * Tudo o que se roda a mais por causa do desvio, ida e volta. A conta não dobra nada: quem está
     * de passagem pode não voltar pelo mesmo caminho.
     */
    val extraKm: Double,
    val kmPerLiter: Double
) {
    init {
        require(priceHere.thousandths > 0 && priceThere.thousandths > 0) { "Preço precisa ser positivo" }
        require(milliliters in 1..Refuel.MAX_MILLILITERS) { "Volume fora do possível" }
        require(extraKm in 0.0..MAX_EXTRA_KM) { "Desvio fora do possível" }
        require(kmPerLiter > 0 && kmPerLiter.isFinite()) { "Consumo precisa ser positivo" }
    }

    companion object {
        const val MAX_EXTRA_KM = 20_000.0
    }
}

/** Valores em centavos. */
data class DetourResult(
    /** O que se poupa no abastecimento; negativo se o outro posto for mais caro. */
    val savingsCents: Long,
    /** O combustível gasto para rodar o desvio. */
    val detourCents: Long,
    /** O desvio com que o saldo zera, arredondado para baixo por ser um limite. */
    val maxExtraKm: Double
) {
    val balanceCents: Long get() = savingsCents - detourCents
    val isWorthIt: Boolean get() = balanceCents > 0
}

object DetourCalculator {
    private val unitsPerCent = BigDecimal.valueOf(RefuelMath.UNITS_PER_CENT)
    private val thousandthsPerCent = BigDecimal.TEN
    private val millilitersPerLiter = BigDecimal.valueOf(1_000L)
    private const val LIMIT_DECIMALS = 1

    /**
     * O combustível do desvio custa o preço de lá: é no outro posto, já com o tanque cheio dele,
     * que a pessoa repõe o que gastou para chegar e para voltar.
     */
    fun calculate(plan: DetourPlan): DetourResult {
        val milliliters = plan.milliliters.toBigDecimal()
        val kmPerLiter = BigDecimal.valueOf(plan.kmPerLiter)
        val there = plan.priceThere.thousandths.toBigDecimal()
        val difference = plan.priceHere.thousandths.toBigDecimal() - there
        return DetourResult(
            savingsCents = (milliliters * difference).divide(unitsPerCent, 0, RoundingMode.HALF_UP).longValueExact(),
            detourCents = (BigDecimal.valueOf(plan.extraKm) * there)
                .divide(kmPerLiter * thousandthsPerCent, 0, RoundingMode.HALF_UP)
                .longValueExact(),
            maxExtraKm = (milliliters * difference * kmPerLiter)
                .divide(millilitersPerLiter * there, LIMIT_DECIMALS, RoundingMode.DOWN)
                .max(BigDecimal.ZERO)
                .toDouble()
        )
    }
}
