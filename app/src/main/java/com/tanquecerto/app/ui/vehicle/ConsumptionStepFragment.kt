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
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.ConsumptionCheck
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.consumptionRangeError

/** Passo 2: tipo de uso, consumos e tanque. Só aparecem os campos dos combustíveis do motor. */
class ConsumptionStepFragment : StepFragment() {
    private var binding: VehicleStepConsumptionBinding? = null

    /** Os dois campos de um tipo de combustível: o consumo de sempre e o da estrada. */
    private class TypeFields(val type: FuelType, val consumption: FieldView, val road: FieldView)

    private fun VehicleStepConsumptionBinding.typeFields(): List<TypeFields> = listOf(
        TypeFields(FuelType.ETHANOL, ethanolField, roadEthanolField),
        TypeFields(FuelType.GASOLINE, gasolineField, roadGasolineField),
        TypeFields(FuelType.DIESEL, dieselField, roadDieselField)
    )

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
        views.typeFields().forEach { fields ->
            val type = fields.type
            fill(fields.consumption, draft.consumption[type].orEmpty(), CONSUMPTION_LENGTH)
            fill(fields.road, draft.roadConsumption[type].orEmpty(), CONSUMPTION_LENGTH)
            watch(fields.consumption, { consumptionMessage(type, it) }) { text ->
                form.update { it.withConsumption(type, text) }
            }
            watch(fields.road, { roadMessage(type, it) }) { text ->
                form.update { it.withRoadConsumption(type, text) }
            }
        }
        fill(views.tankField, draft.tank, TANK_LENGTH)
        views.tankField.editText.hint = draft.body.kind.defaultTankLiters.toString()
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
        val first = views.typeFields().first { it.type == draft.engine.fuelTypes.first() }
        if (draft.manual && first.consumption.text.isEmpty()) openKeyboard(first.consumption)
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
        views.typeFields().forEach { fields ->
            val used = fields.type in draft.engine.fuelTypes
            fields.consumption.isVisible = used
            fields.road.isVisible = used
            // Escrito pelo código ao trocar o uso.
            val text = draft.consumption[fields.type].orEmpty()
            if (fields.consumption.text != text) {
                fields.consumption.text = text
                fields.consumption.error = null
            }
        }
        val entry = draft.entry
        val fromTable = entry != null && draft.fill?.usage != null
        views.consumptionHint.isVisible = fromTable
        if (fromTable) {
            views.consumptionHint.text = getString(R.string.vehicle_inmetro_hint, entry.model, entry.year)
        }
        views.tankHint.text = getString(
            if (typed) R.string.vehicle_tank_hint else R.string.vehicle_tank_hint_inmetro,
            draft.body.kind.defaultTankLiters
        )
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
        val consumption = draft.typedConsumption
        val ethanol = consumption?.get(FuelType.ETHANOL)
        val gasoline = consumption?.get(FuelType.GASOLINE)
        views.ratioWarning.isVisible =
            ethanol != null && gasoline != null && ConsumptionCheck.isUnusual(ethanol, gasoline)

        // O mesmo tipo de uso que o salvamento vai gravar: é ele que diz se o consumo é da tabela.
        val usage = consumption?.let { draft.fill?.usageFor(it) }
        val car = Vehicle(draft.id, "", draft.engine, consumption ?: Consumption(), usage = usage)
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
        // Escondidos, os campos de estrada não são gravados nem podem barrar.
        val road = draft.asksRoad(form.original)
        val used = views.typeFields().filter { it.type in draft.engine.fuelTypes }
        used.forEach {
            it.consumption.error = consumptionMessage(it.type, it.consumption.text)
            it.road.error = if (road) roadMessage(it.type, it.road.text) else null
        }
        views.tankField.error = tankMessage(draft.tank)
        val invalid = (used.map { it.consumption } + used.map { it.road } + views.tankField)
            .firstOrNull { it.error != null }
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

    private fun consumptionMessage(type: FuelType, text: String): String? =
        issueMessage(type, consumptionIssue(text, form.draft.body.kind))

    private fun roadMessage(type: FuelType, text: String): String? = issueMessage(type, form.draft.roadIssue(text))

    private fun issueMessage(type: FuelType, issue: FieldIssue?): String? = when (issue) {
        FieldIssue.MISSING -> getString(
            when (type) {
                FuelType.ETHANOL -> R.string.vehicle_missing_ethanol
                FuelType.GASOLINE -> R.string.vehicle_missing_gasoline
                FuelType.DIESEL -> R.string.vehicle_missing_diesel
            }
        )
        FieldIssue.OUT_OF_RANGE -> requireContext().consumptionRangeError(form.draft.body.kind)
        null -> null
    }

    private fun tankMessage(text: String): String? = tankIssue(text, form.draft.body.kind)?.let {
        val range = form.draft.body.kind.tankRange
        resources.getQuantityString(R.plurals.vehicle_error_tank, range.last, range.first, range.last)
    }

    /** O limite nunca corta um valor já salvo que seja mais comprido. */
    private fun fill(field: FieldView, saved: String, length: Int) {
        field.editText.filters = arrayOf(InputFilter.LengthFilter(maxOf(length, saved.length)))
        field.text = saved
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
