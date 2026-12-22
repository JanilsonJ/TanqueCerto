package com.tanquecerto.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.ItemHomeFuelBinding
import com.tanquecerto.app.databinding.SheetHomeBudgetBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelBudget
import com.tanquecerto.app.domain.FuelRange
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.ZoneId

/** "Quanto rodo?": o que um valor compra com os preços da última leitura. Nada é guardado. */
class BudgetSheet : AppSheetFragment() {
    private var binding: SheetHomeBudgetBinding? = null
    private var reading: LastReading? = null
    private var car: Vehicle? = null

    override fun sheetTitle(): CharSequence = getString(R.string.budget_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeBudgetBinding.inflate(inflater, parent, false)
        binding = views
        reading = LastReadingStore.from(requireContext()).get()
        car = VehicleStore.from(requireContext()).getSelectedVehicle()
        if (state == null) views.budgetAmount.text = DEFAULT_AMOUNT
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
        views.budgetNote.text = getString(R.string.budget_note, car.name, originText(reading))
        views.budgetAmount.editText.doAfterTextChanged { render(views, reading, car) }
        views.budgetAmount.onFocusLost = {
            if (NumberInput.parseAmount(views.budgetAmount.text) == null) showError(views)
        }
        render(views, reading, car)
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render(views: SheetHomeBudgetBinding, reading: LastReading, car: Vehicle) {
        val amount = NumberInput.parseAmount(views.budgetAmount.text)
        views.budgetRows.removeAllViews()
        if (amount == null) {
            // Campo vazio é só quem vai digitar outro valor.
            if (views.budgetAmount.text.isEmpty()) views.budgetAmount.error = null else showError(views)
            return
        }
        views.budgetAmount.error = null
        FuelBudget.ranges(amount, reading.prices, car).forEach { addRow(views, it) }
    }

    private fun showError(views: SheetHomeBudgetBinding) {
        views.budgetAmount.error = getString(R.string.budget_amount_error)
    }

    private fun addRow(views: SheetHomeBudgetBinding, range: FuelRange) {
        val row = ItemHomeFuelBinding.inflate(layoutInflater, views.budgetRows, false)
        val name = getString(
            when (range.fuel) {
                Fuel.ETHANOL -> R.string.fuel_ethanol
                Fuel.REGULAR -> R.string.fuel_regular
                Fuel.PREMIUM -> R.string.fuel_premium
            }
        )
        val price = Formatters.price(range.price)
        val liters = Formatters.liters(range.liters)
        val km = range.km?.let(Formatters::distance)
        row.fuelLetter.fuel = range.fuel
        row.fuelName.text = name
        row.fuelPrice.text = getString(R.string.home_price_per_liter, price)
        row.fuelCostPerKm.text = km ?: liters
        row.fuelExtra.text = if (km == null) getString(R.string.budget_no_consumption) else liters
        row.root.contentDescription = if (km == null) {
            getString(R.string.budget_row_spoken_liters, name, price, liters)
        } else {
            getString(R.string.budget_row_spoken, name, price, km, liters)
        }
        views.budgetRows.addView(row.root)
    }

    private fun originText(reading: LastReading): String {
        val context = requireContext()
        return context.originText(
            ReadingOrigin(
                source = reading.source,
                moment = readingMoment(reading.readAtMillis, System.currentTimeMillis(), ZoneId.systemDefault()),
                appName = reading.appPackage?.let { MonitoredApps.label(context, it) }
            )
        )
    }

    companion object {
        private const val TAG = "budget"
        private const val DEFAULT_AMOUNT = "100"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) BudgetSheet().show(manager, TAG)
        }
    }
}
