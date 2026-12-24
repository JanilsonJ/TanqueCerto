package com.tanquecerto.app.ui.expenses

import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ExpensesSummaryBinding
import com.tanquecerto.app.ui.common.Formatters
import java.time.YearMonth

/** Desenha o cartão do mês: o total, a comparação, o gráfico e os números. */
internal class MonthCardViews(private val views: ExpensesSummaryBinding, onMonthClick: (YearMonth) -> Unit) {
    private val context = views.root.context

    init {
        ViewCompat.setAccessibilityHeading(views.month, true)
        ViewCompat.setScreenReaderFocusable(views.total, true)
        views.chart.onMonthClick = onMonthClick
    }

    fun show(state: ExpensesState.Month) {
        val summary = state.summary
        views.month.text = context.monthTitle(summary.month, state.isCurrent)
        views.netTotal.text = Formatters.cents(summary.netCents)
        views.change.isVisible = state.change != null
        views.change.text = state.change?.let(context::changeText)
        views.chart.show(state.chart)

        views.liters.value = litersText(summary.milliliters)
        views.averagePrice.value = Formatters.cents(state.averagePriceCents)
        val savings = context.savingsStat(state.savings)
        views.savings.isVisible = savings != null
        if (savings != null) {
            views.savings.value = savings.value
            views.savings.caption = savings.caption
        }

        views.cashback.isVisible = summary.cashbackCents > 0
        views.cashback.text =
            context.getString(R.string.expenses_cashback_note, Formatters.cents(summary.cashbackCents))
        val note = context.savingsNote(state.savings)
        views.savingsNote.isVisible = note != null
        views.savingsNote.text = note
    }
}
