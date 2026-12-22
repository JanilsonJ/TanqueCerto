package com.tanquecerto.app.ui.vehicle

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.databinding.VehicleStepConsumptionBinding
import com.tanquecerto.app.domain.ConsumptionCheck
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters

/** Passo 2: tipo de uso, consumos e tanque. */
class ConsumptionStepFragment : StepFragment() {
    private var binding: VehicleStepConsumptionBinding? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        VehicleStepConsumptionBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    override fun bind() {
        val views = requireNotNull(binding)
        val draft = form.draft
        ViewCompat.setAccessibilityHeading(views.usageLabel, true)
        ViewCompat.setAccessibilityHeading(views.cardTitle, true)
        limit(views.ethanolField, draft.ethanol, CONSUMPTION_LENGTH)
        limit(views.gasolineField, draft.gasoline, CONSUMPTION_LENGTH)
        limit(views.tankField, draft.tank, TANK_LENGTH)
        limit(views.roadEthanolField, draft.roadEthanol, CONSUMPTION_LENGTH)
        limit(views.roadGasolineField, draft.roadGasoline, CONSUMPTION_LENGTH)
        views.roadEthanolField.text = draft.roadEthanol
        views.roadGasolineField.text = draft.roadGasoline
        views.ethanolField.text = draft.ethanol
        views.gasolineField.text = draft.gasoline
        views.tankField.text = draft.tank

        watch(views.ethanolField, ::consumptionMessageEthanol) { text -> form.update { it.copy(ethanol = text) } }
        watch(views.gasolineField, ::consumptionMessageGasoline) { text -> form.update { it.copy(gasoline = text) } }
        watch(views.roadEthanolField, ::roadMessageEthanol) { text -> form.update { it.copy(roadEthanol = text) } }
        watch(views.roadGasolineField, ::roadMessageGasoline) { text -> form.update { it.copy(roadGasoline = text) } }
        watch(views.tankField, ::tankMessage) { text -> form.update { it.copy(tank = text) } }
        views.tankField.editText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) proceed()
            action == EditorInfo.IME_ACTION_DONE
        }
        views.usage.onSelectionChange = ::choose
        views.footer.primaryButton.setText(
            if (draft.only == null) R.string.vehicle_continue else R.string.vehicle_save
        )
        views.footer.primaryButton.setOnClickListener { proceed() }
        if (draft.manual && draft.ethanol.isEmpty()) openKeyboard(views.ethanolField)
    }

    override fun render() {
        val views = binding ?: return
        val draft = form.draft
        val showUsage = draft.entry != null
        views.usageLabel.isVisible = showUsage
        views.usage.isVisible = showUsage
        views.usage.selectedIndex = draft.usage?.ordinal ?: NO_SELECTION
        val typed = draft.isTyped(form.original)
        // Carro da tabela cuja versão não foi reconhecida: sem isto o seletor some sem explicação.
        views.usageUnavailable.isVisible = !showUsage && !typed && form.catalog is CatalogState.Ready
        // Escritos pelo código ao trocar o uso.
        if (views.ethanolField.text != draft.ethanol) {
            views.ethanolField.text = draft.ethanol
            views.ethanolField.error = null
        }
        if (views.gasolineField.text != draft.gasoline) {
            views.gasolineField.text = draft.gasoline
            views.gasolineField.error = null
        }
        val entry = draft.entry
        val fromTable = entry != null && draft.fill?.usage != null
        views.consumptionHint.isVisible = fromTable
        if (fromTable && entry != null) {
            views.consumptionHint.text = getString(R.string.vehicle_inmetro_hint, entry.model, entry.year)
        }
        views.tankHint.setText(if (typed) R.string.vehicle_tank_hint else R.string.vehicle_tank_hint_inmetro)
        views.footer.saveError.isVisible = form.saveFailed
        renderRatio(views)
        renderRoad(views)
    }

    private fun renderRoad(views: VehicleStepConsumptionBinding) {
        views.roadSection.isVisible = form.draft.asksRoad(form.original)
    }

    /** Aviso de consumos estranhos e a prévia, ou como medir, para quem digita à mão. */
    private fun renderRatio(views: VehicleStepConsumptionBinding) {
        val draft = form.draft
        val ethanol = NumberInput.parseConsumption(draft.ethanol)
        val gasoline = NumberInput.parseConsumption(draft.gasoline)
        views.ratioWarning.isVisible =
            ethanol != null && gasoline != null && ConsumptionCheck.isUnusual(ethanol, gasoline)

        // O mesmo tipo de uso que o salvamento vai gravar: é ele que diz se o consumo é da tabela.
        val usage = if (gasoline != null && ethanol != null) draft.fill?.usageFor(gasoline, ethanol) else null
        val car = Vehicle(draft.id, "", gasoline, ethanol, usage = usage)
        val cutoff = FuelComparator.ethanolCutoff(car)
        val typed = draft.isTyped(form.original)
        views.card.isVisible = typed || cutoff != null
        if (typed) {
            views.cardLabel.isVisible = false
            views.cardTitle.setText(R.string.vehicle_measure_title)
            views.cardText.setText(R.string.vehicle_measure_steps)
            views.cardText.isVisible = true
        } else if (cutoff != null) {
            views.cardLabel.isVisible = true
            views.cardTitle.text = getString(R.string.vehicle_cutoff, Formatters.cutoff(cutoff))
            val price = lastGasolinePrice
            val limit = price?.let { FuelComparator.maxEthanolPrice(car, it) }
            views.cardText.isVisible = price != null && limit != null
            if (price != null && limit != null) {
                views.cardText.text =
                    getString(R.string.vehicle_cutoff_price, Formatters.price(price), Formatters.price(limit))
            }
        }
    }

    private val lastGasolinePrice by lazy {
        val prices = LastReadingStore.from(requireContext()).get()?.prices
        prices?.get(Fuel.REGULAR) ?: prices?.get(Fuel.PREMIUM)
    }

    private fun choose(index: Int) {
        val usage = UsageProfile.entries[index]
        if (form.draft.wouldOverwrite(usage)) {
            // A escolha só vale com a resposta.
            render()
            form.askUsage(usage)
        } else {
            form.update { it.applyUsage(usage) }
            render()
        }
    }

    private fun proceed() {
        val views = binding ?: return
        val draft = form.draft
        views.ethanolField.error = consumptionMessageEthanol(draft.ethanol)
        views.gasolineField.error = consumptionMessageGasoline(draft.gasoline)
        views.tankField.error = tankMessage(draft.tank)
        // Escondidos, os campos de estrada não são gravados nem podem barrar.
        val road = draft.asksRoad(form.original)
        views.roadEthanolField.error = if (road) roadMessageEthanol(draft.roadEthanol) else null
        views.roadGasolineField.error = if (road) roadMessageGasoline(draft.roadGasoline) else null
        val invalid = listOf(
            views.ethanolField, views.gasolineField, views.roadEthanolField, views.roadGasolineField, views.tankField
        ).firstOrNull { it.error != null }
        when {
            invalid != null -> pointTo(invalid, views.root)
            draft.only == FormStep.CONSUMPTION -> form.requestSave()
            else -> form.goTo(draft.copy(step = FormStep.APPEARANCE))
        }
    }

    /** Valida ao sair do campo; depois do primeiro erro, a cada tecla, até ficar certo. */
    private fun watch(field: FieldView, message: (String) -> String?, store: (String) -> Unit) {
        field.editText.doAfterTextChanged {
            store(field.text)
            if (field.error != null) field.error = message(field.text)
            binding?.let {
                renderRatio(it)
                renderRoad(it)
            }
        }
        field.onFocusLost = { if (field.text.isNotBlank()) field.error = message(field.text) }
    }

    private fun consumptionMessageEthanol(text: String) =
        consumptionMessage(text, R.string.vehicle_missing_ethanol)

    private fun consumptionMessageGasoline(text: String) =
        consumptionMessage(text, R.string.vehicle_missing_gasoline)

    private fun roadMessageEthanol(text: String) =
        consumptionMessage(text, R.string.vehicle_missing_ethanol, form.draft.roadIssue(text))

    private fun roadMessageGasoline(text: String) =
        consumptionMessage(text, R.string.vehicle_missing_gasoline, form.draft.roadIssue(text))

    private fun consumptionMessage(
        text: String,
        missing: Int,
        issue: FieldIssue? = consumptionIssue(text)
    ): String? = when (issue) {
        FieldIssue.MISSING -> getString(missing)
        FieldIssue.OUT_OF_RANGE -> getString(
            R.string.vehicle_error_consumption,
            NumberInput.CONSUMPTION_RANGE.start.toInt(),
            NumberInput.CONSUMPTION_RANGE.endInclusive.toInt()
        )
        null -> null
    }

    private fun tankMessage(text: String): String? = tankIssue(text)?.let {
        val range = NumberInput.TANK_RANGE
        resources.getQuantityString(R.plurals.vehicle_error_tank, range.last, range.first, range.last)
    }

    /** O limite nunca corta um valor já salvo que seja mais comprido. */
    private fun limit(field: FieldView, saved: String, length: Int) {
        field.editText.filters = arrayOf(InputFilter.LengthFilter(maxOf(length, saved.length)))
    }

    private fun openKeyboard(field: FieldView) {
        field.editText.requestFocus()
        field.editText.post {
            requireContext().getSystemService<InputMethodManager>()
                ?.showSoftInput(field.editText, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private companion object {
        const val CONSUMPTION_LENGTH = 5
        const val TANK_LENGTH = 3
        const val NO_SELECTION = -1
    }
}
