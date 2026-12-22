package com.tanquecerto.app.domain

data class FuelCost(
    val fuel: Fuel,
    val price: PricePerLiter,
    val costPerKm: Double,
    /** Quanto este combustível custa a mais, por tanque, que o vencedor. Zero no vencedor. */
    val extraPerTank: Double
)

/** Resultado tipado da comparação. Cada tela escolhe as palavras. */
sealed interface Comparison {
    /** [ranking] vai do menor para o maior custo por km; [against] é o melhor do outro tipo. */
    data class Winner(val ranking: List<FuelCost>, val savingsPerTank: Double, val against: Fuel) : Comparison

    data class Tie(val ranking: List<FuelCost>, val differencePerTank: Double) : Comparison

    /** Sem carro: [ratio] é o preço do etanol dividido pelo da gasolina. */
    data class Estimate(val likely: FuelType, val ratio: Double) : Comparison

    data class MissingPrice(val missing: FuelType, val known: FuelPrices) : Comparison

    data class MissingConsumption(val missing: FuelType) : Comparison

    data object NoPrices : Comparison
}
