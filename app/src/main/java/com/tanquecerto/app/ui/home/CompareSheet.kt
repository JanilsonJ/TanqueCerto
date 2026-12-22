package com.tanquecerto.app.ui.home

import android.graphics.Rect
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.ItemHomeCompareFieldBinding
import com.tanquecerto.app.databinding.SheetHomeCompareBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity

/**
 * Preços digitados. Vale como última leitura; sem carro, a estimativa aparece aqui mesmo. O que foi
 * digitado e os erros sobrevivem à rotação (estado dos próprios campos).
 */
class CompareSheet : AppSheetFragment() {
    private var binding: SheetHomeCompareBinding? = null
    private var estimateShown = false
    private var firstOpen = false

    /** O motor do carro em uso ao abrir; os campos são os combustíveis dele. */
    private var engine = EngineType.FLEX
    private var fields: Map<Fuel, FieldView> = emptyMap()

    override fun sheetTitle(): CharSequence = getString(R.string.compare_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeCompareBinding.inflate(inflater, parent, false)
        binding = views
        val car = VehicleStore.from(requireContext()).getSelectedVehicle()
        engine = car.engineOrFlex
        fields = createFields(inflater, views)
        views.compareHint.setText(
            if (comparesTypes) R.string.compare_hint else R.string.compare_hint_single_fuel
        )
        views.compareSubmit.setText(submitLabel)
        firstOpen = state == null
        // A estimativa é de quem não tem carro; um pode ter sido cadastrado com a tela fora da memória.
        estimateShown = car == null && state?.getBoolean(KEY_ESTIMATE) == true
        if (state == null) {
            val last = LastReadingStore.from(requireContext()).get()?.prices
            fields.forEach { (fuel, field) ->
                field.text = last?.get(fuel)?.let(Formatters::priceValue).orEmpty()
            }
        }
        return views.root
    }

    /** Falso quando o motor usa um tipo só: aí não há melhor opção, há um custo. */
    private val comparesTypes: Boolean get() = engine.fuelTypes.size > 1

    private val submitLabel: Int
        get() = if (comparesTypes) R.string.compare_submit else R.string.compare_submit_single_fuel

    private fun createFields(inflater: LayoutInflater, views: SheetHomeCompareBinding): Map<Fuel, FieldView> {
        val created = engine.fuels.associateWith { fuel ->
            ItemHomeCompareFieldBinding.inflate(inflater, views.compareFields, false).root.also {
                it.id = fieldId(fuel)
                it.fuel = fuel
                it.label = getString(
                    // Só ao lado do etanol a aditivada é um extra; sem ele, qualquer uma das duas basta.
                    if (comparesTypes && fuel == Fuel.PREMIUM) R.string.compare_premium_label else fuel.fullName
                )
                views.compareFields.addView(it)
            }
        }
        created.values.last().editText.imeOptions = EditorInfo.IME_ACTION_DONE
        return created
    }

    private fun fieldId(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.id.compareEthanol
        Fuel.REGULAR -> R.id.compareRegular
        Fuel.PREMIUM -> R.id.comparePremium
        Fuel.DIESEL -> R.id.compareDiesel
        Fuel.DIESEL_S10 -> R.id.compareDieselS10
    }

    // Só depois de restaurar: senão a restauração do texto contaria como digitação.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val views = binding ?: return
        fields.forEach { (fuel, field) -> watch(views, fuel, field) }
        fields.values.last().editText.setOnEditorActionListener { _, action, _ ->
            val done = action == EditorInfo.IME_ACTION_DONE
            // "Concluído" faz a ação principal, que muda quando a estimativa está na tela.
            if (done) views.compareSubmit.performClick()
            done
        }
        views.compareSubmit.setOnClickListener {
            if (estimateShown) registerCar() else submit(views)
        }
        if (estimateShown) form().prices()?.let { showEstimate(views, it) }
    }

    override fun onStart() {
        super.onStart()
        if (!firstOpen) return
        firstOpen = false
        val target = fields[form().errors().keys.firstOrNull()] ?: return
        target.editText.requestFocus()
        @Suppress("DEPRECATION")
        dialog?.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_ESTIMATE, estimateShown)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding = null
        fields = emptyMap()
        super.onDestroyView()
    }

    private fun form() = CompareForm(fields.mapValues { it.value.text }, engine)

    private fun watch(views: SheetHomeCompareBinding, fuel: Fuel, field: FieldView) {
        field.editText.doAfterTextChanged {
            if (estimateShown) hideEstimate(views)
            // Depois do primeiro erro, a mensagem some assim que o valor fica certo.
            val errors = form().errors()
            fields.forEach { (other, view) ->
                if (view.error != null) view.error = errors[other]?.let(::message)
            }
        }
        // O FieldView já usa este ouvinte para a borda: chama o dele antes.
        val border = field.editText.onFocusChangeListener
        field.editText.setOnFocusChangeListener { view, focused ->
            border?.onFocusChange(view, focused)
            if (!focused) form().formatError(fuel)?.let { field.error = message(it) }
        }
    }

    private fun message(error: PriceError): String = when (error) {
        is PriceError.Missing -> getString(
            when (error.type) {
                FuelType.ETHANOL -> R.string.compare_error_ethanol
                FuelType.GASOLINE -> R.string.compare_error_gasoline
                FuelType.DIESEL -> R.string.compare_error_diesel
            }
        )
        PriceError.OutOfRange -> getString(
            R.string.error_price_range,
            Formatters.price(NumberInput.PRICE_RANGE.start),
            Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
        )
    }

    private fun submit(views: SheetHomeCompareBinding) {
        val form = form()
        val prices = form.prices()
        if (prices == null) {
            showErrors(form.errors())
            return
        }
        LastReadingStore.from(requireContext())
            .save(LastReading(prices, System.currentTimeMillis(), null, ReadingSource.TYPED))
        if (VehicleStore.from(requireContext()).getSelectedVehicle() != null) {
            dismiss()
        } else {
            showEstimate(views, prices)
        }
    }

    private fun showErrors(errors: Map<Fuel, PriceError>) {
        fields.forEach { (fuel, field) -> field.error = errors[fuel]?.let(::message) }
        val first = fields.entries.firstOrNull { it.key in errors }?.value ?: return
        first.editText.requestFocus()
        // A mensagem fica abaixo da caixa: rola até ela também.
        first.post { first.requestRectangleOnScreen(Rect(0, 0, first.width, first.height)) }
        first.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun showEstimate(views: SheetHomeCompareBinding, prices: FuelPrices) {
        // Sem carro e com etanol e gasolina, a comparação é sempre uma estimativa.
        val estimate = FuelComparator.compare(prices, null) as Comparison.Estimate
        estimateShown = true
        views.compareEstimate.show(estimate)
        views.compareEstimate.root.isVisible = true
        views.compareSubmit.setText(R.string.home_register_car)
        views.compareSubmit.setIconResource(R.drawable.ic_plus)
        dialog?.window?.let {
            WindowCompat.getInsetsController(it, views.root).hide(WindowInsetsCompat.Type.ime())
        }
        views.compareSubmit.post {
            views.compareSubmit.requestRectangleOnScreen(
                Rect(0, 0, views.compareSubmit.width, views.compareSubmit.height)
            )
        }
    }

    private fun hideEstimate(views: SheetHomeCompareBinding) {
        estimateShown = false
        views.compareEstimate.root.isVisible = false
        views.compareSubmit.setText(submitLabel)
        views.compareSubmit.icon = null
    }

    private fun registerCar() {
        startActivity(VehicleFormActivity.intent(requireContext()))
        dismiss()
    }

    companion object {
        private const val TAG = "compare"
        private const val KEY_ESTIMATE = "estimate"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) CompareSheet().show(manager, TAG)
        }
    }
}
