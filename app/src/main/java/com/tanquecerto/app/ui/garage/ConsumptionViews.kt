package com.tanquecerto.app.ui.garage

import android.view.LayoutInflater
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.FragmentManager
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.GarageConsumptionBinding
import com.tanquecerto.app.databinding.GarageConsumptionRowBinding
import com.tanquecerto.app.databinding.GarageConsumptionUseBinding
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.basicFuel
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import java.time.ZoneId

/** Desenha a tabela de consumo do veículo em uso, o botão de usar o medido e os trechos fora da conta. */
internal class ConsumptionViews(private val views: GarageConsumptionBinding, private val sheets: FragmentManager) {
    private val context = views.root.context
    private val inflater = LayoutInflater.from(context)

    fun show(car: Vehicle, block: ConsumptionBlock) {
        // O cabeçalho é a primeira linha e fica.
        views.table.removeViews(1, views.table.childCount - 1)
        val hasMeasured = block.rows.any { it.measured != null }
        views.header.consumptionMeasured.isVisible = hasMeasured
        block.rows.forEach(::addRow)
        showButtons(car, block.useButtons())
        views.empty.isVisible = block.nothingMeasured
        showDiscarded(car, block)
    }

    private fun addRow(row: ConsumptionRow) {
        val line = GarageConsumptionRowBinding.inflate(inflater, views.table, true)
        line.letter.fuel = row.type.basicFuel
        line.label.setText(row.type.fullName)
        line.consumptionRegistered.text = row.registered?.let(Formatters::consumption)
            ?: context.getString(R.string.garage_consumption_unknown)

        val cell = row.measured
        line.consumptionMeasured.isVisible = cell != null
        line.consumptionMeasured.text = when (cell) {
            null -> null
            is MeasuredCell.Ready -> Formatters.consumption(cell.kmPerLiter)
            is MeasuredCell.InUse -> Formatters.consumption(cell.kmPerLiter)
            is MeasuredCell.NeedsMore -> Formatters.consumption(cell.kmPerLiter)
            MeasuredCell.Missing -> context.getString(R.string.garage_measure_missing)
        }
        val (appearance, color) = when (cell) {
            is MeasuredCell.Ready, is MeasuredCell.InUse ->
                R.style.TextAppearance_TanqueCerto_Price to com.google.android.material.R.attr.colorOnSurface
            is MeasuredCell.NeedsMore ->
                R.style.TextAppearance_TanqueCerto_Body to com.google.android.material.R.attr.colorOnSurface
            MeasuredCell.Missing, null ->
                R.style.TextAppearance_TanqueCerto_Body to com.google.android.material.R.attr.colorOnSurfaceVariant
        }
        TextViewCompat.setTextAppearance(line.consumptionMeasured, appearance)
        line.consumptionMeasured.setTextColor(MaterialColors.getColor(line.root, color))

        val note = noteOf(cell)
        line.consumptionNote.isVisible = note != null
        if (note != null) line.consumptionNote.setText(note)

        ViewCompat.setScreenReaderFocusable(line.root, true)
        line.root.contentDescription = context.spokenConsumption(row)
    }

    private fun showButtons(car: Vehicle, buttons: List<UseButton>) {
        views.useButtons.removeAllViews()
        views.useButtons.isVisible = buttons.isNotEmpty()
        buttons.forEach { use ->
            val button = GarageConsumptionUseBinding.inflate(inflater, views.useButtons, true).root
            if (use.namesFuel) {
                button.setText(
                    when (use.type) {
                        FuelType.ETHANOL -> R.string.consumption_use_measured_ethanol
                        FuelType.GASOLINE -> R.string.consumption_use_measured_gasoline
                        FuelType.DIESEL -> R.string.consumption_use_measured_diesel
                    }
                )
            } else {
                button.setText(R.string.consumption_use_measured)
                button.contentDescription =
                    context.getString(R.string.consumption_use_spoken, context.getString(use.type.fullName))
            }
            button.setOnClickListener { UseConsumptionSheet.show(sheets, car, use) }
        }
    }

    private fun showDiscarded(car: Vehicle, block: ConsumptionBlock) {
        val discarded = block.discarded
        views.discarded.isVisible = discarded.isNotEmpty()
        if (discarded.isEmpty()) return
        views.discarded.subtitle =
            context.resources.getQuantityString(R.plurals.consumption_discarded, discarded.size, discarded.size)
        views.discarded.setOnClickListener {
            val zone = ZoneId.systemDefault()
            DiscardedSheet.show(sheets, discarded.map { context.discardedText(it, car, zone) })
        }
    }
}
