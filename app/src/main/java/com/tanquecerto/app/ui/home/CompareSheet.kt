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
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.databinding.ItemHomeCompareFieldBinding
import com.tanquecerto.app.databinding.SheetHomeCompareBinding
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.priceRangeError
import java.time.ZoneId

/**
 * Preços digitados, que passam a valer como última leitura. Ao terminar, quem abriu a gaveta recebe
 * [RESULT] com o pedido que passou a [show] e decide o que vem depois; fechar sem enviar não avisa. O
 * que foi digitado e os erros sobrevivem à rotação (estado dos próprios campos).
 */
class CompareSheet : AppSheetFragment() {
    private var binding: SheetHomeCompareBinding? = null

    /** De quando são os preços que já vieram nos campos; nulo quando nenhum veio. */
    private var origin: String? = null

    /** O motor do carro em uso ao abrir; os campos são os combustíveis dele. */
    private var engine = EngineType.FLEX
    private var fields: Map<Fuel, FieldView> = emptyMap()
    private var cashbackFields: Map<Fuel, FieldView> = emptyMap()

    override fun sheetTitle(): CharSequence = getString(R.string.compare_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetHomeCompareBinding.inflate(inflater, parent, false)
        binding = views
        engine = VehicleStore.from(requireContext()).getSelectedVehicle().engineOrFlex
        fields = createFields(inflater, views)
        cashbackFields = createCashbackFields(inflater, views)
        ViewCompat.setAccessibilityHeading(views.compareCashbackTitle, true)
        views.compareHint.setText(
            if (comparesTypes) R.string.compare_hint else R.string.compare_hint_single_fuel
        )
        views.compareSubmit.setText(submitLabel)
        if (state == null) {
            val last = LastReadingStore.from(requireContext()).get()
            fields.forEach { (fuel, field) -> field.text = priceText(last?.prices?.get(fuel)) }
            cashbackFields.forEach { (fuel, field) -> field.text = priceText(last?.prices?.cashback?.get(fuel)) }
            origin = last?.takeUnless { it.prices.acceptedBy(engine).isEmpty }?.let(requireContext()::originText)
        } else {
            // A última leitura pode ter mudado com a gaveta aberta; os campos são os de antes.
            origin = state.getString(KEY_ORIGIN)
        }
        views.compareHint.isVisible = origin == null
        views.compareOrigin.isVisible = origin != null
        views.compareOrigin.text = origin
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
            watch(field) { form().formatError(fuel)?.let(::message) }
        }
        cashbackFields.forEach { (fuel, field) ->
            watch(field) { form().cashbackError(fuel)?.let(::message) }
        }
        listOf(fields, cashbackFields).forEach { group ->
            group.values.last().editText.setOnEditorActionListener { _, action, _ ->
                val done = action == EditorInfo.IME_ACTION_DONE
                if (done) submit()
                done
            }
        }
        views.compareAddCashback.setOnClickListener { addCashback(views) }
        views.compareSubmit.setOnClickListener { submit() }
        if (savedInstanceState == null) fields[form().errors().keys.firstOrNull()]?.let(::startTypingIn)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_ORIGIN, origin)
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
    private fun watch(field: FieldView, formatError: () -> String?) {
        field.editText.doAfterTextChanged {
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

    private fun submit() {
        val prices = form().prices()
        if (prices == null) {
            showErrors()
            return
        }
        val car = VehicleStore.from(requireContext()).getSelectedVehicle()
        val store = LastReadingStore.from(requireContext())
        val last = store.get()
        val reading = readingWith(prices, last, engine, System.currentTimeMillis(), ZoneId.systemDefault())
        // Pedida antes: quem observa a última leitura e lê o histórico já encontra a comparação lá. Vai
        // mesmo sem mudança: a da última leitura pode ter sido apagada ou nem ter chegado a ser gravada.
        HistoryRepository.from(requireContext()).saveComparison(reading, car)
        if (reading != last) store.save(reading)
        parentFragmentManager.setFragmentResult(RESULT, arguments?.getBundle(KEY_REQUEST) ?: Bundle.EMPTY)
        dismiss()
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

    companion object {
        /** Chega a quem abriu, pelo mesmo gerenciador que passou a [show], quando os preços foram enviados. */
        const val RESULT = "compare"
        private const val TAG = "compare"
        private const val KEY_ORIGIN = "origin"
        private const val KEY_CASHBACK = "cashback"
        private const val KEY_REQUEST = "request"

        /**
         * Fecha as gavetas e o menu que estiverem abertos: ficariam por cima ou por baixo do que foi
         * pedido, e as contas, com os preços de antes.
         *
         * @param keepsThis se o pedido é justamente esta gaveta: aberta, ela fica, com o que já foi
         * digitado nela.
         */
        fun dismissOpen(manager: FragmentManager, keepsThis: Boolean) = manager.fragments
            .filterIsInstance<DialogFragment>()
            .filterNot { keepsThis && it is CompareSheet }
            .forEach(DialogFragment::dismiss)

        /**
         * @param request o que quem abre quer receber de volta em [RESULT]. Fica nos argumentos: gira com
         * a tela e some com a gaveta. Se ela já estiver aberta, vale o pedido mais novo.
         */
        fun show(manager: FragmentManager, request: Bundle = Bundle.EMPTY) {
            val open = manager.findFragmentByTag(TAG)
            if (open == null) {
                CompareSheet().apply { arguments = bundleOf(KEY_REQUEST to request) }.show(manager, TAG)
            } else {
                open.arguments?.putBundle(KEY_REQUEST, request)
            }
        }
    }
}
