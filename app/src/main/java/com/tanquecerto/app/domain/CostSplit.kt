package com.tanquecerto.app.domain

/**
 * Divisão sem perder centavos: [higherPayers] pagam um centavo a mais que os demais, e a soma é o
 * total.
 */
data class CostSplit(val payers: Int, val baseCents: Long, val higherPayers: Int) {
    val higherCents: Long get() = baseCents + 1
    val basePayers: Int get() = payers - higherPayers

    companion object {
        /** [people] conta o motorista e precisa ser ao menos 2, para alguém sempre pagar. */
        fun of(totalCents: Long, people: Int, driverPays: Boolean): CostSplit {
            require(people >= 2) { "Dividir pede ao menos duas pessoas" }
            val payers = if (driverPays) people else people - 1
            return CostSplit(payers, totalCents / payers, (totalCents % payers).toInt())
        }
    }
}
