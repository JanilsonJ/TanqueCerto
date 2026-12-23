package com.tanquecerto.app.domain

import kotlin.math.roundToInt

enum class DistancePeriod { WEEK, MONTH }

/**
 * Um mês rodando com um combustível. [liters], [cents] e [refuelEveryDays] são nulos sem o consumo
 * do carro. [cents] já é sem o cashback. [refuelEveryDays] supõe um tanque inteiro a cada abastecimento.
 */
data class MonthlyFuel(
    val fuel: Fuel,
    /** O da bomba. */
    val price: PricePerLiter,
    val liters: Double?,
    val cents: Long?,
    val refuelEveryDays: Int?,
    val cashback: PricePerLiter? = null
)

/** Quanto o combustível mais barato de um tipo poupa no mês em relação ao outro tipo. */
data class MonthlySaving(val cheaper: Fuel, val other: Fuel, val cents: Long)

object MonthlyEstimate {
    private const val WEEKS_PER_YEAR = 52.0
    private const val MONTHS_PER_YEAR = 12.0
    private const val DAYS_PER_YEAR = 365.0

    fun monthlyKm(km: Double, period: DistancePeriod): Double = when (period) {
        DistancePeriod.WEEK -> km * WEEKS_PER_YEAR / MONTHS_PER_YEAR
        DistancePeriod.MONTH -> km
    }

    /** Os combustíveis do motor, do mais barato ao mais caro; sem consumo vai para o fim. */
    fun fuels(monthlyKm: Double, prices: FuelPrices, vehicle: Vehicle): List<MonthlyFuel> =
        vehicle.engine.fuels.mapNotNull { fuel ->
            val price = prices[fuel] ?: return@mapNotNull null
            val cashback = prices.cashback[fuel]
            val kmPerLiter = vehicle.pumpKmPerLiter(fuel.type)
                ?: return@mapNotNull MonthlyFuel(fuel, price, null, null, null, cashback)
            // A conta de um mês é a de uma viagem com essa distância.
            val cost = TripCalculator.cost(
                TripPlan(
                    monthlyKm, roundTrip = false, price.minusCashback(cashback), kmPerLiter, vehicle.tankOrDefaultLiters
                )
            )
            val litersPerDay = cost.liters * MONTHS_PER_YEAR / DAYS_PER_YEAR
            val days = (cost.tankLiters / litersPerDay).roundToInt().coerceAtLeast(1)
            MonthlyFuel(fuel, price, cost.liters, cost.fuelCents, days, cashback)
        }.sortedWith(compareBy(nullsLast<Long>()) { it.cents })

    /**
     * Etanol contra a gasolina mais barata, com [fuels] já em ordem. Nulo sem os dois lados, como em
     * motor de um tipo só.
     */
    fun saving(fuels: List<MonthlyFuel>): MonthlySaving? {
        val priced = fuels.filter { it.cents != null }
        val cheaper = priced.firstOrNull() ?: return null
        val other = priced.firstOrNull { it.fuel.type != cheaper.fuel.type } ?: return null
        return MonthlySaving(cheaper.fuel, other.fuel, other.cents!! - cheaper.cents!!)
    }
}
