package com.tanquecerto.app.domain.history

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Um mês com ao menos um abastecimento. */
data class MonthlySummary(
    val month: YearMonth,
    /** Do mais novo ao mais antigo, como na lista. */
    val refuels: List<Refuel>,
    /** O que foi pago na bomba. */
    val totalCents: Long,
    val cashbackCents: Long,
    val milliliters: Long,
    /** O gasto líquido menos o do mês imediatamente anterior; `null` sem abastecimento nele. */
    val changeCents: Long?
) {
    val netCents: Long get() = totalCents - cashbackCents

    companion object {
        /**
         * Os meses com abastecimento, do mais novo ao mais antigo. [vehicleId] nulo soma todos os
         * veículos.
         */
        fun byMonth(refuels: List<Refuel>, zone: ZoneId, vehicleId: String? = null): List<MonthlySummary> {
            val byMonth = refuels
                .filter { vehicleId == null || it.vehicleId == vehicleId }
                .sortedWith(Refuel.chronological)
                .groupBy { YearMonth.from(Instant.ofEpochMilli(it.atMillis).atZone(zone)) }
            return byMonth.map { (month, ofMonth) -> summarize(month, ofMonth, byMonth[month.minusMonths(1)].orEmpty()) }
                .sortedByDescending { it.month }
        }

        private fun summarize(month: YearMonth, refuels: List<Refuel>, previous: List<Refuel>) = MonthlySummary(
            month = month,
            refuels = refuels.reversed(),
            totalCents = refuels.sumOf { it.totalCents },
            cashbackCents = refuels.sumOf { it.cashbackCents },
            milliliters = refuels.sumOf { it.milliliters },
            changeCents = if (previous.isEmpty()) null else refuels.netCents() - previous.netCents()
        )

        private fun List<Refuel>.netCents(): Long = sumOf { it.netCents }
    }
}
