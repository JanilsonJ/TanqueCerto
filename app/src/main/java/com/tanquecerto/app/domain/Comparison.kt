package com.tanquecerto.app.domain

data class FuelCost(
    val fuel: Fuel,
    /** O da bomba. */
    val price: PricePerLiter,
    /** Já sem o cashback, se houver. */
    val costPerKm: Double,
    /** Quanto este combustível custa a mais, por tanque, que o vencedor. Zero nele e quando não há um. */
    val extraPerTank: Double,
    val cashback: PricePerLiter? = null
) {
    val netPrice: PricePerLiter get() = price.minusCashback(cashback)
}

/** Resultado tipado da comparação. Cada tela escolhe as palavras. */
sealed interface Comparison {
    /** [ranking] vai do menor para o maior custo por km; [against] é o melhor do outro tipo. */
    data class Winner(val ranking: List<FuelCost>, val savingsPerTank: Double, val against: Fuel) : Comparison

    data class Tie(val ranking: List<FuelCost>, val differencePerTank: Double) : Comparison

    /**
     * Motor de um tipo só: quanto custa rodar, do menor para o maior, sem apontar vencedor. O diesel
     * S10 é obrigatório em muitos veículos, então o app nunca sugere um diesel no lugar do outro.
     */
    data class SingleFuel(val ranking: List<FuelCost>) : Comparison

    /** Sem carro: [ratio] é o preço do etanol dividido pelo da gasolina, os dois sem o cashback. */
    data class Estimate(val likely: FuelType, val ratio: Double) : Comparison

    /**
     * Falta preço de [missing]. [known] traz só o que serve ao motor e vem vazio quando nenhum preço
     * lido serve.
     */
    data class MissingPrice(val missing: FuelType, val known: FuelPrices) : Comparison

    data class MissingConsumption(val missing: FuelType) : Comparison

    data object NoPrices : Comparison
}

/** Do menor para o maior custo por km; vazio quando não deu para calcular. */
val Comparison.costs: List<FuelCost>
    get() = when (this) {
        is Comparison.Winner -> ranking
        is Comparison.Tie -> ranking
        is Comparison.SingleFuel -> ranking
        is Comparison.Estimate, is Comparison.MissingPrice, is Comparison.MissingConsumption, Comparison.NoPrices ->
            emptyList()
    }
