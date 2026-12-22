package com.tanquecerto.app.domain.history

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Diferença do gasto líquido para o mês anterior. Positiva quando o mês saiu mais caro. */
data class MonthlyChange(
    val differenceCents: Long,
    /** 0,12 é 12% a mais. `null` quando o mês anterior não teve gasto líquido. */
    val ratio: Double?
)

/** Um mês com ao menos um abastecimento. */
data class MonthlySummary(
    val month: YearMonth,
    /** Do mais novo ao mais antigo, como na lista. */
    val refuels: List<Refuel>,
    /** O que foi pago na bomba. */
    val totalCents: Long,
    val cashbackCents: Long,
    val milliliters: Long,
    /**
     * Distância entre os hodômetros registrados, desde o último do mês anterior, se houver. Pode
     * não cobrir o mês inteiro, e por isso não serve para calcular consumo. `null` se falta km de
     * algum dos veículos do mês.
     */
    val km: Int?,
    val savings: RefuelSavings,
    /** `null` sem abastecimento no mês imediatamente anterior. */
    val change: MonthlyChange?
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
            km = drivenKm(refuels, previous),
            savings = RefuelSavings.of(refuels),
            change = if (previous.isEmpty()) null else change(refuels.netCents(), previous.netCents())
        )

        private fun change(current: Long, previous: Long): MonthlyChange {
            val difference = current - previous
            return MonthlyChange(difference, if (previous == 0L) null else difference.toDouble() / previous)
        }

        /** Um veículo sem km tornaria a soma menor que a real: melhor não mostrar. */
        private fun drivenKm(refuels: List<Refuel>, previous: List<Refuel>): Int? {
            val previousByVehicle = previous.groupBy { it.vehicleId }
            return refuels.groupBy { it.vehicleId }
                .map { (vehicleId, ofVehicle) ->
                    val start = previousByVehicle[vehicleId].orEmpty().lastOrNull { it.odometerKm != null }
                    vehicleKm(listOfNotNull(start) + ofVehicle) ?: return null
                }
                .sum()
        }

        private fun vehicleKm(refuels: List<Refuel>): Int? {
            if (!refuels.hasGrowingOdometer()) return null
            val odometers = refuels.mapNotNull { it.odometerKm }
            if (odometers.isEmpty()) return null
            return (odometers.last() - odometers.first()).takeIf { it > 0 }
        }

        private fun List<Refuel>.netCents(): Long = sumOf { it.netCents }
    }
}
