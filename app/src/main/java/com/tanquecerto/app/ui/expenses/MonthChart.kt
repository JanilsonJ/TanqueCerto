package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.history.MonthlySummary
import java.time.YearMonth
import kotlin.math.roundToInt

/** [netCents] é nulo no mês sem registro, que fica sem barra. */
data class MonthBar(val month: YearMonth, val netCents: Long?)

/** O gráfico de meses em proporções, sem saber o tamanho em que será desenhado. */
data class MonthChart(
    /** Do mais antigo ao mais novo, sem pular mês. */
    val bars: List<MonthBar>,
    val selected: YearMonth,
    /** Nula com menos de dois meses fechados para comparar. */
    val averageCents: Long?
) {
    private val highestCents = bars.maxOf { it.netCents ?: 0 }

    /** A altura da maior barra. */
    val tallest: Float get() = heightOf(highestCents)

    /** 0 na base das barras, 1 no topo da escala. */
    fun heightOf(cents: Long): Float =
        if (highestCents == 0L) 0f else (cents / (highestCents * SCALE_TOP)).toFloat()

    private companion object {
        /** A folga acima do maior mês. */
        const val SCALE_TOP = 1.15
    }
}

private const val AVERAGE_MONTHS = 12L
private const val MIN_AVERAGE_MONTHS = 2

/** [months] vem do mais novo ao mais antigo, só com os que têm registro. */
internal fun monthChart(months: List<MonthlySummary>, selected: YearMonth, current: YearMonth): MonthChart {
    val spent = months.associate { it.month to it.netCents }
    // Um backup de um celular adiantado pode trazer registro de depois de hoje.
    val last = maxOf(months.first().month, current)
    return MonthChart(
        bars = generateSequence(months.last().month) { it.plusMonths(1) }
            .takeWhile { it <= last }
            .map { MonthBar(it, spent[it]) }
            .toList(),
        selected = selected,
        averageCents = averageCents(months, current)
    )
}

/** Meses fechados com registro, dos últimos doze: o mês em curso ainda vai crescer e puxaria a média. */
private fun averageCents(months: List<MonthlySummary>, current: YearMonth): Long? {
    val oldest = current.minusMonths(AVERAGE_MONTHS)
    val closed = months.filter { it.month >= oldest && it.month < current }
    if (closed.size < MIN_AVERAGE_MONTHS) return null
    return roundedDivision(closed.sumOf { it.netCents }, closed.size.toLong())
}

private const val VISIBLE_COLUMNS = 6

/**
 * Até seis colunas repartem a largura; com mais meses, o resto rola. Com fonte grande ou tela
 * estreita vale [minimum], e cabem menos.
 */
internal fun monthColumnWidth(available: Int, count: Int, minimum: Int): Int =
    maxOf(available / count.coerceIn(1, VISIBLE_COLUMNS), minimum)

/** A rolagem que deixa [fromEnd] colunas depois da última visível. [range] é a rolagem no fim. */
internal fun scrollFromEnd(fromEnd: Float, columnWidth: Int, range: Int): Int =
    (range - fromEnd * columnWidth).roundToInt().coerceIn(0, range)

/** A menor rolagem, a partir de [scroll], que mostra inteiro o trecho de [start] a [end]. */
internal fun scrollToReveal(scroll: Int, start: Int, end: Int, viewport: Int): Int = when {
    start < scroll -> start
    // O que não cabe inteiro aparece pelo começo.
    end > scroll + viewport -> minOf(end - viewport, start)
    else -> scroll
}
