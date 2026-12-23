package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.engineOrFlex
import java.time.LocalDate
import java.time.ZoneId

/** Preços vistos juntos, de qualquer origem, e qual venceu na hora. */
data class PriceComparison(
    /** UUID em texto: a mesma comparação é reconhecida em outro aparelho pelo backup. */
    val id: String,
    val atMillis: Long,
    val source: ReadingSource,
    /** Sempre presente no que foi lido da tela; pode haver também no que a pessoa corrigiu no cartão. */
    val appPackage: String?,
    /** Só os que serviam ao motor. */
    val prices: FuelPrices,
    /**
     * O vencedor no dia: corrigir o carro depois não reescreve o passado. `null` quando não houve um,
     * como no empate, na estimativa sem carro ou com um tipo de combustível só.
     */
    val best: Fuel?
) {
    init {
        require(id.isNotBlank()) { "Comparação sem identificador" }
        require(atMillis > 0) { "Comparação sem data" }
        require(appPackage == null || appPackage.isNotBlank()) { "App sem nome de pacote" }
        require(source != ReadingSource.SCREEN || appPackage != null) { "Leitura da tela sem app" }
        require(!prices.isEmpty) { "Comparação sem preço" }
        require(prices.byFuel.values.all { it.thousandths > 0 }) { "Preço precisa ser positivo" }
        require(best == null || prices[best] != null) { "Vencedor sem preço" }
        require(best == null || prices.byFuel.keys.any { it.type != best.type }) { "Vencedor sem outro tipo para vencer" }
    }

    fun day(zone: ZoneId): LocalDate = localDay(atMillis, zone)

    /**
     * O que gravar, sendo [saved] esta mesma leitura, se ela já foi guardada, ou a mais recente das
     * guardadas. A mesma leitura e a comparação repetida no dia continuam no registro que já existe,
     * com a hora, o cashback e o vencedor de agora.
     */
    fun toSaveAfter(saved: PriceComparison?, zone: ZoneId): PriceComparison =
        if (saved != null && (isSameReadingAs(saved) || repeats(saved, zone))) copy(id = saved.id) else this

    /** Pôr ou tirar o cashback depois não faz outra leitura: a hora, a origem e os preços da bomba são os mesmos. */
    fun isSameReadingAs(other: PriceComparison): Boolean =
        atMillis == other.atMillis && hasOriginOf(other) && prices.byFuel == other.prices.byFuel

    private fun repeats(other: PriceComparison, zone: ZoneId): Boolean =
        day(zone) == other.day(zone) && hasOriginOf(other) && prices == other.prices

    private fun hasOriginOf(other: PriceComparison): Boolean =
        source == other.source && appPackage == other.appPackage

    companion object {
        /** Da mais antiga à mais nova; o id só garante que a ordem seja sempre a mesma. */
        val chronological: Comparator<PriceComparison> = compareBy({ it.atMillis }, { it.id })

        /** A comparação de [prices] para o [vehicle] em uso; `null` se nenhum preço serve ao motor. */
        fun of(
            id: String,
            atMillis: Long,
            source: ReadingSource,
            appPackage: String?,
            prices: FuelPrices,
            vehicle: Vehicle?
        ): PriceComparison? {
            val usable = prices.acceptedBy(vehicle.engineOrFlex)
            if (usable.isEmpty) return null
            return PriceComparison(id, atMillis, source, appPackage, usable, winner(FuelComparator.compare(usable, vehicle)))
        }

        private fun winner(comparison: Comparison): Fuel? = when (comparison) {
            is Comparison.Winner -> comparison.ranking.first().fuel
            is Comparison.Tie, is Comparison.SingleFuel, is Comparison.Estimate, is Comparison.MissingPrice,
            is Comparison.MissingConsumption, Comparison.NoPrices -> null
        }
    }
}
