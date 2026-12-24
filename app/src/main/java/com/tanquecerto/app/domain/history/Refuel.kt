package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.io.Serializable

/**
 * A outra opção no dia do abastecimento. Fica guardada junto dele para que corrigir o carro depois
 * não reescreva a economia do passado.
 */
data class ComparedFuel(
    val fuel: Fuel,
    /** Já sem o cashback, se havia. */
    val price: PricePerLiter,
    /** km/L deste combustível dividido pelo km/L do que foi abastecido. */
    val relativeYield: Double
) : Serializable {
    init {
        require(price.thousandths > 0) { "Preço da outra opção precisa ser positivo" }
        require(relativeYield in RELATIVE_YIELDS) { "Rendimento relativo impossível" }
    }

    companion object {
        val RELATIVE_YIELDS: ClosedRange<Double> = 0.1..10.0

        /** [kmPerLiter] é o consumo nesta opção; [refueledKmPerLiter], no combustível abastecido. */
        fun of(fuel: Fuel, price: PricePerLiter, kmPerLiter: Double, refueledKmPerLiter: Double) =
            ComparedFuel(fuel, price, kmPerLiter / refueledKmPerLiter)
    }
}

/** Um abastecimento. Só existe com valores coerentes: quem lê de fora trata a recusa do construtor. */
data class Refuel(
    /** UUID em texto: o mesmo registro é reconhecido em outro aparelho pelo backup. */
    val id: String,
    val vehicleId: String,
    val atMillis: Long,
    val fuel: Fuel,
    /** O preço da bomba, sem descontar o cashback. */
    val price: PricePerLiter,
    /** Quanto volta por litro; `null` quando não há. */
    val cashback: PricePerLiter? = null,
    val milliliters: Long,
    /** O que foi pago na bomba. O cashback volta depois: o gasto real é [netCents]. */
    val totalCents: Long,
    val odometerKm: Int? = null,
    val fullTank: Boolean,
    /** A pessoa sabe que ficou ao menos um abastecimento sem registro antes deste. */
    val missedPrevious: Boolean = false,
    /** `null` quando não se sabia o preço ou o consumo da outra opção. */
    val compared: ComparedFuel? = null
) : Serializable {
    init {
        require(id.isNotBlank()) { "Abastecimento sem identificador" }
        require(vehicleId.isNotBlank()) { "Abastecimento sem veículo" }
        require(atMillis > 0) { "Abastecimento sem data" }
        require(price.thousandths > 0) { "Preço precisa ser positivo" }
        require(cashback == null || (cashback.thousandths > 0 && cashback < price)) {
            "Cashback precisa ser positivo e menor que o preço"
        }
        require(milliliters in 1..MAX_MILLILITERS) { "Volume fora do possível" }
        require(totalCents in 1..MAX_TOTAL_CENTS) { "Valor fora do possível" }
        require(RefuelMath.matches(milliliters, totalCents, price)) { "Volume, preço e valor não batem" }
        require(odometerKm == null || odometerKm in 0..MAX_ODOMETER_KM) { "Hodômetro fora do possível" }
        // Entre combustíveis do mesmo tipo não há outra opção: o rendimento é o mesmo.
        require(compared == null || compared.fuel.type != fuel.type) { "A outra opção precisa ser de outro tipo" }
    }

    val netPrice: PricePerLiter
        get() = if (cashback == null) price else PricePerLiter(price.thousandths - cashback.thousandths)

    val cashbackCents: Long
        // O volume calculado a partir do valor é arredondado: sem o teto, sobraria um centavo.
        get() = if (cashback == null) 0 else RefuelMath.totalCents(milliliters, cashback).coerceAtMost(totalCents)

    val netCents: Long get() = totalCents - cashbackCents

    companion object {
        const val MILLILITERS_PER_LITER = 1_000L
        const val MAX_MILLILITERS = 500_000L
        const val MAX_TOTAL_CENTS = 1_000_000L
        const val MAX_ODOMETER_KM = 1_999_999

        /**
         * Do mais antigo ao mais novo. No mesmo instante decide o hodômetro, com os sem km antes;
         * o id só garante que a ordem seja sempre a mesma. A consulta do banco usa a mesma ordem.
         */
        val chronological: Comparator<Refuel> = compareBy({ it.atMillis }, { it.odometerKm }, { it.id })
    }
}

/** Os hodômetros conhecidos, na ordem dada, nunca diminuem. */
internal fun List<Refuel>.hasGrowingOdometer(): Boolean =
    mapNotNull { it.odometerKm }.zipWithNext().all { (previous, next) -> next >= previous }
