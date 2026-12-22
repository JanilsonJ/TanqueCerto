package com.tanquecerto.app.ui.apps

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.AppsItemHeadingBinding
import com.tanquecerto.app.databinding.ViewCardRowBinding
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.common.setPosition

class AppsAdapter(
    private val onToggle: (packageName: String, checked: Boolean) -> Unit
) : ListAdapter<AppRow, RecyclerView.ViewHolder>(Differences) {

    /** Por pacote; entregue junto com a lista, antes dela. */
    var icons: Map<String, Drawable> = emptyMap()

    private class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is AppRow.Heading -> R.layout.apps_item_heading
        is AppRow.App -> R.layout.view_card_row
        AppRow.Footer -> R.layout.apps_item_footer
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
        Holder(LayoutInflater.from(parent.context).inflate(viewType, parent, false))

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is AppRow.Heading -> {
                val text = AppsItemHeadingBinding.bind(holder.itemView).root
                text.setText(
                    when (row.section) {
                        AppSection.FUEL -> R.string.apps_section_fuel
                        AppSection.OTHER -> R.string.apps_section_other
                    }
                )
                ViewCompat.setAccessibilityHeading(text, true)
            }
            is AppRow.App -> bindApp(ViewCardRowBinding.bind(holder.itemView), row)
            AppRow.Footer -> Unit
        }
    }

    private fun bindApp(views: ViewCardRowBinding, row: AppRow.App) {
        views.setPosition(row.first, row.last)
        val line = views.cardRow
        val context = line.context
        line.title = row.app.label
        line.setIcon(icons[row.app.packageName], tinted = false)
        // A linha é reaproveitada entre apps com e sem chave.
        line.onCheckedChange = null
        if (row.alwaysActive) {
            line.subtitle = context.getString(R.string.apps_detected)
            line.value = context.getString(R.string.apps_always_active)
            line.trailing = ListRowView.Trailing.TAG
        } else {
            line.subtitle = null
            line.value = null
            line.trailing = ListRowView.Trailing.SWITCH
            line.isChecked = row.checked
            line.onCheckedChange = { onToggle(row.app.packageName, it) }
        }
    }

    private object Differences : DiffUtil.ItemCallback<AppRow>() {
        override fun areItemsTheSame(oldItem: AppRow, newItem: AppRow): Boolean = when (oldItem) {
            is AppRow.App -> newItem is AppRow.App && oldItem.app.packageName == newItem.app.packageName
            is AppRow.Heading, AppRow.Footer -> oldItem == newItem
        }

        override fun areContentsTheSame(oldItem: AppRow, newItem: AppRow): Boolean = oldItem == newItem
    }
}
