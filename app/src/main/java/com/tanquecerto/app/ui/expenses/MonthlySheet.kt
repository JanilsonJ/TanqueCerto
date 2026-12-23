package com.tanquecerto.app.ui.expenses

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.SheetExpensesMonthlyBinding
import com.tanquecerto.app.databinding.ViewFuelRowBinding
import com.tanquecerto.app.domain.DistancePeriod
import com.tanquecerto.app.domain.MonthlyEstimate
import com.tanquecerto.app.domain.MonthlyFuel
import com.tanquecerto.app.domain.MonthlySaving
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.pumpPriceText
import com.tanquecerto.app.ui.home.originText

/** Gasto estimado por mês com os preços da última leitura. Nada é guardado. */
class MonthlySheet : AppSheetFragment() {
    private var binding: SheetExpensesMonthlyBinding? = null
    private var reading: LastReading? = null
    private var car: Vehicle? = null
    private var period = DistancePeriod.WEEK

    override fun sheetTitle(): CharSequence = getString(R.string.monthly_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetExpensesMonthlyBinding.inflate(inflater, parent, false)
        binding = views
        reading = LastReadingStore.from(requireContext()).get()
        car = VehicleStore.from(requireContext()).getSelectedVehicle()
        state?.getString(KEY_PERIOD)?.let { period = DistancePeriod.valueOf(it) }
        views.monthlyPeriod.setOptions(
            listOf(getString(R.string.monthly_per_week), getString(R.string.monthly_per_month))
        )
        views.monthlyPeriod.selectedIndex = period.ordinal
        return views.root
    }

    // Só depois de restaurar, para calcular com o valor que a pessoa tinha digitado.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val views = binding ?: return
        val reading = reading
        val car = car
        // O carro ou a leitura sumiram com a gaveta aberta e o processo recriado.
        if (reading == null || car == null) {
            dismissAllowingStateLoss()
            return
        }
        views.monthlyNote.text = getString(R.string.monthly_note, car.name, requireContext().originText(reading))
        views.monthlyDistance.editText.doAfterTextChanged { render(views, reading, car) }
        views.monthlyPeriod.onSelectionChange = { index ->
            period = DistancePeriod.entries[index]
            render(views, reading, car)
        }
        render(views, reading, car)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_PERIOD, period.name)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render(views: SheetExpensesMonthlyBinding, reading: LastReading, car: Vehicle) {
        val text = views.monthlyDistance.text
        val km = NumberInput.parseDistance(text)
        views.monthlyDistance.error = if (km == null && text.isNotBlank()) {
            getString(R.string.monthly_distance_error)
        } else {
            null
        }
        val fuels = km?.let {
            MonthlyEstimate.fuels(MonthlyEstimate.monthlyKm(it, period), reading.prices, car)
        }.orEmpty()
        views.monthlyRows.removeAllViews()
        fuels.forEach { addRow(views, it) }
        val saving = MonthlyEstimate.saving(fuels)
        views.monthlySaving.isVisible = saving != null
        if (saving != null) views.monthlySaving.text = savingText(saving)
    }

    private fun addRow(views: SheetExpensesMonthlyBinding, fuel: MonthlyFuel) {
        val row = ViewFuelRowBinding.inflate(layoutInflater, views.monthlyRows, false)
        val name = getString(fuel.fuel.fullName)
        val price = requireContext().pumpPriceText(fuel.price, fuel.cashback)
        val cost = fuel.cents?.let(Formatters::cents)
        val interval = fuel.refuelEveryDays?.let {
            resources.getQuantityString(R.plurals.monthly_interval, it, it)
        }
        val liters = fuel.liters?.let(Formatters::liters)
        row.rowLetter.fuel = fuel.fuel
        row.rowName.text = name
        row.rowDetails.text = liters?.let { getString(R.string.monthly_price_and_liters, price, it) } ?: price
        row.rowValue.text = cost ?: getString(R.string.budget_no_consumption)
        row.rowNote.isVisible = interval != null
        row.rowNote.text = interval
        row.root.contentDescription =
            listOfNotNull(name, price, liters, cost ?: getString(R.string.budget_no_consumption), interval)
                .joinToString(", ")
        views.monthlyRows.addView(row.root)
    }

    private fun savingText(saving: MonthlySaving): String {
        val cheaper = getString(saving.cheaper.fullName).lowercase()
        val other = getString(saving.other.fullName).lowercase()
        return if (saving.cents == 0L) {
            getString(R.string.monthly_same_cost, cheaper, other)
        } else {
            getString(R.string.monthly_saving, cheaper, Formatters.cents(saving.cents), other)
        }
    }

    companion object {
        private const val TAG = "monthly"
        private const val KEY_PERIOD = "period"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) MonthlySheet().show(manager, TAG)
        }
    }
}
