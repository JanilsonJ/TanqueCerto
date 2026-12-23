package com.tanquecerto.app.ui.history

import android.content.Context
import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.TrendAverage
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.home.dateText

// Os textos do Histórico de preços, montados a partir do estado.

/** "Último preço, hoje", "ontem" ou "em 13/12". */
internal fun Context.lastPriceTitle(moment: ReadingMoment): String = when (moment) {
    is ReadingMoment.Today -> getString(R.string.price_history_last_today)
    is ReadingMoment.Yesterday -> getString(R.string.price_history_last_yesterday)
    is ReadingMoment.OnDate -> getString(R.string.price_history_last_date, dateText(moment))
}

/** "4% abaixo da média". */
internal fun Context.averageTag(average: TrendAverage): String = when (average.level) {
    PriceLevel.BELOW -> getString(R.string.price_history_below, average.differencePercent)
    PriceLevel.AVERAGE -> getString(R.string.price_history_average)
    PriceLevel.ABOVE -> getString(R.string.price_history_above, average.differencePercent)
}

@get:StringRes
internal val Fuel.noPriceText: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.string.price_history_no_ethanol
        Fuel.REGULAR -> R.string.price_history_no_regular
        Fuel.PREMIUM -> R.string.price_history_no_premium
        Fuel.DIESEL -> R.string.price_history_no_diesel
        Fuel.DIESEL_S10 -> R.string.price_history_no_diesel_s10
    }

/** O gráfico em uma frase, para o leitor de tela; a lista traz os valores. */
internal fun Context.chartSummary(fuel: Fuel, chart: PriceChart): String {
    val days = PriceHistory.WINDOW.toDays().toInt()
    val change = resources.getQuantityString(
        R.plurals.price_history_chart,
        days,
        getString(fuel.fullName),
        days,
        Formatters.price(chart.points.first().price),
        Formatters.price(chart.points.last().price)
    )
    val average = chart.average ?: return change
    return getString(R.string.price_history_chart_average, change, Formatters.money(average.reais))
}

/** "Hoje, 8h42", "Ontem, 18h10", "13 dez" ou, de outro ano, "13 dez 2025". */
internal fun Context.rowTitle(moment: ReadingMoment): String = when (moment) {
    is ReadingMoment.Today -> getString(R.string.price_history_row_today, clockText(moment.time))
    is ReadingMoment.Yesterday -> getString(R.string.price_history_row_yesterday, clockText(moment.time))
    is ReadingMoment.OnDate -> Formatters.shortDate(moment.date, moment.showYear)
}

internal fun Context.rowOrigin(row: ComparisonRow): String = when (row.source) {
    ReadingSource.TYPED -> getString(R.string.price_history_typed)
    ReadingSource.SCREENSHOT -> getString(R.string.price_history_screenshot)
    ReadingSource.SCREEN -> row.appName ?: getString(R.string.price_history_read)
}

/** A linha inteira de uma vez: o vencedor é dito, e não só colorido. */
internal fun Context.spokenRow(row: ComparisonRow): String =
    (listOf(rowTitle(row.moment), rowOrigin(row)) + row.prices.flatMap { item ->
        listOfNotNull(
            getString(item.fuel.fullName),
            Formatters.price(item.price),
            getString(R.string.price_history_best).takeIf { item.best }
        )
    }).joinToString(", ")
