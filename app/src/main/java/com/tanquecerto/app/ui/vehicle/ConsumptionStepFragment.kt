package com.tanquecerto.app.ui.vehicle

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.VehicleStepConsumptionBinding
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.ConsumptionCheck
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleKind
import com.tanquecerto.app.domain.history.GasolineReminder
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.consumptionRangeError
import com.tanquecerto.app.ui.common.nameRes

/** Passo 2: motor, tipo de uso, consumos, tanque e lembrete. Só aparecem os campos dos combustíveis do motor. */
class ConsumptionStepFragment : StepFragment() {
    private var binding: VehicleStepConsumptionBinding? = null

    /** Os do veículo em edição; `null` até chegarem, ou para um veículo novo. */
    private var refuels: List<Refuel>? = null
    private var refuelsRequest: Subscription? = null

    /** Os motores que o seletor mostra agora: a moto tem menos. */
    private var shownEngines: List<EngineType> = emptyList()

    /** Os dois campos de um tipo de combustível: o consumo de sempre e o da estrada. */
    private class TypeFields(val type: FuelType, val consumption: FieldView, val road: FieldView)

    private fun VehicleStepConsumptionBinding.typeFields(): List<TypeFields> = listOf(
        TypeFields(FuelType.ETHANOL, ethanolField, roadEthanolField),
        TypeFields(FuelType.GASOLINE, gasolineField, roadGasolineField),
        TypeFields(FuelType.DIESEL, dieselField, roadDieselField)
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        VehicleStepConsumptionBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val saved = form.original ?: return
        refuelsRequest = HistoryRepository.from(requireContext()).loadRefuels(saved.id) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    refuels = result.value
                    binding?.let(::renderReminder)
                }
                // Já foi registrada; a contagem só deixa de aparecer.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    override fun onDestroyView() {
        refuelsRequest?.cancel()
        binding = null
        super.onDestroyView()
    }

    override fun bind() {
        val views = requireNotNull(binding)
        val draft = form.draft
        listOf(views.kindLabel, views.engineLabel, views.usageLabel).forEach { ViewCompat.setAccessibilityHeading(it, true) }
        ViewCompat.setAccessibilityHeading(views.cardTitle, true)
        shownEngines = emptyList()
        views.kind.setOptions(VehicleKind.entries.map { getString(it.nameRes) })
        views.kind.onSelectionChange = { index -> change { it.withKind(VehicleKind.entries[index]) } }
        views.engine.onSelectionChange = { index -> change { it.copy(engine = shownEngines[index]) } }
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
        watch(views.tankField, ::tankMessage) { text -> form.update { it.copy(tank = text) } }
        fill(views.reminderField, draft.reminderInterval, REMINDER_LENGTH)
        watch(views.reminderField, ::reminderMessage) { text -> form.update { it.copy(reminderText = text) } }
        views.reminderRow.onCheckedChange = { on ->
            form.update { it.copy(remindsGasoline = on) }
            render()
        }
        listOf(views.tankField, views.reminderField).forEach { field ->
            field.editText.setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE) proceed()
                action == EditorInfo.IME_ACTION_DONE
            }
        }
        views.usage.onSelectionChange = ::choose
        views.footer.primaryButton.setText(
            if (draft.only == null) R.string.vehicle_continue else R.string.vehicle_save
        )
        views.footer.primaryButton.setOnClickListener { proceed() }
    }

    override fun render() {
        val views = binding ?: return
        val draft = form.draft
        renderEngine(views)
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
        val tank = draft.body.kind.defaultTankLiters
        views.tankField.editText.hint = tank.toString()
        views.tankHint.text = getString(
            if (typed) R.string.vehicle_tank_hint else R.string.vehicle_tank_hint_inmetro,
            tank
        )
        renderReminder(views)
        views.footer.saveError.isVisible = form.saveFailed
        renderRatio(views)
        renderRoad(views)
    }

    /** O tipo e o motor de quem informa à mão; a tabela já diz os dela. */
    private fun renderEngine(views: VehicleStepConsumptionBinding) {
        val draft = form.draft
        views.kindLabel.isVisible = draft.choosesKind
        views.kind.isVisible = draft.choosesKind
        views.kind.selectedIndex = draft.body.kind.ordinal
        val choosesEngine = draft.isTyped(form.original)
        views.engineLabel.isVisible = choosesEngine
        views.engine.isVisible = choosesEngine
        val engines = draft.body.kind.engines
        if (engines != shownEngines) {
            shownEngines = engines
            views.engine.setOptions(engines.map { getString(it.nameRes) })
        }
        views.engine.selectedIndex = engines.indexOf(draft.engine)
        views.engineLeavesOut.isVisible = draft.leavesConsumptionOut
    }

    private fun renderReminder(views: VehicleStepConsumptionBinding) {
        val draft = form.draft
        val offered = draft.engine == EngineType.FLEX
        val on = offered && draft.remindsGasoline
        views.reminderSection.isVisible = offered
        views.reminderRow.isChecked = draft.remindsGasoline
        views.reminderField.isVisible = on
        val count = refuels.takeIf { on }?.let(::reminderCountText)
        views.reminderCount.isVisible = count != null
        views.reminderCount.text = count
        views.tankField.editText.imeOptions = if (on) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
    }

    /** Os km contados não dependem do intervalo, que pode estar pela metade no campo. */
    private fun reminderCountText(refuels: List<Refuel>): String =
        when (val reminder = GasolineReminder.of(refuels, GasolineReminder.DEFAULT_INTERVAL_KM)) {
            is GasolineReminder.Known ->
                getString(R.string.reminder_count, Formatters.distance(reminder.kmSince.toDouble()))
            is GasolineReminder.Unknown -> getString(
                when (reminder.reason) {
                    GasolineReminder.Reason.NO_FULL_GASOLINE_TANK -> R.string.reminder_no_tank
                    GasolineReminder.Reason.GASOLINE_WITHOUT_ODOMETER -> R.string.reminder_no_odometer
                    GasolineReminder.Reason.ODOMETER_NOT_GROWING -> R.string.reminder_odometer_order
                }
            )
        }

    /** Outro tipo ou motor: os erros à mostra eram das faixas e dos campos de antes. */
    private fun change(edit: (VehicleDraft) -> VehicleDraft) {
        val views = binding ?: return
        form.update(edit)
        views.typeFields().forEach {
            it.consumption.error = null
            it.road.error = null
        }
        views.tankField.error = null
        render()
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
        prices?.referenceGasoline?.let(prices::get)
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
        val reminds = draft.engine == EngineType.FLEX && draft.remindsGasoline
        views.reminderField.error = if (reminds) reminderMessage(draft.reminderInterval) else null
        val invalid = (used.map { it.consumption } + used.map { it.road } + views.tankField + views.reminderField)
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

    private fun reminderMessage(text: String): String? = when (reminderIssue(text)) {
        FieldIssue.MISSING -> getString(R.string.vehicle_missing_reminder)
        FieldIssue.OUT_OF_RANGE -> {
            val range = GasolineReminder.INTERVAL_RANGE_KM
            getString(
                R.string.vehicle_error_reminder,
                Formatters.distance(range.first.toDouble()),
                Formatters.distance(range.last.toDouble())
            )
        }
        null -> null
    }

    /** O limite nunca corta um valor já salvo que seja mais comprido. */
    private fun fill(field: FieldView, saved: String, length: Int) {
        field.editText.filters = arrayOf(InputFilter.LengthFilter(maxOf(length, saved.length)))
        field.text = saved
    }

    private companion object {
        const val CONSUMPTION_LENGTH = 5
        const val TANK_LENGTH = 3
        const val REMINDER_LENGTH = 5
        const val NO_SELECTION = -1
    }
}
