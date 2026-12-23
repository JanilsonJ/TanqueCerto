package com.tanquecerto.app.domain

/** O que um valor em reais compra de um combustível. [km] é nulo sem o consumo do carro. */
data class FuelRange(val fuel: Fuel, val price: PricePerLiter, val liters: Double, val km: Double?)

object FuelBudget {
    /**
     * Os combustíveis do motor, do que roda mais para o que roda menos; sem consumo vai para o fim. O
     * preço é o da bomba: o cashback volta depois e não põe litros no tanque.
     */
    fun ranges(amount: Double, prices: FuelPrices, vehicle: Vehicle): List<FuelRange> =
        vehicle.engine.fuels.mapNotNull { fuel ->
            val price = prices[fuel] ?: return@mapNotNull null
            val liters = amount / price.reais
            FuelRange(fuel, price, liters, vehicle.pumpKmPerLiter(fuel.type)?.let { it * liters })
        }.sortedByDescending { it.km ?: -1.0 }
}
