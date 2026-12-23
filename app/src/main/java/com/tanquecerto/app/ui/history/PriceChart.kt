package com.tanquecerto.app.ui.history

import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.PriceTrend
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** [position] vai de 0, no primeiro dia do gráfico, a 1, no último. */
data class ChartPoint(val position: Float, val price: PricePerLiter)

/** Onde um mês começa; o do primeiro dia do gráfico começa com ele. */
data class ChartMonth(val month: YearMonth, val position: Float)

/** O gráfico de preço em proporções, sem saber o tamanho em que será desenhado. */
data class PriceChart(
    /** Do mais antigo ao mais novo. */
    val points: List<ChartPoint>,
    /** Os valores da grade, do menor ao maior. */
    val axis: List<PricePerLiter>,
    val average: PricePerLiter?,
    val months: List<ChartMonth>
) {
    /** 0 na linha de baixo da grade, 1 na de cima. */
    fun heightOf(price: PricePerLiter): Float {
        val bottom = axis.first().thousandths
        return (price.thousandths - bottom).toFloat() / (axis.last().thousandths - bottom)
    }
}

/** `null` com um dia só: um ponto não mostra para onde o preço vai. */
fun priceChart(trend: PriceTrend.Recent): PriceChart? {
    val first = trend.points.first().day
    val last = trend.last.day
    if (first == last) return null
    val days = ChronoUnit.DAYS.between(first, last)
    fun position(day: LocalDate) = ChronoUnit.DAYS.between(first, day).toFloat() / days
    return PriceChart(
        points = trend.points.map { ChartPoint(position(it.day), it.price) },
        axis = priceAxis(trend.lowest, trend.highest),
        average = trend.average?.price,
        months = generateSequence(YearMonth.from(first)) { it.plusMonths(1) }
            .takeWhile { it <= YearMonth.from(last) }
            .map { ChartMonth(it, position(maxOf(it.atDay(1), first))) }
            .toList()
    )
}

private const val MIN_AXIS_VALUES = 3
private const val MAX_AXIS_VALUES = 5

/** Em milésimos. Um passo menor faria uma diferença de um centavo parecer um salto. */
private val firstAxisSteps = listOf(50, 100, 200)

/** De três a cinco valores redondos que contêm [lowest] e [highest]. Não começa em zero. */
internal fun priceAxis(lowest: PricePerLiter, highest: PricePerLiter): List<PricePerLiter> {
    // 0,05, 0,10, 0,20, 0,50, 1, 2, 5…: o menor passo com que os valores não passam do máximo.
    val step = generateSequence(firstAxisSteps) { steps -> steps.map { it * 10 } }
        .flatten()
        .first { step -> ceilDiv(highest.thousandths, step) - lowest.thousandths / step < MAX_AXIS_VALUES }
    var bottom = lowest.thousandths / step * step
    var top = ceilDiv(highest.thousandths, step) * step
    while ((top - bottom) / step + 1 < MIN_AXIS_VALUES) {
        // Cresce para o lado em que o preço está mais perto da borda.
        if (bottom > 0 && lowest.thousandths - bottom < top - highest.thousandths) bottom -= step else top += step
    }
    return (bottom..top step step).map(::PricePerLiter)
}

private fun ceilDiv(value: Int, by: Int): Int = (value + by - 1) / by

/**
 * Onde escrever o nome de cada mês, em px, ou `null` para o que encostaria no seguinte. Os mais novos
 * têm preferência: o primeiro costuma ser um mês cortado, e o último recua para não sair do gráfico.
 */
internal fun monthLabelStarts(
    starts: List<Float>,
    widths: List<Float>,
    available: Float,
    gap: Float
): List<Float?> {
    val placed = arrayOfNulls<Float>(starts.size)
    var limit = available
    for (index in starts.indices.reversed()) {
        val latest = limit - widths[index]
        val start = when {
            index == starts.lastIndex -> minOf(starts[index], latest).coerceAtLeast(0f)
            starts[index] <= latest -> starts[index]
            else -> continue
        }
        placed[index] = start
        limit = start - gap
    }
    return placed.toList()
}
