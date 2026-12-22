package com.tanquecerto.app.ui.settings

import com.tanquecerto.app.domain.FuelRules
import kotlin.math.roundToInt

/** As contas do controle − / valor / +, em centavos para não acumular erro de arredondamento. */
object PremiumTolerance {
    const val STEP_CENTS = 5
    private const val CENTS_PER_REAL = 100.0
    val MIN_CENTS = cents(FuelRules.PREMIUM_TOLERANCE_RANGE.start)
    val MAX_CENTS = cents(FuelRules.PREMIUM_TOLERANCE_RANGE.endInclusive)

    fun cents(reais: Double): Int = (reais * CENTS_PER_REAL).roundToInt()

    fun reais(cents: Int): Double = cents / CENTS_PER_REAL

    /** Um valor antigo fora dos múltiplos, como 0,17, vai para o múltiplo seguinte ou anterior. */
    fun increase(cents: Int): Int = ((cents / STEP_CENTS + 1) * STEP_CENTS).coerceAtMost(MAX_CENTS)

    fun decrease(cents: Int): Int = ((cents - 1) / STEP_CENTS * STEP_CENTS).coerceAtLeast(MIN_CENTS)
}
