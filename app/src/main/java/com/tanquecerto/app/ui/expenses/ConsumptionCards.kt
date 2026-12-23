package com.tanquecerto.app.ui.expenses

import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ExpensesConsumptionBinding
import com.tanquecerto.app.databinding.ExpensesMeasuredBinding
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.basicFuel
import com.tanquecerto.app.domain.history.DiscardedStretch
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import java.time.ZoneId

/** Desenha o consumo real, um cartão por carro. */
internal class ConsumptionCards(private val parent: LinearLayout, private val sheets: FragmentManager) {
    private val context = parent.context
    private val inflater = LayoutInflater.from(context)

    fun show(consumptions: List<CarConsumption>, showNames: Boolean) {
        parent.removeAllViews()
        consumptions.forEach { consumption ->
            val card = ExpensesConsumptionBinding.inflate(inflater, parent, true)
            // Recorta o ripple das linhas nos cantos (o atributo XML só existe no Android 12).
            card.root.clipToOutline = true
            card.consumptionCar.isVisible = showNames
            card.consumptionCar.text = consumption.car.name
            ViewCompat.setAccessibilityHeading(card.consumptionCar, true)
            card.consumptionEmpty.isVisible = consumption.lines.isEmpty()
            consumption.lines.forEach { addLine(card, consumption.car, it) }
            showDiscarded(card, consumption)
        }
    }

    private fun addLine(card: ExpensesConsumptionBinding, car: Vehicle, line: MeasuredLine) {
        val views = ExpensesMeasuredBinding.inflate(inflater, card.consumptionLines, true)
        val row = views.measuredRow
        val measured = line.measured
        val name = context.getString(measured.type.fullName)
        val value = Formatters.consumption(measured.kmPerLiter)
        val details = context.measuredDetails(line)
        row.show(
            fuel = measured.type.basicFuel,
            name = name,
            details = details,
            value = context.getString(R.string.garage_km_per_liter, value),
            note = null,
            spoken = context.getString(R.string.garage_consumption_spoken, name, value) + ". " + details
        )
        ViewCompat.setScreenReaderFocusable(row.root, true)
        views.measuredUse.isVisible = line.use == MeasuredUse.OFFER
        views.measuredUse.contentDescription = context.getString(R.string.consumption_use_spoken, name)
        views.measuredUse.setOnClickListener {
            UseConsumptionSheet.show(sheets, car, measured.type, measured.kmPerLiter)
        }
    }

    private fun showDiscarded(card: ExpensesConsumptionBinding, consumption: CarConsumption) {
        val discarded: List<DiscardedStretch> = consumption.discarded
        card.consumptionDiscarded.isVisible = discarded.isNotEmpty()
        if (discarded.isEmpty()) return
        card.consumptionDiscarded.title = context.resources.getQuantityString(
            R.plurals.consumption_discarded, discarded.size, discarded.size
        )
        card.consumptionDiscarded.setOnClickListener {
            val zone = ZoneId.systemDefault()
            DiscardedSheet.show(sheets, discarded.map { context.discardedText(it, consumption.car, zone) })
        }
    }
}
