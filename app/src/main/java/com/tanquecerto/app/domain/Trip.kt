package com.tanquecerto.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.ceil

/** Uma viagem a calcular. [distanceKm] é a de um sentido; pedágio e estacionamento já são o total. */
data class TripPlan(
    val distanceKm: Double,
    val roundTrip: Boolean,
    val price: PricePerLiter,
    val kmPerLiter: Double,
    val tankLiters: Int?,
    val tollCents: Long = 0,
    val parkingCents: Long = 0
)

/** Valores em centavos, para a soma e a divisão baterem. */
data class TripCost(
    val totalKm: Double,
    val liters: Double,
    val fuelCents: Long,
    val tollCents: Long,
    val parkingCents: Long,
    /** Paradas para abastecer, supondo saída de tanque cheio. */
    val refuels: Int,
    val tankLiters: Int,
    val tankInformed: Boolean
) {
    val totalCents: Long get() = fuelCents + tollCents + parkingCents
}

object TripCalculator {
    private const val ROUND_TRIP_LEGS = 2

    /** Evita que um resto de ponto flutuante vire uma parada: 50,000000001 L cabem em 50 L. */
    private const val TANK_SLACK = 1e-9

    fun cost(plan: TripPlan): TripCost {
        val totalKm = if (plan.roundTrip) plan.distanceKm * ROUND_TRIP_LEGS else plan.distanceKm
        val liters = totalKm / plan.kmPerLiter
        val tank = plan.tankLiters ?: FuelRules.DEFAULT_TANK_LITERS
        // Multiplica antes de dividir, para o arredondamento ao centavo ser o da conta exata.
        val fuelCents = BigDecimal.valueOf(totalKm)
            .multiply(BigDecimal.valueOf(plan.price.thousandths.toLong(), 1))
            .divide(BigDecimal.valueOf(plan.kmPerLiter), 0, RoundingMode.HALF_UP)
            .longValueExact()
        return TripCost(
            totalKm = totalKm,
            liters = liters,
            fuelCents = fuelCents,
            tollCents = plan.tollCents,
            parkingCents = plan.parkingCents,
            refuels = (ceil(liters / tank - TANK_SLACK).toInt() - 1).coerceAtLeast(0),
            tankLiters = tank,
            tankInformed = plan.tankLiters != null
        )
    }
}
