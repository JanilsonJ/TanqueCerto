package com.tanquecerto.app.ui.vehicle

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TextAppearanceSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.databinding.VehicleItemFiltersBinding
import com.tanquecerto.app.databinding.VehicleItemHeadingBinding
import com.tanquecerto.app.databinding.VehicleItemRowBinding
import com.tanquecerto.app.databinding.VehicleItemVersionBinding
import com.tanquecerto.app.ui.common.ListRowView

sealed interface SearchRow {
    data class Heading(val text: String) : SearchRow

    /** Todos, Manual e Automático; [selected] é o índice. */
    data class Filters(val selected: Int) : SearchRow

    /** Marca, modelo, ano ou modelo e ano: abre o nível seguinte. */
    data class Choice(
        val title: String,
        val subtitle: String?,
        val brand: String,
        val model: String?,
        val year: String?,
        val first: Boolean,
        val last: Boolean
    ) : SearchRow

    data class Version(
        val entry: CatalogEntry,
        val title: String,
        val details: String,
        val ethanol: String,
        val gasoline: String,
        val first: Boolean,
        val last: Boolean
    ) : SearchRow
}

/** Filtros na ordem do seletor. */
internal val TRANSMISSION_FILTERS = listOf(null, Transmission.MANUAL, Transmission.AUTOMATIC)

class SearchAdapter(
    private val onChoice: (SearchRow.Choice) -> Unit,
    private val onVersion: (CatalogEntry) -> Unit,
    private val onFilter: (Transmission?) -> Unit
) : ListAdapter<SearchRow, RecyclerView.ViewHolder>(Differences) {

    private class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is SearchRow.Heading -> R.layout.vehicle_item_heading
        is SearchRow.Filters -> R.layout.vehicle_item_filters
        is SearchRow.Choice -> R.layout.vehicle_item_row
        is SearchRow.Version -> R.layout.vehicle_item_version
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
        Holder(LayoutInflater.from(parent.context).inflate(viewType, parent, false))

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is SearchRow.Heading -> {
                val text = VehicleItemHeadingBinding.bind(holder.itemView).headingText
                text.text = row.text
                ViewCompat.setAccessibilityHeading(text, true)
            }
            is SearchRow.Filters -> bindFilters(VehicleItemFiltersBinding.bind(holder.itemView), row)
            is SearchRow.Choice -> bindChoice(VehicleItemRowBinding.bind(holder.itemView), row)
            is SearchRow.Version -> bindVersion(VehicleItemVersionBinding.bind(holder.itemView), row)
        }
    }

    private fun bindFilters(views: VehicleItemFiltersBinding, row: SearchRow.Filters) {
        val chips = listOf(views.filterAll, views.filterManual, views.filterAutomatic)
        val names = views.root.resources.getStringArray(R.array.vehicle_transmissions)
        // Sem ouvinte enquanto o código marca o filtro atual.
        views.filters.setOnCheckedStateChangeListener(null)
        chips.forEachIndexed { index, chip -> chip.text = names[index] }
        views.filters.check(chips[row.selected].id)
        views.filters.setOnCheckedStateChangeListener { _, checked ->
            val index = chips.indexOfFirst { it.id == checked.singleOrNull() }
            if (index >= 0) onFilter(TRANSMISSION_FILTERS[index])
        }
    }

    private fun bindChoice(views: VehicleItemRowBinding, row: SearchRow.Choice) {
        views.rowDivider.isVisible = !row.first
        val line = views.choiceRow
        line.title = row.title
        line.subtitle = row.subtitle
        line.trailing = ListRowView.Trailing.ARROW
        line.background = segment(line.context, row.first, row.last)
        line.setOnClickListener { onChoice(row) }
    }

    private fun bindVersion(views: VehicleItemVersionBinding, row: SearchRow.Version) {
        val context = views.root.context
        views.rowDivider.isVisible = !row.first
        views.versionTitle.text = row.title
        views.versionDetails.text = row.details
        views.versionDetails.isVisible = row.details.isNotEmpty()
        views.versionEthanol.text = consumption(context, R.string.vehicle_version_ethanol, row.ethanol)
        views.versionGasoline.text = consumption(context, R.string.vehicle_version_gasoline, row.gasoline)
        views.versionRow.background = segment(context, row.first, row.last)
        views.versionRow.setOnClickListener { onVersion(row.entry) }
    }

    /** "9,3 etanol", com o número em destaque. */
    private fun consumption(context: Context, format: Int, value: String): CharSequence {
        val text = SpannableString(context.getString(format, value))
        val start = text.indexOf(value)
        text.setSpan(
            TextAppearanceSpan(context, R.style.TextAppearance_TanqueCerto_Body_Item),
            start, start + value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        return text
    }

    /** O pedaço do cartão que cabe a uma linha: cantos só na primeira e na última, com o ripple dentro. */
    private fun segment(context: Context, first: Boolean, last: Boolean): RippleDrawable {
        val radius = context.resources.getDimension(R.dimen.radius_card)
        val top = if (first) radius else 0f
        val bottom = if (last) radius else 0f
        fun shape(color: Int) = GradientDrawable().apply {
            setColor(color)
            cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
        }
        val surface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, "")
        val ripple = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorControlHighlight, "")
        return RippleDrawable(ColorStateList.valueOf(ripple), shape(surface), shape(surface))
    }

    private object Differences : DiffUtil.ItemCallback<SearchRow>() {
        override fun areItemsTheSame(oldItem: SearchRow, newItem: SearchRow): Boolean = when (oldItem) {
            is SearchRow.Filters -> newItem is SearchRow.Filters
            is SearchRow.Version -> newItem is SearchRow.Version && oldItem.entry == newItem.entry
            is SearchRow.Heading, is SearchRow.Choice -> oldItem == newItem
        }

        override fun areContentsTheSame(oldItem: SearchRow, newItem: SearchRow): Boolean = oldItem == newItem
    }
}
