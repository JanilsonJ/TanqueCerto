package com.tanquecerto.app.ui.home

import android.graphics.Rect
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.databinding.ItemHomeCompareFieldBinding
import com.tanquecerto.app.databinding.SheetHomeCompareBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.priceRangeError
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.time.ZoneId

/**
 * Preços digitados. Vale como última leitura; sem carro, a estimativa aparece aqui mesmo. O que foi
 * digitado e os erros sobrevivem à rotação (estado dos próprios campos).
 */
class CompareSheet : AppSheetFragment() {
    private var binding: SheetHomeCompareBinding? = null
    private var estimateShown = false

    /** O motor do carro em uso ao abrir; os campos são os combustíveis dele. */
    private var engine = EngineType.FLEX
    private var fields: Map<Fuel, FieldView> = emptyMap()
    private var cashbackFields: Map<Fuel, FieldView> = emptyMap()

    override fun sheetTitle(): CharSequence = getString(R.string.compare_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeCompareBinding.inflate(inflater, parent, false)
        binding = views
        val car = VehicleStore.from(requireContext()).getSelectedVehicle()
        engine = car.engineOrFlex
        fields = createFields(inflater, views)
        cashbackFields = createCashbackFields(inflater, views)
        ViewCompat.setAccessibilityHeading(views.compareCashbackTitle, true)
        views.compareHint.setText(
            if (comparesTypes) R.string.compare_hint else R.string.compare_hint_single_fuel
        )
        views.compareSubmit.setText(submitLabel)
        // A estimativa é de quem não tem carro; um pode ter sido cadastrado com a tela fora da memória.
        estimateShown = car == null && state?.getBoolean(KEY_ESTIMATE) == true
        if (state == null) {
            val last = LastReadingStore.from(requireContext()).get()?.prices
            fields.forEach { (fuel, field) -> field.text = priceText(last?.get(fuel)) }
            cashbackFields.forEach { (fuel, field) -> field.text = priceText(last?.cashback?.get(fuel)) }
        }
        showCashback(views, state?.getBoolean(KEY_CASHBACK) ?: cashbackFields.values.any { it.text.isNotEmpty() })
        return views.root
    }

    private fun priceText(price: PricePerLiter?) = price?.let(Formatters::priceValue).orEmpty()

    /** Falso quando o motor usa um tipo só: aí não há melhor opção, há um custo. */
    private val comparesTypes: Boolean get() = engine.fuelTypes.size > 1

    private val submitLabel: Int
        get() = if (comparesTypes) R.string.compare_submit else R.string.compare_submit_single_fuel

    private fun createFields(inflater: LayoutInflater, views: SheetHomeCompareBinding): Map<Fuel, FieldView> =
        engine.fuels.associateWith { fuel ->
            // Só ao lado do etanol a aditivada é um extra; sem ele, qualquer uma das duas basta.
            val label = if (comparesTypes && fuel == Fuel.PREMIUM) R.string.compare_premium_label else fuel.fullName
            addField(inflater, views.compareFields, fuel, fieldId(fuel), label)
        }

    private fun createCashbackFields(inflater: LayoutInflater, views: SheetHomeCompareBinding): Map<Fuel, FieldView> =
        engine.fuels.associateWith { fuel ->
            addField(inflater, views.compareCashbackFields, fuel, cashbackId(fuel), cashbackLabel(fuel))
                .also { it.editText.imeOptions = EditorInfo.IME_ACTION_NEXT }
        }.also { it.values.last().editText.imeOptions = EditorInfo.IME_ACTION_DONE }

    private fun addField(
        inflater: LayoutInflater,
        parent: ViewGroup,
        fuel: Fuel,
        @IdRes id: Int,
        @StringRes label: Int
    ): FieldView = ItemHomeCompareFieldBinding.inflate(inflater, parent, false).root.also {
        it.id = id
        it.fuel = fuel
        it.label = getString(label)
        parent.addView(it)
    }

    @IdRes
    private fun fieldId(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.id.compareEthanol
        Fuel.REGULAR -> R.id.compareRegular
        Fuel.PREMIUM -> R.id.comparePremium
        Fuel.DIESEL -> R.id.compareDiesel
        Fuel.DIESEL_S10 -> R.id.compareDieselS10
    }

    @IdRes
    private fun cashbackId(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.id.compareCashbackEthanol
        Fuel.REGULAR -> R.id.compareCashbackRegular
        Fuel.PREMIUM -> R.id.compareCashbackPremium
        Fuel.DIESEL -> R.id.compareCashbackDiesel
        Fuel.DIESEL_S10 -> R.id.compareCashbackDieselS10
    }

    @StringRes
    private fun cashbackLabel(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.string.cashback_ethanol
        Fuel.REGULAR -> R.string.cashback_regular
        Fuel.PREMIUM -> R.string.cashback_premium
        Fuel.DIESEL -> R.string.cashback_diesel
        Fuel.DIESEL_S10 -> R.string.cashback_diesel_s10
    }

    private fun showCashback(views: SheetHomeCompareBinding, shown: Boolean) {
        views.compareCashback.isVisible = shown
        views.compareAddCashback.isVisible = !shown
        // O "Concluído" do teclado fica no último campo da tela.
        fields.values.last().editText.imeOptions =
            if (shown) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
    }

    private fun addCashback(views: SheetHomeCompareBinding) {
        showCashback(views, true)
        val first = cashbackFields.values.first().editText
        first.requestFocus()
        dialog?.window?.let { WindowCompat.getInsetsController(it, first).show(WindowInsetsCompat.Type.ime()) }
    }

    // Só depois de restaurar: senão a restauração do texto contaria como digitação.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val views = binding ?: return
        fields.forEach { (fuel, field) ->
            watch(views, field) { form().formatError(fuel)?.let(::message) }
        }
        cashbackFields.forEach { (fuel, field) ->
            watch(views, field) { form().cashbackError(fuel)?.let(::message) }
        }
        listOf(fields, cashbackFields).forEach { group ->
            group.values.last().editText.setOnEditorActionListener { _, action, _ ->
                val done = action == EditorInfo.IME_ACTION_DONE
                // "Concluído" faz a ação principal, que muda quando a estimativa está na tela.
                if (done) views.compareSubmit.performClick()
                done
            }
        }
        views.compareAddCashback.setOnClickListener { addCashback(views) }
        views.compareSubmit.setOnClickListener {
            if (estimateShown) registerCar() else submit(views)
        }
        if (estimateShown) form().prices()?.let { showEstimate(views, it) }
        if (savedInstanceState == null) fields[form().errors().keys.firstOrNull()]?.let(::startTypingIn)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_ESTIMATE, estimateShown)
        binding?.let { outState.putBoolean(KEY_CASHBACK, it.compareCashback.isVisible) }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        binding = null
        fields = emptyMap()
        cashbackFields = emptyMap()
        super.onDestroyView()
    }

    private fun form() =
        CompareForm(fields.mapValues { it.value.text }, engine, cashbackFields.mapValues { it.value.text })

    /** [formatError] é o que já dá para apontar ao sair do campo. */
    private fun watch(views: SheetHomeCompareBinding, field: FieldView, formatError: () -> String?) {
        field.editText.doAfterTextChanged {
            if (estimateShown) hideEstimate(views)
            // Depois do primeiro erro, a mensagem some assim que o valor fica certo.
            errorMessages().forEach { (view, message) -> if (view.error != null) view.error = message }
        }
        field.onFocusLost = { formatError()?.let { field.error = it } }
    }

    /** Todos os campos, na ordem da tela, com a mensagem de cada um ou `null`. */
    private fun errorMessages(): Map<FieldView, String?> {
        val form = form()
        val errors = form.errors()
        val cashbackErrors = form.cashbackErrors()
        return fields.entries.associate { (fuel, field) -> field to errors[fuel]?.let(::message) } +
            cashbackFields.entries.associate { (fuel, field) -> field to cashbackErrors[fuel]?.let(::message) }
    }

    private fun message(error: CashbackError): String = getString(
        when (error) {
            CashbackError.FORMAT -> R.string.refuel_error_cashback
            CashbackError.NOT_BELOW_PRICE -> R.string.refuel_error_cashback_high
            CashbackError.NO_PRICE -> R.string.cashback_error_no_price
        }
    )

    private fun message(error: PriceError): String = when (error) {
        is PriceError.Missing -> getString(
            when (error.type) {
                FuelType.ETHANOL -> R.string.compare_error_ethanol
                FuelType.GASOLINE -> R.string.compare_error_gasoline
                FuelType.DIESEL -> R.string.compare_error_diesel
            }
        )
        PriceError.OutOfRange -> requireContext().priceRangeError()
    }

    private fun submit(views: SheetHomeCompareBinding) {
        val prices = form().prices()
        if (prices == null) {
            showErrors()
            return
        }
        val car = VehicleStore.from(requireContext()).getSelectedVehicle()
        val store = LastReadingStore.from(requireContext())
        readingWith(prices, store.get(), engine, System.currentTimeMillis(), ZoneId.systemDefault())?.let {
            store.save(it)
            HistoryRepository.from(requireContext()).saveComparison(it, car)
        }
        if (car != null) {
            dismiss()
        } else {
            showEstimate(views, prices)
        }
    }

    private fun showErrors() {
        val messages = errorMessages()
        messages.forEach { (field, message) -> field.error = message }
        val first = messages.entries.firstOrNull { it.value != null }?.key ?: return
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
        private const val KEY_CASHBACK = "cashback"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) CompareSheet().show(manager, TAG)
        }
    }
}
