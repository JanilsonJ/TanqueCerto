package com.tanquecerto.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/**
 * Compara os combustíveis pelo custo por km. As decisões nos limites (empate, ordem, regra sem carro) usam
 * [BigDecimal]: em `Double`, 4,20/7 e 6,00/10 não são iguais.
 */
object FuelComparator {
    private const val THOUSANDTHS_PER_REAL = 1000
    private const val THOUSANDTHS_PER_CENT = 10

    private val tieRatio = BigDecimal.ONE + BigDecimal.valueOf(FuelRules.TIE_THRESHOLD)
    private val ruleOfThumb = BigDecimal.valueOf(FuelRules.ETHANOL_RULE_OF_THUMB)

    /** [price] já é sem o cashback. */
    private class Option(val fuel: Fuel, price: PricePerLiter, val kmPerLiter: Double) {
        val costPerKm: Double = price.reais / kmPerLiter
        private val exactPrice = price.thousandths.toBigDecimal()
        private val exactKmPerLiter = BigDecimal.valueOf(kmPerLiter)

        /** `preço / consumo` comparado por multiplicação cruzada, sem divisão nem arredondamento. */
        fun compareCost(other: Option): Int =
            (exactPrice * other.exactKmPerLiter).compareTo(other.exactPrice * exactKmPerLiter)

        fun isTiedWith(cheaper: Option): Boolean =
            exactPrice * cheaper.exactKmPerLiter < cheaper.exactPrice * exactKmPerLiter * tieRatio
    }

    fun compare(prices: FuelPrices, vehicle: Vehicle?): Comparison {
        if (prices.isEmpty) return Comparison.NoPrices
        val engine = vehicle.engineOrFlex
        val usable = prices.acceptedBy(engine)
        val knownTypes = usable.byFuel.keys.map { it.type }.toSet()
        engine.fuelTypes.firstOrNull { it !in knownTypes }
            ?.let { return Comparison.MissingPrice(it, usable) }
        if (vehicle == null) return estimate(usable)

        val options = usable.byFuel.map { (fuel, price) ->
            val kmPerLiter = vehicle.pumpKmPerLiter(fuel.type)
                ?: return Comparison.MissingConsumption(fuel.type)
            Option(fuel, price.minusCashback(usable.cashback[fuel]), kmPerLiter)
        }.sortedWith(Comparator<Option> { a, b -> a.compareCost(b) }.thenBy { it.fuel })

        fun cost(option: Option, extraPerTank: Double) = FuelCost(
            option.fuel, usable.byFuel.getValue(option.fuel), option.costPerKm, extraPerTank, usable.cashback[option.fuel]
        )

        val winner = options.first()
        val adversary = options.firstOrNull { it.fuel.type != winner.fuel.type }
            ?: return Comparison.SingleFuel(options.map { cost(it, extraPerTank = 0.0) })
        val kmPerTank = vehicle.tankOrDefaultLiters * winner.kmPerLiter
        // Custos exatamente iguais podem diferir no último bit do Double e dar "-0,00".
        fun extraPerTank(option: Option) =
            ((option.costPerKm - winner.costPerKm) * kmPerTank).coerceAtLeast(0.0)

        val ranking = options.map { cost(it, extraPerTank(it)) }
        return if (adversary.isTiedWith(winner)) {
            Comparison.Tie(ranking, extraPerTank(adversary))
        } else {
            Comparison.Winner(ranking, extraPerTank(adversary), adversary.fuel)
        }
    }

    /** Consumo no etanol dividido pelo da gasolina do posto; `null` quando o motor não usa os dois. */
    fun ethanolCutoff(vehicle: Vehicle): Double? {
        val ethanol = vehicle.pumpKmPerLiter(FuelType.ETHANOL) ?: return null
        val gasoline = vehicle.pumpKmPerLiter(FuelType.GASOLINE) ?: return null
        return ethanol / gasoline
    }

    /** "Vale até": arredonda para baixo ao centavo, porque é um limite. */
    fun maxEthanolPrice(vehicle: Vehicle, gasoline: PricePerLiter): PricePerLiter? {
        val ethanolKm = vehicle.pumpKmPerLiter(FuelType.ETHANOL) ?: return null
        val gasolineKm = vehicle.pumpKmPerLiter(FuelType.GASOLINE) ?: return null
        val cents = (gasoline.thousandths.toBigDecimal() * BigDecimal.valueOf(ethanolKm)).divide(
            BigDecimal.valueOf(gasolineKm) * THOUSANDTHS_PER_CENT.toBigDecimal(), 0, RoundingMode.DOWN
        )
        return PricePerLiter(cents.intValueExact() * THOUSANDTHS_PER_CENT)
    }

    /**
     * Quanto a aditivada custa a mais por litro, em reais e sem o cashback, quando a comum é a mais
     * barata de rodar e a diferença cabe na [tolerance]. Vale também para motor só a gasolina: é
     * justamente entre as duas que a pessoa escolhe. `null` quando não há o que avisar.
     */
    fun premiumSurcharge(prices: FuelPrices, comparison: Comparison, tolerance: Double): Double? {
        val cheapest = when (comparison) {
            is Comparison.Winner -> comparison.ranking.first().fuel
            is Comparison.SingleFuel -> comparison.ranking.first().fuel
            is Comparison.Tie, is Comparison.Estimate, is Comparison.MissingPrice,
            is Comparison.MissingConsumption, Comparison.NoPrices -> return null
        }
        if (cheapest != Fuel.REGULAR) return null
        val regular = prices.net(Fuel.REGULAR) ?: return null
        val premium = prices.net(Fuel.PREMIUM) ?: return null
        val difference = premium.thousandths - regular.thousandths
        // A tolerância vem de um Float salvo (0,35 vira 0,3499999): compara em milésimos.
        val limit = (tolerance * THOUSANDTHS_PER_REAL).roundToInt()
        return if (difference in 1..limit) PricePerLiter(difference).reais else null
    }

    /** Preço do etanol dividido pelo da gasolina, sem os cashbacks: a comum ou, sem ela, a aditivada. */
    fun ethanolRatio(prices: FuelPrices): Double? {
        val ethanol = prices.net(Fuel.ETHANOL) ?: return null
        val gasoline = referenceGasoline(prices) ?: return null
        return ethanol.reais / gasoline.reais
    }

    private fun referenceGasoline(prices: FuelPrices): PricePerLiter? = prices.referenceGasoline?.let(prices::net)

    private fun estimate(prices: FuelPrices): Comparison {
        val ethanol = requireNotNull(prices.net(Fuel.ETHANOL)) { "Estimativa sem etanol" }
        val gasoline = requireNotNull(referenceGasoline(prices)) { "Estimativa sem gasolina" }
        val belowRule = ethanol.thousandths.toBigDecimal() < gasoline.thousandths.toBigDecimal() * ruleOfThumb
        return Comparison.Estimate(
            likely = if (belowRule) FuelType.ETHANOL else FuelType.GASOLINE,
            ratio = ethanol.reais / gasoline.reais
        )
    }
}
