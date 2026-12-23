package com.tanquecerto.app.ui.expenses

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContract
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.tanquecerto.app.R
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.ActivityRefuelBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.AmountKind
import com.tanquecerto.app.domain.history.OdometerCheck
import com.tanquecerto.app.domain.history.OdometerInput
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.RefuelInput
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.shortName
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.vehicle.VehicleChoiceSheet
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/**
 * Registro e edição de um abastecimento. Abrir por [newIntent] ou [editIntent]; quem quer saber como
 * terminou usa [Contract].
 */
class RefuelActivity : AppCompatActivity() {
    private lateinit var binding: ActivityRefuelBinding
    private val vehicles by lazy { VehicleStore.from(this) }
    private val history by lazy { HistoryRepository.from(this) }
    private val zone: ZoneId = ZoneId.systemDefault()

    /** O registro em edição; nulo em um novo. */
    private var original: Refuel? = null

    /** Como o formulário abriu, para saber se há o que perder ao sair. */
    private lateinit var initial: RefuelDraft
    private lateinit var draft: RefuelDraft

    /** Os campos que a pessoa já deixou ou tentou enviar: só eles mostram erro. */
    private var checked = emptySet<RefuelField>()
    private var saving = false
    private var saveFailed = false
    private var saveRequest: Subscription? = null

    private var car: Vehicle? = null
    private var shownFuels: List<Fuel> = emptyList()

    /** Os outros registros do carro, para conferir o hodômetro; vazio até chegarem. */
    private var otherRefuels: List<Refuel> = emptyList()
    private var otherRefuelsOf: String? = null
    private var otherRefuelsRequest: Subscription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        original = intent.serializable(EXTRA_REFUEL, Refuel::class.java)
        restoreState(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityRefuelBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.refuelRoot.applySystemInsets(drawUnderBars = false)
        if (resources.getBoolean(R.bool.widget_compact)) hideFooterWithKeyboard()
        val title = getString(if (original == null) R.string.refuel_new_title else R.string.refuel_edit_title)
        setTitle(title)
        binding.refuelHeader.title = title
        binding.refuelHeader.setOnBackClickListener(::leave)
        onBackPressedDispatcher.addCallback(this) { leave() }
        setUpActions()
        listenToSheets()
    }

    /** Em tela baixa, teclado e rodapé juntos não deixariam o campo aparecer. */
    private fun hideFooterWithKeyboard() =
        ViewCompat.setOnApplyWindowInsetsListener(binding.refuelFooter) { footer, insets ->
            footer.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())
            insets
        }

    private fun restoreState(state: Bundle?) {
        val opened = state?.let { BundleCompat.getSerializable(it, KEY_INITIAL, RefuelDraft::class.java) }
        initial = opened ?: original?.let(::editRefuelDraft) ?: newRefuelDraft(
            id = UUID.randomUUID().toString(),
            prefill = intent.serializable(EXTRA_PREFILL, RefuelPrefill::class.java) ?: RefuelPrefill(),
            cars = vehicles.getVehicles(),
            inUse = vehicles.getSelectedVehicle(),
            nowMillis = System.currentTimeMillis()
        )
        draft = state?.let { BundleCompat.getSerializable(it, KEY_DRAFT, RefuelDraft::class.java) } ?: initial
        checked = state?.getStringArrayList(KEY_CHECKED).orEmpty().map(RefuelField::valueOf).toSet()
        saving = state?.getBoolean(KEY_SAVING) == true
        saveFailed = state?.getBoolean(KEY_SAVE_FAILED) == true
    }

    // Os campos só recebem o texto salvo depois do onCreate: só então se ouve a digitação.
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        render()
        setUpFields()
        // A tela foi recriada antes da resposta. O id é o mesmo: gravar de novo não duplica.
        if (saving) resumeSaving()
        if (savedInstanceState == null && original == null) focusFirstMissing()
    }

    private fun resumeSaving() {
        val refuel = check().refuel
        if (refuel != null) {
            save(refuel)
        } else {
            // O carro foi excluído nesse meio-tempo: o formulário volta a mostrar o que falta.
            saving = false
            render()
        }
    }

    override fun onStart() {
        super.onStart()
        // O carro pode ter sido cadastrado, corrigido ou excluído com esta tela em segundo plano.
        val current = vehicles.getVehicles().firstOrNull { it.id == draft.vehicleId }
        val adopted = current ?: vehicles.getSelectedVehicle().takeIf { original == null }
        val untouched = draft == initial
        car = adopted
        if (adopted != null) draft = draft.withCar(adopted, original)
        // O que o app ajustou sozinho não é alteração da pessoa.
        if (untouched) initial = draft
        loadOtherRefuels()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putSerializable(KEY_INITIAL, initial)
        outState.putSerializable(KEY_DRAFT, draft)
        outState.putStringArrayList(KEY_CHECKED, ArrayList(checked.map { it.name }))
        outState.putBoolean(KEY_SAVING, saving)
        outState.putBoolean(KEY_SAVE_FAILED, saveFailed)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        saveRequest?.cancel()
        otherRefuelsRequest?.cancel()
        super.onDestroy()
    }

    // Ações

    private fun setUpActions() {
        binding.refuelCar.setOnClickListener { chooseCar() }
        binding.refuelFuel.onSelectionChange = { index -> edit { it.withFuel(shownFuels[index]) } }
        binding.refuelAmountKind.setOptions(AMOUNT_KINDS.map { getString(it.label) })
        binding.refuelAmountKind.onSelectionChange = { index -> edit { it.copy(amountKind = AMOUNT_KINDS[index]) } }
        binding.refuelFullTank.onCheckedChange = { full -> edit { it.copy(fullTank = full) } }
        binding.refuelMissed.onCheckedChange = { missed -> edit { it.copy(missedPrevious = missed) } }
        binding.refuelDate.setOnClickListener { pickDate() }
        binding.refuelTime.setOnClickListener { pickTime() }
        binding.refuelSave.setOnClickListener { submit() }
        binding.refuelDelete.isVisible = original != null
        binding.refuelDelete.setOnClickListener { RefuelDeleteSheet.show(supportFragmentManager, requireNotNull(original)) }
        ViewCompat.setAccessibilityHeading(binding.refuelOptional, true)
    }

    private fun setUpFields() {
        watch(binding.refuelPrice, RefuelField.PRICE) { draft, text -> draft.copy(price = text) }
        watch(binding.refuelAmount, RefuelField.AMOUNT) { draft, text -> draft.copy(amount = text) }
        watch(binding.refuelOdometer, RefuelField.ODOMETER) { draft, text -> draft.copy(odometer = text) }
        watch(binding.refuelCashback, RefuelField.CASHBACK) { draft, text -> draft.copy(cashback = text) }
        watch(binding.refuelOtherPrice, RefuelField.OTHER_PRICE) { draft, text ->
            val asked = check().other as? OtherPriceField.Asks
            if (asked == null) draft else draft.withOtherPrice(asked.fuel.type, text)
        }
        binding.refuelCashback.editText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) submit()
            action == EditorInfo.IME_ACTION_DONE
        }
    }

    private fun watch(view: FieldView, field: RefuelField, store: (RefuelDraft, String) -> RefuelDraft) {
        view.editText.doAfterTextChanged { edit { store(it, view.text) } }
        view.onFocusLost = {
            // Vazio é só quem ainda não preencheu: isso se cobra ao salvar.
            if (view.text.isNotBlank()) markChecked(field)
        }
    }

    private fun edit(change: (RefuelDraft) -> RefuelDraft) {
        val changed = change(draft)
        // Escrever no campo pelo código devolve o mesmo rascunho: nada a pintar.
        if (changed == draft) return
        draft = changed
        render()
    }

    private fun markChecked(field: RefuelField) {
        checked = checked + field
        render()
    }

    private fun check() = checkRefuel(draft, car, original, System.currentTimeMillis())

    private fun submit() {
        // O teclado também envia, sem passar pelo botão ocupado.
        if (saving) return
        checked = RefuelField.entries.toSet()
        val check = check()
        render()
        val refuel = check.refuel
        if (refuel == null) pointTo(check.problems.keys.minBy { it.ordinal }) else save(refuel)
    }

    private fun save(refuel: Refuel) {
        saving = true
        saveFailed = false
        renderSaving()
        saveRequest = history.saveRefuel(refuel) { result ->
            saving = false
            when (result) {
                is HistoryResult.Success -> {
                    // Aberto pelo widget, ninguém recebe o resultado, e a tela seguinte é a do app do posto.
                    if (callingActivity == null) {
                        Toast.makeText(applicationContext, R.string.expenses_saved, Toast.LENGTH_SHORT).show()
                    }
                    finishWith(RefuelOutcome.Saved(refuel, isNew = original == null))
                }
                is HistoryResult.Failure -> {
                    saveFailed = true
                    renderSaving()
                }
            }
        }
    }

    private fun finishWith(outcome: RefuelOutcome) {
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_OUTCOME, outcome))
        finish()
    }

    private fun leave() {
        // A resposta fecha a tela ou mostra a falha: sair agora esconderia o que aconteceu.
        if (saving) return
        if (draft == initial) {
            finish()
            return
        }
        VehicleChoiceSheet.show(
            supportFragmentManager,
            SHEET_DISCARD,
            title = getString(if (original == null) R.string.refuel_discard_title else R.string.refuel_discard_edit_title),
            message = getString(R.string.refuel_discard_text),
            primary = getString(R.string.refuel_keep_editing),
            secondary = getString(R.string.refuel_discard)
        )
    }

    /** Leva ao campo com erro e avisa pelo tato; o leitor de tela lê a mensagem. */
    private fun pointTo(field: RefuelField) {
        ViewCompat.performHapticFeedback(binding.root, HapticFeedbackConstantsCompat.REJECT)
        val view = viewOf(field)
        if (view is FieldView) view.editText.requestFocus()
        view.post { view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height)) }
    }

    /** Onde o erro aparece. Sem caixa de texto, a própria mensagem é o que precisa ficar visível. */
    private fun viewOf(field: RefuelField): View = when (field) {
        RefuelField.CAR -> binding.refuelCarError
        RefuelField.FUEL -> binding.refuelFuelError
        RefuelField.PRICE -> binding.refuelPrice
        RefuelField.AMOUNT -> binding.refuelAmount
        RefuelField.ODOMETER -> binding.refuelOdometer
        RefuelField.MOMENT -> binding.refuelMomentError
        RefuelField.OTHER_PRICE -> binding.refuelOtherPrice
        RefuelField.CASHBACK -> binding.refuelCashback
    }

    /** Com o combustível já escolhido por quem abriu, resta digitar: o teclado abre no que falta. */
    private fun focusFirstMissing() {
        if (draft.fuel == null) return
        val field = if (draft.price.isBlank()) binding.refuelPrice else binding.refuelAmount
        field.editText.requestFocus()
        field.post { WindowCompat.getInsetsController(window, field.editText).show(WindowInsetsCompat.Type.ime()) }
    }

    // Carro

    private fun chooseCar() {
        val cars = vehicles.getVehicles()
        if (cars.isEmpty()) {
            startActivity(VehicleFormActivity.intent(this))
        } else {
            CarChoiceSheet.show(
                supportFragmentManager,
                SHEET_CAR,
                title = getString(R.string.refuel_car_title),
                options = cars.map { CarOption(it.id, it.name) },
                selectedId = draft.vehicleId
            )
        }
    }

    private fun loadOtherRefuels() {
        val id = car?.id
        if (id == otherRefuelsOf) return
        otherRefuelsRequest?.cancel()
        otherRefuelsOf = id
        otherRefuels = emptyList()
        if (id == null) return
        otherRefuelsRequest = history.loadRefuels(id) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    otherRefuels = result.value.filterNot { it.id == draft.id }
                    render()
                }
                // Só o aviso do hodômetro depende disto, e ele não impede de salvar.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    // Data e hora

    private fun pickDate() {
        if (supportFragmentManager.findFragmentByTag(PICKER_DATE) != null) return
        val today = LocalDate.now(zone).toPickerMillis()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.refuel_date_title)
            .setPositiveButtonText(R.string.refuel_date_confirm)
            .setNegativeButtonText(R.string.refuel_picker_cancel)
            .setSelection(draft.moment(zone).toLocalDate().toPickerMillis())
            .setCalendarConstraints(
                CalendarConstraints.Builder()
                    .setEnd(today)
                    .setValidator(DateValidatorPointBackward.before(today))
                    .build()
            )
            .build()
        listen(picker)
        picker.show(supportFragmentManager, PICKER_DATE)
    }

    private fun pickTime() {
        if (supportFragmentManager.findFragmentByTag(PICKER_TIME) != null) return
        val moment = draft.moment(zone)
        val picker = MaterialTimePicker.Builder()
            .setTitleText(R.string.refuel_time_title)
            .setPositiveButtonText(R.string.refuel_time_confirm)
            .setNegativeButtonText(R.string.refuel_picker_cancel)
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(moment.hour)
            .setMinute(moment.minute)
            .build()
        listen(picker)
        picker.show(supportFragmentManager, PICKER_TIME)
    }

    private fun listen(picker: MaterialDatePicker<Long>) = picker.addOnPositiveButtonClickListener { millis ->
        edit { it.withDate(millis.fromPickerMillis(), zone) }
        markChecked(RefuelField.MOMENT)
    }

    private fun listen(picker: MaterialTimePicker) = picker.addOnPositiveButtonClickListener {
        edit { it.withTime(LocalTime.of(picker.hour, picker.minute), zone) }
        markChecked(RefuelField.MOMENT)
    }

    /** O seletor do Material representa um dia pela meia-noite em UTC, qualquer que seja o fuso. */
    private fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun Long.fromPickerMillis(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

    private fun listenToSheets() {
        val sheets = supportFragmentManager
        sheets.setFragmentResultListener(SHEET_DISCARD, this) { _, result ->
            if (!VehicleChoiceSheet.choseFirst(result)) finish()
        }
        sheets.setFragmentResultListener(SHEET_CAR, this) { _, result ->
            val chosen = vehicles.getVehicles().firstOrNull { it.id == CarChoiceSheet.chosenId(result) }
            if (chosen != null) {
                car = chosen
                loadOtherRefuels()
                edit { it.withCar(chosen, original) }
            }
        }
        sheets.setFragmentResultListener(RefuelDeleteSheet.RESULT_DELETED, this) { _, _ ->
            finishWith(RefuelOutcome.Deleted(requireNotNull(original)))
        }
        // Ao recriar a tela, o seletor aberto volta sem os ouvintes.
        @Suppress("UNCHECKED_CAST")
        (sheets.findFragmentByTag(PICKER_DATE) as? MaterialDatePicker<Long>)?.let(::listen)
        (sheets.findFragmentByTag(PICKER_TIME) as? MaterialTimePicker)?.let(::listen)
    }

    // Pintura

    private fun render() {
        val check = check()
        renderCar()
        renderFuels()
        write(binding.refuelPrice, draft.price)
        renderAmount(check)
        write(binding.refuelOdometer, draft.odometer)
        renderOdometerWarning()
        binding.refuelFullTank.isChecked = draft.fullTank
        binding.refuelMissed.isChecked = draft.missedPrevious
        renderMoment()
        renderOtherPrice(check.other)
        write(binding.refuelCashback, draft.cashback)
        renderErrors(check.problems.filterKeys { it in checked })
        renderSaving()
    }

    private fun write(view: FieldView, text: String) {
        if (view.text != text) view.text = text
    }

    private fun renderCar() {
        val current = car
        binding.refuelCar.title = current?.name ?: getString(R.string.refuel_no_car)
        binding.refuelCar.value = getString(if (current == null) R.string.refuel_choose_car else R.string.refuel_change_car)
    }

    private fun renderFuels() {
        val fuels = fuelOptions(draft, car, original)
        binding.refuelFuelLabel.isVisible = fuels.isNotEmpty()
        binding.refuelFuel.isVisible = fuels.isNotEmpty()
        // Recriar as opções a cada pintura tiraria o foco do leitor de tela.
        if (fuels != shownFuels && fuels.isNotEmpty()) {
            binding.refuelFuel.setOptions(fuels.map { getString(it.shortName) })
        }
        shownFuels = fuels
        binding.refuelFuel.selectedIndex = fuels.indexOf(draft.fuel)
    }

    private fun renderAmount(check: RefuelCheck) {
        binding.refuelAmountKind.selectedIndex = AMOUNT_KINDS.indexOf(draft.amountKind)
        val money = draft.amountKind == AmountKind.TOTAL
        binding.refuelAmount.label = getString(draft.amountKind.fieldLabel)
        binding.refuelAmount.prefix = if (money) getString(R.string.compare_price_prefix) else null
        binding.refuelAmount.suffix = if (money) null else getString(R.string.refuel_liters_suffix)
        write(binding.refuelAmount, draft.amount)
        val derived = check.amount?.let { derivedText(draft.amountKind, it, check.refuel) }
        binding.refuelDerived.isVisible = derived != null
        binding.refuelDerived.text = derived
    }

    private fun renderOdometerWarning() {
        val km = (RefuelInput.parseOdometer(draft.odometer) as? OdometerInput.Km)?.value
        val conflict = km?.let { OdometerCheck.conflict(it, draft.atMillis, otherRefuels) }
        binding.refuelOdometerWarning.isVisible = conflict != null
        binding.refuelOdometerWarning.text = conflict?.let { odometerConflictText(it, zone) }
    }

    private fun renderMoment() {
        val moment = draft.moment(zone)
        binding.refuelDate.value = if (moment.toLocalDate() == LocalDate.now(zone)) {
            getString(R.string.refuel_today)
        } else {
            fullDate(moment.toLocalDate())
        }
        binding.refuelTime.value = clockText(moment.toLocalTime())
    }

    private fun renderOtherPrice(field: OtherPriceField) {
        val asked = (field as? OtherPriceField.Asks)?.fuel
        binding.refuelOtherPrice.isVisible = asked != null
        binding.refuelOtherHint.isVisible = field != OtherPriceField.Hidden
        binding.refuelOtherHint.setText(
            if (asked == null) R.string.refuel_other_needs_consumption else R.string.refuel_other_hint
        )
        if (asked == null) return
        binding.refuelOtherPrice.label = otherPriceLabel(asked)
        write(binding.refuelOtherPrice, draft.otherPrices[asked.type].orEmpty())
    }

    private fun renderErrors(problems: Map<RefuelField, RefuelProblem>) = RefuelField.entries.forEach { field ->
        val message = problems[field]?.let(::problemText)
        when (field) {
            RefuelField.CAR -> showError(binding.refuelCarError, message)
            RefuelField.FUEL -> showError(binding.refuelFuelError, message)
            RefuelField.MOMENT -> showError(binding.refuelMomentError, message)
            RefuelField.PRICE, RefuelField.AMOUNT, RefuelField.ODOMETER, RefuelField.OTHER_PRICE,
            RefuelField.CASHBACK -> (viewOf(field) as FieldView).error = message
        }
    }

    private fun showError(view: TextView, message: String?) {
        view.isVisible = message != null
        view.text = message
    }

    private fun renderSaving() {
        binding.refuelSave.isBusy = saving
        binding.refuelSaveError.isVisible = saveFailed
    }

    /** Abre um formulário e devolve como terminou; nulo se a pessoa saiu sem salvar. */
    class Contract : ActivityResultContract<Intent, RefuelOutcome?>() {
        override fun createIntent(context: Context, input: Intent): Intent = input

        override fun parseResult(resultCode: Int, intent: Intent?): RefuelOutcome? =
            if (resultCode == Activity.RESULT_OK) intent?.serializable(EXTRA_OUTCOME, RefuelOutcome::class.java) else null
    }

    companion object {
        private const val EXTRA_PREFILL = "prefill"
        private const val EXTRA_REFUEL = "refuel"
        private const val EXTRA_OUTCOME = "outcome"
        private const val KEY_INITIAL = "initial"
        private const val KEY_DRAFT = "draft"
        private const val KEY_CHECKED = "checked"
        private const val KEY_SAVING = "saving"
        private const val KEY_SAVE_FAILED = "save_failed"
        private const val SHEET_DISCARD = "refuel_discard"
        private const val SHEET_CAR = "refuel_car"
        private const val PICKER_DATE = "refuel_date"
        private const val PICKER_TIME = "refuel_time"

        /** O valor vem antes: é o que está no comprovante e na memória de quem pagou. */
        private val AMOUNT_KINDS = listOf(AmountKind.TOTAL, AmountKind.LITERS)

        /** Um registro novo, com o que [prefill] souber já preenchido. */
        fun newIntent(context: Context, prefill: RefuelPrefill = RefuelPrefill()): Intent =
            Intent(context, RefuelActivity::class.java).putExtra(EXTRA_PREFILL, prefill)

        /** A edição de um registro salvo, que também pode ser excluído. */
        fun editIntent(context: Context, refuel: Refuel): Intent =
            Intent(context, RefuelActivity::class.java).putExtra(EXTRA_REFUEL, refuel)

        private fun <T : Serializable> Intent.serializable(key: String, type: Class<T>): T? =
            extras?.let { BundleCompat.getSerializable(it, key, type) }
    }
}
