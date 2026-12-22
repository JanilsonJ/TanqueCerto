package com.tanquecerto.app.domain.history

import java.math.BigDecimal
import java.math.RoundingMode

/** Economia somada de uma lista de abastecimentos. Negativa quando a pessoa escolheu o mais caro. */
data class RefuelSavings(
    val cents: Long,
    /** Quantos entraram na conta: sem a outra opção conhecida, o abastecimento fica de fora. */
    val counted: Int,
    val total: Int
) {
    companion object {
        private val unitsPerCent = BigDecimal.valueOf(RefuelMath.UNITS_PER_CENT)

        fun of(refuels: List<Refuel>): RefuelSavings {
            val known = refuels.mapNotNull(::centsOf)
            return RefuelSavings(known.sum(), known.size, refuels.size)
        }

        /**
         * O que a outra opção custaria para rodar o mesmo, menos o que foi gasto já sem o cashback.
         * `null` quando a outra opção não é conhecida.
         */
        fun centsOf(refuel: Refuel): Long? {
            val other = refuel.compared ?: return null
            val otherCents = (refuel.milliliters.toBigDecimal() * other.price.thousandths.toBigDecimal())
                .divide(BigDecimal.valueOf(other.relativeYield) * unitsPerCent, 0, RoundingMode.HALF_UP)
                .longValueExact()
            return otherCents - refuel.netCents
        }
    }
}
