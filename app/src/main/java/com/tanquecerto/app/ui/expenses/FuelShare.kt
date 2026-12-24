package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.history.Refuel

/** A parte de um combustível no gasto do mês. */
data class FuelShare(val fuel: Fuel, val netCents: Long, val percent: Int)

/** Do maior gasto ao menor. Vazia com um combustível só, ou sem gasto: não há o que dividir. */
internal fun fuelShares(refuels: List<Refuel>): List<FuelShare> {
    val spent = refuels.groupBy { it.fuel }
        .map { (fuel, ofFuel) -> fuel to ofFuel.sumOf { it.netCents } }
        .sortedWith(compareByDescending<Pair<Fuel, Long>> { it.second }.thenBy { it.first })
    if (spent.size < 2 || spent.sumOf { it.second } == 0L) return emptyList()
    return spent.zip(wholePercents(spent.map { it.second })) { (fuel, cents), percent ->
        FuelShare(fuel, cents, percent)
    }
}

private const val PERCENT = 100

/**
 * Porcentagens inteiras que somam 100. Arredondar cada uma daria 99 ou 101: o que falta depois de
 * cortar as casas vai, de um em um, para quem perdeu mais.
 */
internal fun wholePercents(amounts: List<Long>): List<Int> {
    val total = amounts.sum()
    require(total > 0) { "Nada a dividir" }
    val percents = amounts.map { (it * PERCENT / total).toInt() }.toMutableList()
    amounts.indices.sortedByDescending { amounts[it] * PERCENT % total }
        .take(PERCENT - percents.sum())
        .forEach { percents[it]++ }
    return percents
}

/**
 * As larguras dos pedaços da barra dividida, na proporção de [amounts] e com [gap] entre eles. Quem
 * sumiria fica com [minimum], e os outros repartem o resto.
 */
internal fun splitWidths(amounts: List<Long>, available: Float, gap: Float, minimum: Float): List<Float> {
    val room = available - gap * (amounts.size - 1)
    if (room <= minimum * amounts.size) return List(amounts.size) { (room / amounts.size).coerceAtLeast(0f) }
    val total = amounts.sum()
    val small = amounts.map { room * it / total < minimum }
    val shared = room - minimum * small.count { it }
    val sharedTotal = amounts.filterIndexed { index, _ -> !small[index] }.sum()
    return amounts.mapIndexed { index, amount -> if (small[index]) minimum else shared * amount / sharedTotal }
}

/** As larguras naturais de uma linha, sem quebra: letra e nome, porcentagem e valor. */
internal data class ShareNeed(val main: Int, val percent: Int, val value: Int)

/** A largura da coluna do valor e o vão dos dois lados da porcentagem. */
internal data class ShareColumns(val value: Int, val gap: Int)

/**
 * Como cada linha cabe em [available]; nulo quando a porcentagem e o valor precisam descer. Cede
 * primeiro o vão, igual em todas; depois, o alinhamento das porcentagens entre as linhas.
 */
internal fun shareColumns(
    available: Int,
    rows: List<ShareNeed>,
    preferredGap: Int,
    minGap: Int
): List<ShareColumns?> {
    fun fits(row: ShareNeed, columns: ShareColumns) =
        row.main + row.percent + columns.value + 2 * columns.gap <= available

    val widestValue = rows.maxOfOrNull { it.value } ?: return emptyList()
    val aligned = listOf(preferredGap, minGap).map { ShareColumns(widestValue, it) }
        .firstOrNull { columns -> rows.all { fits(it, columns) } }
    if (aligned != null) return rows.map { aligned }
    return rows.map { row -> ShareColumns(row.value, minGap).takeIf { fits(row, it) } }
}
