package com.tanquecerto.app.ui.home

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
import com.tanquecerto.app.databinding.ItemHomeFuelBinding
import com.tanquecerto.app.databinding.SheetHomeMonthlyBinding
import com.tanquecerto.app.domain.DistancePeriod
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.MonthlyEstimate
import com.tanquecerto.app.domain.MonthlyFuel
import com.tanquecerto.app.domain.MonthlySaving
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.ZoneId

/** Gasto estimado por mês com os preços da última leitura. Nada é guardado. */
class MonthlySheet : AppSheetFragment() {
    private var binding: SheetHomeMonthlyBinding? = null
    private var reading: LastReading? = null
    private var car: Vehicle? = null
    private var period = DistancePeriod.WEEK

    override fun sheetTitle(): CharSequence = getString(R.string.monthly_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeMonthlyBinding.inflate(inflater, parent, false)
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
        views.monthlyNote.text = getString(R.string.monthly_note, car.name, originText(reading))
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

    private fun render(views: SheetHomeMonthlyBinding, reading: LastReading, car: Vehicle) {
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

    private fun addRow(views: SheetHomeMonthlyBinding, fuel: MonthlyFuel) {
        val row = ItemHomeFuelBinding.inflate(layoutInflater, views.monthlyRows, false)
        val name = fuelName(fuel.fuel)
        val price = getString(R.string.home_price_per_liter, Formatters.price(fuel.price))
        val cost = fuel.cents?.let(Formatters::cents)
        val interval = fuel.refuelEveryDays?.let {
            resources.getQuantityString(R.plurals.monthly_interval, it, it)
        }
        val liters = fuel.liters?.let(Formatters::liters)
        row.fuelLetter.fuel = fuel.fuel
        row.fuelName.text = name
        row.fuelPrice.text = liters?.let { getString(R.string.monthly_price_and_liters, price, it) } ?: price
        row.fuelCostPerKm.text = cost ?: getString(R.string.budget_no_consumption)
        row.fuelExtra.isVisible = interval != null
        row.fuelExtra.text = interval
        row.root.contentDescription =
            listOfNotNull(name, price, liters, cost ?: getString(R.string.budget_no_consumption), interval)
                .joinToString(", ")
        views.monthlyRows.addView(row.root)
    }

    private fun savingText(saving: MonthlySaving): String {
        val cheaper = fuelName(saving.cheaper).lowercase()
        val other = fuelName(saving.other).lowercase()
        return if (saving.cents == 0L) {
            getString(R.string.monthly_same_cost, cheaper, other)
        } else {
            getString(R.string.monthly_saving, cheaper, Formatters.cents(saving.cents), other)
        }
    }

    private fun fuelName(fuel: Fuel): String = getString(
        when (fuel) {
            Fuel.ETHANOL -> R.string.fuel_ethanol
            Fuel.REGULAR -> R.string.fuel_regular
            Fuel.PREMIUM -> R.string.fuel_premium
        }
    )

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
        private const val TAG = "monthly"
        private const val KEY_PERIOD = "period"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) MonthlySheet().show(manager, TAG)
        }
    }
}
