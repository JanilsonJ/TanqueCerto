package com.tanquecerto.app.ui.home

import android.content.Intent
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
import com.tanquecerto.app.VehicleFormActivity
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.SheetHomeCompareBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters

/**
 * Preços digitados. Vale como última leitura; sem carro, a estimativa aparece aqui mesmo. O que foi
 * digitado e os erros sobrevivem à rotação (estado dos próprios campos).
 */
class CompareSheet : AppSheetFragment() {
    private var binding: SheetHomeCompareBinding? = null
    private var estimateShown = false
    private var firstOpen = false

    override fun sheetTitle(): CharSequence = getString(R.string.compare_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeCompareBinding.inflate(inflater, parent, false)
        binding = views
        firstOpen = state == null
        estimateShown = state?.getBoolean(KEY_ESTIMATE) == true
        if (state == null) {
            val last = LastReadingStore.from(requireContext()).get()?.prices
            fields(views).forEach { (fuel, field) ->
                field.text = last?.get(fuel)?.let(Formatters::priceValue).orEmpty()
            }
        }
        return views.root
    }

    // Só depois de restaurar: senão a restauração do texto contaria como digitação.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val views = binding ?: return
        fields(views).forEach { (fuel, field) -> watch(views, fuel, field) }
        views.comparePremium.editText.setOnEditorActionListener { _, action, _ ->
            val done = action == EditorInfo.IME_ACTION_DONE
            // "Concluído" faz a ação principal, que muda quando a estimativa está na tela.
            if (done) views.compareSubmit.performClick()
            done
        }
        views.compareSubmit.setOnClickListener {
            if (estimateShown) registerCar() else submit(views)
        }
        if (estimateShown) form(views).prices()?.let { showEstimate(views, it) }
    }

    override fun onStart() {
        super.onStart()
        if (!firstOpen) return
        firstOpen = false
        val views = binding ?: return
        val target = when {
            views.compareEthanol.text.isEmpty() -> views.compareEthanol
            views.compareRegular.text.isEmpty() && views.comparePremium.text.isEmpty() -> views.compareRegular
            else -> return
        }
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
        super.onDestroyView()
    }

    private fun fields(views: SheetHomeCompareBinding): Map<Fuel, FieldView> = mapOf(
        Fuel.ETHANOL to views.compareEthanol,
        Fuel.REGULAR to views.compareRegular,
        Fuel.PREMIUM to views.comparePremium
    )

    private fun form(views: SheetHomeCompareBinding) = CompareForm(fields(views).mapValues { it.value.text })

    private fun watch(views: SheetHomeCompareBinding, fuel: Fuel, field: FieldView) {
        field.editText.doAfterTextChanged {
            if (estimateShown) hideEstimate(views)
            // Depois do primeiro erro, a mensagem some assim que o valor fica certo.
            val errors = form(views).errors()
            fields(views).forEach { (other, view) ->
                if (view.error != null) view.error = errors[other]?.let(::message)
            }
        }
        // O FieldView já usa este ouvinte para a borda: chama o dele antes.
        val border = field.editText.onFocusChangeListener
        field.editText.setOnFocusChangeListener { view, focused ->
            border?.onFocusChange(view, focused)
            if (!focused) form(views).formatError(fuel)?.let { field.error = message(it) }
        }
    }

    private fun message(error: PriceError): String = when (error) {
        PriceError.MISSING_ETHANOL -> getString(R.string.compare_error_ethanol)
        PriceError.MISSING_GASOLINE -> getString(R.string.compare_error_gasoline)
        PriceError.OUT_OF_RANGE -> getString(
            R.string.error_price_range,
            Formatters.price(NumberInput.PRICE_RANGE.start),
            Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
        )
    }

    private fun submit(views: SheetHomeCompareBinding) {
        val form = form(views)
        val prices = form.prices()
        if (prices == null) {
            showErrors(views, form.errors())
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

    private fun showErrors(views: SheetHomeCompareBinding, errors: Map<Fuel, PriceError>) {
        val fields = fields(views)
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
        views.compareSubmit.setText(R.string.compare_submit)
        views.compareSubmit.icon = null
    }

    private fun registerCar() {
        startActivity(Intent(requireContext(), VehicleFormActivity::class.java))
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
