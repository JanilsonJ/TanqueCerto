package com.tanquecerto.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.SheetHomeDetourBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.costs
import com.tanquecerto.app.domain.history.DetourResult
import com.tanquecerto.app.domain.history.RefuelInput
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.pumpPriceText
import com.tanquecerto.app.ui.common.shortName
import kotlin.math.abs
import kotlin.math.floor

/** "Vale ir até o outro posto?", a partir dos preços que estão no Início. Nada é guardado. */
class DetourSheet : AppSheetFragment() {
    private var binding: SheetHomeDetourBinding? = null
    private var reading: LastReading? = null
    private var car: Vehicle? = null

    /** Os combustíveis comparados no Início, do melhor para o pior. */
    private var costs: List<FuelCost> = emptyList()
    private var fuel: Fuel? = null

    override fun sheetTitle(): CharSequence = getString(R.string.detour_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeDetourBinding.inflate(inflater, parent, false)
        binding = views
        reading = LastReadingStore.from(requireContext()).get()
        car = VehicleStore.from(requireContext()).getSelectedVehicle()
        costs = reading?.let { FuelComparator.compare(it.prices, car).costs }.orEmpty()
        val saved = state?.getString(KEY_FUEL)
        fuel = costs.firstOrNull { it.fuel.name == saved }?.fuel ?: costs.firstOrNull()?.fuel
        views.detourFuel.isVisible = costs.size > 1
        if (costs.size > 1) {
            views.detourFuel.setOptions(costs.map { getString(it.fuel.shortName) })
            views.detourFuel.selectedIndex = costs.indexOfFirst { it.fuel == fuel }
        }
        if (state == null) views.detourLiters.text = car?.tankOrDefaultLiters?.toString().orEmpty()
        return views.root
    }

    // Só depois de restaurar, para calcular com o que a pessoa tinha digitado.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val views = binding ?: return
        val reading = reading
        val car = car
        // O carro ou a comparação mudaram com a gaveta aberta e o processo recriado.
        if (reading == null || car == null || costs.isEmpty()) {
            dismissAllowingStateLoss()
            return
        }
        views.detourNote.text = getString(R.string.detour_note, car.name, requireContext().originText(reading))
        views.detourFuel.onSelectionChange = { index ->
            fuel = costs[index].fuel
            // O preço de lá era do outro combustível.
            views.detourPrice.text = ""
            render(views, car)
        }
        listOf(views.detourPrice, views.detourDistance, views.detourLiters).forEach { field ->
            field.editText.doAfterTextChanged { render(views, car) }
        }
        render(views, car)
        if (savedInstanceState == null) startTypingIn(views.detourPrice)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_FUEL, fuel?.name)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render(views: SheetHomeDetourBinding, car: Vehicle) {
        val here = costs.first { it.fuel == fuel }
        views.detourHere.text = getString(
            R.string.detour_here, requireContext().pumpPriceText(here.price, here.cashback)
        )
        views.detourCashbackHint.isVisible = here.cashback != null
        val form = DetourForm(views.detourPrice.text, views.detourDistance.text, views.detourLiters.text)
        val kmPerLiter = requireNotNull(car.pumpKmPerLiter(here.fuel.type)) { "Comparação sem consumo" }
        val state = detourState(form, here.netPrice, kmPerLiter)
        DetourField.entries.forEach { field ->
            fieldOf(views, field).error = if (field in state.invalid) message(field) else null
        }
        views.detourResult.root.isVisible = state.result != null
        state.result?.let { renderResult(views, it) }
    }

    private fun fieldOf(views: SheetHomeDetourBinding, field: DetourField): FieldView = when (field) {
        DetourField.PRICE -> views.detourPrice
        DetourField.DISTANCE -> views.detourDistance
        DetourField.LITERS -> views.detourLiters
    }

    private fun message(field: DetourField): String = when (field) {
        DetourField.PRICE -> getString(
            R.string.error_price_range,
            Formatters.price(NumberInput.PRICE_RANGE.start),
            Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
        )
        DetourField.DISTANCE -> getString(R.string.monthly_distance_error)
        DetourField.LITERS -> getString(
            R.string.refuel_error_liters,
            Formatters.litersValue(RefuelInput.MILLILITERS_RANGE.first),
            Formatters.litersValue(RefuelInput.MILLILITERS_RANGE.last)
        )
    }

    private fun renderResult(views: SheetHomeDetourBinding, result: DetourResult) {
        val balance = result.balanceCents
        views.detourResult.estimateLabel.setText(R.string.detour_estimate)
        views.detourResult.estimateTitle.text = when {
            result.isWorthIt -> amount(R.string.detour_worth, balance)
            balance == 0L -> getString(R.string.detour_even)
            else -> amount(R.string.detour_not_worth, balance)
        }
        views.detourResult.estimateText.text = listOf(
            amount(if (result.savingsCents < 0) R.string.detour_dearer else R.string.detour_savings, result.savingsCents),
            amount(R.string.detour_fuel, result.detourCents),
            limitText(result)
        ).joinToString("\n")
    }

    /** A frase já diz se é ganho ou perda: o valor vai sem sinal. */
    private fun amount(@StringRes text: Int, cents: Long): String = getString(text, Formatters.cents(abs(cents)))

    /** Um limite não se arredonda para cima. */
    private fun limitText(result: DetourResult): String {
        val km = floor(result.maxExtraKm)
        return if (km < 1) getString(R.string.detour_no_limit) else getString(R.string.detour_limit, Formatters.distance(km))
    }

    companion object {
        private const val TAG = "detour"
        private const val KEY_FUEL = "fuel"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) DetourSheet().show(manager, TAG)
        }
    }
}
