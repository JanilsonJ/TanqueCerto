package com.tanquecerto.app.ui.expenses

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.Formatters
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs

// Os textos da aba Gastos, montados a partir do estado.

private const val MILLILITERS_PER_LITER = 1_000.0
private const val PERCENT = 100.0

/** "Dezembro, até agora" no mês em curso; "Novembro de 2026" nos outros. */
internal fun Context.monthTitle(month: YearMonth, isCurrent: Boolean): String =
    if (isCurrent) getString(R.string.expenses_month_so_far, startingName(month)) else startingMonth(month)

/** "Dezembro", no começo da frase. */
private fun startingName(month: YearMonth): String = Formatters.monthName(month).replaceFirstChar(Char::uppercase)

/** "Dezembro de 2026", no começo da frase. */
private fun startingMonth(month: YearMonth): String = Formatters.month(month).replaceFirstChar(Char::uppercase)

internal fun Context.changeText(change: MonthChange): String = when (change) {
    is MonthChange.PreviousTotal ->
        getString(R.string.expenses_previous_total, startingName(change.previous), Formatters.cents(change.netCents))
    is MonthChange.Difference -> {
        val previous = Formatters.monthName(change.previous)
        val money = Formatters.cents(abs(change.cents))
        when {
            change.cents > 0 -> getString(R.string.expenses_more, money, previous)
            change.cents < 0 -> getString(R.string.expenses_less, money, previous)
            else -> getString(R.string.expenses_same, previous)
        }
    }
}

/** Uma coluna do gráfico, para o leitor de tela. */
internal fun Context.spokenMonth(bar: MonthBar): String {
    val month = startingMonth(bar.month)
    return if (bar.netCents == null) {
        getString(R.string.expenses_month_empty, month)
    } else {
        getString(R.string.expenses_month_total, month, Formatters.cents(bar.netCents))
    }
}

internal fun litersText(milliliters: Long): String = Formatters.liters(milliliters / MILLILITERS_PER_LITER)

internal fun percentText(share: FuelShare): String = Formatters.wholePercent(share.percent / PERCENT)

/** Um número com a legenda dele. */
internal data class StatText(val value: String, val caption: String)

/** `null` quando não há como estimar: a coluna some. */
internal fun Context.savingsStat(savings: MonthSavings): StatText? = when (savings) {
    MonthSavings.NotApplicable, MonthSavings.Unknown -> null
    is MonthSavings.Known -> {
        val cents = savings.savings.cents
        val caption = if (cents < 0) R.string.expenses_stat_overspent else R.string.expenses_stat_savings
        StatText(Formatters.cents(abs(cents)), getString(caption))
    }
}

/** O que falta para haver uma economia, ou quantos abastecimentos a sustentam quando não são todos. */
internal fun Context.savingsNote(savings: MonthSavings): String? = when (savings) {
    MonthSavings.NotApplicable -> null
    MonthSavings.Unknown -> getString(R.string.expenses_savings_unknown)
    is MonthSavings.Known -> {
        val (_, counted, total) = savings.savings
        if (counted == total) {
            null
        } else {
            resources.getQuantityString(R.plurals.expenses_savings_some, total, counted, total)
        }
    }
}

/** "21 dez", "36,8 L a R$ 4,09". O nome do carro só vem quando há mais de um. */
internal fun Context.refuelDetails(refuel: Refuel, carName: String?, zone: ZoneId): List<String> {
    val date = Instant.ofEpochMilli(refuel.atMillis).atZone(zone).toLocalDate()
    return listOfNotNull(
        carName,
        // O ano já está no título do mês.
        Formatters.shortDate(date, showYear = false),
        getString(R.string.expenses_row_liters, litersText(refuel.milliliters), Formatters.price(refuel.price))
    )
}
