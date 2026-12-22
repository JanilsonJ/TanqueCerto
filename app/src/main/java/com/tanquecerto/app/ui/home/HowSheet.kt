package com.tanquecerto.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.SheetHomeHowSectionBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.ZoneId
import kotlin.math.roundToInt

/** "Como calculei": os preços, o consumo e a conta do resultado que está no Início. */
class HowSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.how_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val content = LinearLayout(inflater.context).apply { orientation = LinearLayout.VERTICAL }
        val reading = LastReadingStore.from(requireContext()).get()
        val car = VehicleStore.from(requireContext()).getSelectedVehicle()
        val explanation = reading?.let { explain(FuelComparator.compare(it.prices, car), car) }
        // O resultado mudou entre o toque e a gaveta (ou depois de o processo ser recriado).
        if (reading == null || explanation == null) {
            dismissAllowingStateLoss()
            return content
        }
        section(inflater, content, R.string.how_prices, pricesText(reading))
        when (explanation) {
            is Explanation.ByCar -> {
                section(inflater, content, R.string.how_consumption, consumptionText(explanation))
                section(inflater, content, R.string.how_math, mathText(explanation))
                section(inflater, content, R.string.how_tank, tankText(explanation))
            }
            is Explanation.ByRule -> section(
                inflater,
                content,
                R.string.how_math,
                getString(
                    R.string.how_rule,
                    Formatters.estimateRatio(explanation.ratio),
                    Formatters.estimateRatio(explanation.limit),
                    percent(FuelRules.PUMP_ETHANOL_SHARE)
                )
            )
        }
        return content
    }

    private fun section(inflater: LayoutInflater, content: LinearLayout, title: Int, text: String) {
        val views = SheetHomeHowSectionBinding.inflate(inflater, content, true)
        ViewCompat.setAccessibilityHeading(views.howTitle, true)
        views.howTitle.setText(title)
        views.howText.text = text
    }

    private fun pricesText(reading: LastReading): String {
        val context = requireContext()
        val prices = Fuel.entries.mapNotNull { fuel ->
            reading.prices[fuel]?.let {
                getString(R.string.how_price_line, getString(name(fuel)), Formatters.price(it))
            }
        }
        val origin = ReadingOrigin(
            source = reading.source,
            moment = readingMoment(reading.readAtMillis, System.currentTimeMillis(), ZoneId.systemDefault()),
            appName = reading.appPackage?.let { MonitoredApps.label(context, it) }
        )
        return (prices + context.originText(origin)).joinToString("\n")
    }

    private fun consumptionText(explanation: Explanation.ByCar): String = explanation.consumption.joinToString("\n") {
        val fuel = getString(if (it.type == FuelType.ETHANOL) R.string.fuel_ethanol else R.string.vehicle_gasoline)
        when (it) {
            is ConsumptionSource.Table ->
                getString(R.string.how_from_table, fuel, Formatters.consumption(it.kmPerLiter))
            is ConsumptionSource.Typed ->
                getString(R.string.how_typed, fuel, Formatters.consumption(it.kmPerLiter))
            is ConsumptionSource.Adjusted -> getString(
                R.string.how_adjusted,
                fuel,
                Formatters.consumption(it.pumpKmPerLiter),
                Formatters.consumption(it.tableKmPerLiter),
                percent(FuelRules.TABLE_ETHANOL_SHARE),
                percent(FuelRules.PUMP_ETHANOL_SHARE)
            )
        }
    }

    private fun mathText(explanation: Explanation.ByCar): String {
        val costs = Formatters.costsPerKm(explanation.costs.map { it.costPerKm })
        val used = explanation.consumption.associateBy { it.type }
        val lines = explanation.costs.zip(costs).map { (cost, text) ->
            val kmPerLiter = when (val source = used.getValue(cost.fuel.type)) {
                is ConsumptionSource.Table -> source.kmPerLiter
                is ConsumptionSource.Typed -> source.kmPerLiter
                is ConsumptionSource.Adjusted -> source.pumpKmPerLiter
            }
            getString(
                R.string.how_math_line,
                getString(name(cost.fuel)),
                Formatters.price(cost.price),
                Formatters.consumption(kmPerLiter),
                text
            )
        }
        val tie = listOfNotNull(
            getString(R.string.how_tie, percent(FuelRules.TIE_THRESHOLD)).takeIf { explanation.tie }
        )
        return (listOf(getString(R.string.how_formula)) + lines + tie).joinToString("\n")
    }

    private fun tankText(explanation: Explanation.ByCar): String = getString(
        if (explanation.tankInformed) R.string.how_tank_informed else R.string.how_tank_default,
        explanation.tankLiters
    )

    private fun percent(share: Double): String = "${(share * HUNDRED).roundToInt()}%"

    private fun name(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
    }

    companion object {
        private const val TAG = "how"
        private const val HUNDRED = 100

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) HowSheet().show(manager, TAG)
        }
    }
}
