package com.tanquecerto.app.ui.history

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.HistoryComparisonBinding
import com.tanquecerto.app.databinding.HistoryPanelBinding
import com.tanquecerto.app.databinding.HistoryPriceBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.TrendAverage
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.cardSegment
import com.tanquecerto.app.ui.common.shortName

/** O que rola na tela, de cima para baixo. */
sealed interface HistoryItem {
    data class Panel(val fuels: List<Fuel>, val card: FuelCard) : HistoryItem

    data object ListTitle : HistoryItem

    data class Comparison(val row: ComparisonRow, val first: Boolean, val last: Boolean) : HistoryItem

    data object Footer : HistoryItem
}

fun PriceHistoryState.Prices.items(): List<HistoryItem> = buildList {
    add(HistoryItem.Panel(fuels, card))
    add(HistoryItem.ListTitle)
    comparisons.mapIndexedTo(this) { index, row ->
        HistoryItem.Comparison(row, first = index == 0, last = index == comparisons.lastIndex)
    }
    add(HistoryItem.Footer)
}

class PriceHistoryAdapter(
    private val onFuelChosen: (Fuel) -> Unit
) : ListAdapter<HistoryItem, RecyclerView.ViewHolder>(Differences) {

    private class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is HistoryItem.Panel -> R.layout.history_panel
        HistoryItem.ListTitle -> R.layout.history_list_title
        is HistoryItem.Comparison -> R.layout.history_comparison
        HistoryItem.Footer -> R.layout.history_footer
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(viewType, parent, false)
        return if (viewType == R.layout.history_panel) {
            PanelHolder(HistoryPanelBinding.bind(view), onFuelChosen)
        } else {
            Holder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is HistoryItem.Panel -> (holder as PanelHolder).bind(item)
            HistoryItem.ListTitle -> ViewCompat.setAccessibilityHeading(holder.itemView, true)
            is HistoryItem.Comparison -> bindRow(HistoryComparisonBinding.bind(holder.itemView), item)
            HistoryItem.Footer -> {
                val days = PriceHistory.RETENTION.toDays().toInt()
                (holder.itemView as TextView).text =
                    holder.itemView.resources.getQuantityString(R.plurals.price_history_footer, days, days)
            }
        }
    }

    private fun bindRow(views: HistoryComparisonBinding, item: HistoryItem.Comparison) {
        val context = views.root.context
        val row = item.row
        views.rowDivider.isVisible = !item.first
        views.rowContent.background = cardSegment(context, item.first, item.last)
        views.rowMoment.text = context.rowTitle(row.moment)
        views.rowOrigin.text = context.rowOrigin(row)
        views.root.contentDescription = context.spokenRow(row)
        // As etiquetas de preço são reaproveitadas com a linha: só faltando é que se cria outra.
        val inflater = LayoutInflater.from(context)
        while (views.rowPrices.childCount < row.prices.size) {
            HistoryPriceBinding.inflate(inflater, views.rowPrices, true)
        }
        repeat(views.rowPrices.childCount) { index ->
            bindPrice(HistoryPriceBinding.bind(views.rowPrices.getChildAt(index)), row.prices.getOrNull(index))
        }
    }

    private fun bindPrice(views: HistoryPriceBinding, item: RowPrice?) {
        views.root.isVisible = item != null
        if (item == null) return
        views.priceLetter.fuel = item.fuel
        views.priceValue.text = Formatters.priceValue(item.price)
        views.root.setBackgroundResource(if (item.best) R.drawable.history_best_price else 0)
        TextViewCompat.setTextAppearance(
            views.priceValue,
            if (item.best) R.style.TextAppearance_TanqueCerto_HistoryPrice_Best
            else R.style.TextAppearance_TanqueCerto_HistoryPrice
        )
    }

    private object Differences : DiffUtil.ItemCallback<HistoryItem>() {
        override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean = when (oldItem) {
            is HistoryItem.Panel -> newItem is HistoryItem.Panel
            is HistoryItem.Comparison -> newItem is HistoryItem.Comparison && oldItem.row.id == newItem.row.id
            HistoryItem.ListTitle, HistoryItem.Footer -> oldItem == newItem
        }

        override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean = oldItem == newItem
    }
}

/** O seletor e o cartão do combustível. */
private class PanelHolder(
    private val views: HistoryPanelBinding,
    private val onFuelChosen: (Fuel) -> Unit
) : RecyclerView.ViewHolder(views.root) {

    private var fuels: List<Fuel> = emptyList()

    init {
        views.fuels.onSelectionChange = { index -> onFuelChosen(fuels[index]) }
    }

    fun bind(item: HistoryItem.Panel) {
        // Recriar as opções a cada escolha tiraria delas o foco do leitor de tela.
        if (item.fuels != fuels) {
            fuels = item.fuels
            views.fuels.setOptions(fuels.map { itemView.context.getString(it.shortName) })
        }
        views.fuels.selectedIndex = fuels.indexOf(item.card.fuel)
        when (val card = item.card) {
            is FuelCard.NoPrice -> show(last = null, message = card.fuel.noPriceText)
            is FuelCard.Outdated -> show(card.last)
            is FuelCard.Recent -> {
                show(card.last, message = R.string.price_history_few_days.takeIf { card.chart == null })
                showTag(card.average)
                showChart(card)
                showStats(card)
            }
        }
    }

    /** O preço e o recado; o que só existe com preço recente fica escondido. */
    private fun show(last: LastPrice?, message: Int? = null) {
        views.lastPrice.isVisible = last != null
        if (last != null) {
            views.lastTitle.text = itemView.context.lastPriceTitle(last.moment)
            views.lastValue.text = Formatters.price(last.price)
        }
        views.message.isVisible = message != null
        if (message != null) views.message.setText(message)
        listOf(views.tag, views.chart, views.statsDivider, views.stats)
            .forEach { it.isVisible = false }
    }

    private fun showTag(average: TrendAverage?) {
        if (average == null) return
        val (background, textColor) = when (average.level) {
            PriceLevel.BELOW -> R.drawable.bg_ds_tag_success to R.attr.colorSuccess
            // Preço alto não é erro: nada de vermelho.
            PriceLevel.AVERAGE, PriceLevel.ABOVE ->
                R.drawable.bg_ds_tag_neutral to com.google.android.material.R.attr.colorOnSurface
        }
        views.tag.setBackgroundResource(background)
        views.tag.setTextColor(MaterialColors.getColor(views.tag, textColor))
        views.tag.text = itemView.context.averageTag(average)
        views.tag.isVisible = true
    }

    private fun showChart(card: FuelCard.Recent) {
        views.chart.isVisible = card.chart != null
        views.chart.chart = card.chart
        views.chart.contentDescription = card.chart?.let { itemView.context.chartSummary(card.fuel, it) }
    }

    private fun showStats(card: FuelCard.Recent) {
        views.statsDivider.isVisible = true
        views.stats.isVisible = true
        views.average.isVisible = card.average != null
        // A média quase sempre cai em milésimos, que aqui não dizem nada.
        card.average?.let { views.average.value = Formatters.money(it.price.reais) }
        views.lowest.value = Formatters.price(card.lowest)
        views.highest.value = Formatters.price(card.highest)
    }
}
