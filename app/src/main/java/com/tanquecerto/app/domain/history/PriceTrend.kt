package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.time.LocalDate
import java.time.ZoneId

/** O último preço de um combustível em um dia. É o da bomba, sem descontar o cashback. */
data class PricePoint(val atMillis: Long, val day: LocalDate, val price: PricePerLiter)

/** A média dos pontos anteriores ao último, e onde ele fica em relação a ela. */
data class TrendAverage(
    val price: PricePerLiter,
    val level: PriceLevel,
    /** Quanto o último difere da média, para mais ou para menos, arredondado; o sentido está em [level]. */
    val differencePercent: Int
)

/** Como anda o preço de um combustível, por todas as comparações, de qualquer origem. */
sealed interface PriceTrend {
    data object NoPrice : PriceTrend

    /** Só há preço de antes de [PriceHistory.WINDOW]: aparece com a data, sem conta nenhuma. */
    data class Outdated(val last: PricePoint) : PriceTrend

    data class Recent(
        /** Um por dia, do mais antigo ao mais novo. */
        val points: List<PricePoint>,
        /** `null` com menos de [PriceHistory.MIN_READINGS] pontos anteriores ao último. */
        val average: TrendAverage?
    ) : PriceTrend {
        init {
            require(points.isNotEmpty()) { "Gráfico sem ponto" }
        }

        val last: PricePoint get() = points.last()
        val lowest: PricePerLiter get() = points.minOf { it.price }
        val highest: PricePerLiter get() = points.maxOf { it.price }
    }

    companion object {
        /**
         * [comparisons] vem em qualquer ordem e pode ter as que não trazem [fuel]. As de depois de
         * [PriceHistory.latestCredible] não contam.
         */
        fun of(fuel: Fuel, comparisons: List<PriceComparison>, nowMillis: Long, zone: ZoneId): PriceTrend {
            val latest = PriceHistory.latestCredible(nowMillis)
            val points = dailyPoints(fuel, comparisons.filter { it.atMillis <= latest }, zone)
            val last = points.lastOrNull() ?: return NoPrice
            val since = nowMillis - PriceHistory.WINDOW.toMillis()
            val recent = points.filter { it.atMillis >= since }
            return if (recent.isEmpty()) Outdated(last) else Recent(recent, average(recent))
        }

        private fun dailyPoints(fuel: Fuel, comparisons: List<PriceComparison>, zone: ZoneId): List<PricePoint> =
            comparisons.sortedWith(PriceComparison.chronological)
                .mapNotNull { item -> item.prices[fuel]?.let { PricePoint(item.atMillis, item.day(zone), it) } }
                .groupBy { it.day }
                .map { (_, ofDay) -> ofDay.last() }

        private fun average(points: List<PricePoint>): TrendAverage? {
            val previous = points.dropLast(1).map { it.price }
            if (previous.size < PriceHistory.MIN_READINGS) return null
            val average = ExactAverage(previous)
            val last = points.last().price
            return TrendAverage(average.rounded, average.levelOf(last), average.differencePercent(last))
        }
    }
}
