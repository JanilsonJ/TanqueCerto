package com.tanquecerto.app.ui.expenses

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.ExpensesRowBinding
import com.tanquecerto.app.databinding.FragmentExpensesBinding
import com.tanquecerto.app.databinding.ViewValueLineBinding
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.UndoNotice
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.main.HeaderMenu
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import com.tanquecerto.app.ui.trip.TripActivity
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Gastos: o resumo e os abastecimentos de um mês, o consumo real e as contas de viagem e de mês. */
class ExpensesFragment : Fragment(), TabScreen {
    private var binding: FragmentExpensesBinding? = null
    private var skeleton: SkeletonController? = null
    private var scrollMemory: ScrollMemory? = null
    private lateinit var undo: UndoNotice<Refuel>
    private val subscriptions = mutableListOf<Subscription>()
    private var loading: Subscription? = null

    private val vehicles by lazy { VehicleStore.from(requireContext()) }
    private val readings by lazy { LastReadingStore.from(requireContext()) }
    private val history by lazy { HistoryRepository.from(requireContext()) }

    /** Nulo até a primeira leitura dar certo. */
    private var refuels: List<Refuel>? = null
    private var renderedState: ExpensesState? = null
    private var renderedTools: ExpensesTools? = null

    private var carId: String? = null
    private var month: YearMonth? = null

    /** Dois toques rápidos abririam dois formulários. */
    private var openingForm = false
    private val refuelForm = registerForActivityResult(RefuelActivity.Contract(), ::onFormClosed)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undo = UndoNotice(savedInstanceState, KEY_UNDO, Refuel::class.java)
        carId = savedInstanceState?.getString(KEY_CAR)
        month = savedInstanceState?.getString(KEY_MONTH)?.let(YearMonth::parse)
        childFragmentManager.setFragmentResultListener(SHEET_CAR, this) { _, result ->
            carId = CarChoiceSheet.chosenId(result)
            refresh()
        }
        childFragmentManager.setFragmentResultListener(UseConsumptionSheet.RESULT_UPDATED, this) { _, result ->
            announce(getString(R.string.consumption_updated, UseConsumptionSheet.carName(result)))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentExpensesBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        view.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        views.expensesScroll.applyTabInsets(top = false)
        skeleton = SkeletonController(
            views.expensesSkeleton, views.expensesContent, views.expensesError, getString(R.string.expenses_loading)
        )
        listOf(views.listTitle, views.consumptionTitle, views.toolsTitle)
            .forEach { ViewCompat.setAccessibilityHeading(it, true) }
        ViewCompat.setAccessibilityHeading(views.summary.month, true)
        ViewCompat.setScreenReaderFocusable(views.summary.total, true)
        setUpActions(views)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        scrollMemory =
            ScrollMemory(requireNotNull(binding).expensesScroll, savedInstanceState, waitForContent = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scrollMemory?.save(outState)
        undo.save(outState)
        outState.putString(KEY_CAR, carId)
        outState.putString(KEY_MONTH, month?.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += history.observeRefuels(::load)
        subscriptions += vehicles.observe(::refresh)
        subscriptions += readings.observe(::refresh)
        load()
        refresh()
        // Só aqui a view já está na janela, onde o aviso se prende.
        undo.restore(requireView(), tabBar(), ::deletedText, ::restoreRefuel)
    }

    override fun onResume() {
        super.onResume()
        openingForm = false
        // O mês pode ter virado.
        refresh()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroyView() {
        loading?.cancel()
        loading = null
        skeleton?.cancel()
        skeleton = null
        binding = null
        scrollMemory = null
        refuels = null
        renderedState = null
        renderedTools = null
        super.onDestroyView()
    }

    override fun scrollToTop() {
        binding?.expensesScroll?.smoothScrollTo(0, 0)
    }

    private fun setUpActions(views: FragmentExpensesBinding) {
        views.header.setOnActionClickListener { HeaderMenu.show(childFragmentManager) }
        views.expensesError.setOnActionClickListener(::load)
        views.addRefuel.setOnClickListener { openForm(RefuelActivity.newIntent(requireContext())) }
        views.carFilter.setOnClickListener { chooseCar() }
        views.tripRow.setOnClickListener { startActivity(TripActivity.intent(requireContext())) }
        views.monthlyRow.setOnClickListener { MonthlySheet.show(childFragmentManager) }
    }

    private fun openForm(intent: Intent) {
        if (openingForm) return
        openingForm = true
        refuelForm.launch(intent)
    }

    private fun onFormClosed(outcome: RefuelOutcome?) {
        when (outcome) {
            null -> Unit
            is RefuelOutcome.Saved -> {
                // O registro pode ser de outro mês ou carro: a tela vai até ele.
                month = YearMonth.from(Instant.ofEpochMilli(outcome.refuel.atMillis).atZone(ZoneId.systemDefault()))
                if (carId != outcome.refuel.vehicleId) carId = null
                refresh()
                announce(getString(if (outcome.isNew) R.string.expenses_saved else R.string.expenses_updated))
            }
            is RefuelOutcome.Deleted ->
                undo.announce(requireView(), tabBar(), outcome.refuel, ::deletedText, ::restoreRefuel)
        }
    }

    private fun deletedText(@Suppress("UNUSED_PARAMETER") refuel: Refuel) = getString(R.string.expenses_deleted)

    private fun restoreRefuel(refuel: Refuel) {
        // Sem guardar o pedido: gravar termina mesmo que a tela saia, e a lista observa o histórico.
        history.saveRefuel(refuel) { result ->
            when (result) {
                is HistoryResult.Success -> Unit
                is HistoryResult.Failure -> if (view != null) announce(getString(R.string.expenses_undo_failed))
            }
        }
    }

    private fun announce(message: String) {
        AppSnackbar.show(view ?: return, message, tabBar())
    }

    private fun tabBar(): View = requireActivity().findViewById(R.id.tabBar)

    private fun chooseCar() {
        val filter = (renderedState as? ExpensesState.Month)?.filter ?: return
        CarChoiceSheet.show(
            childFragmentManager,
            SHEET_CAR,
            title = getString(R.string.expenses_filter_title),
            options = listOf(CarOption(null, getString(R.string.expenses_all_cars))) +
                filter.cars.map { CarOption(it.id, nameOf(it)) },
            selectedId = filter.selectedId
        )
    }

    private fun nameOf(car: FilterCar): String = car.name ?: getString(R.string.expenses_gone_car)

    private fun load() {
        if (refuels == null) skeleton?.showLoading()
        loading?.cancel()
        loading = history.loadRefuels(vehicleId = null) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    val first = refuels == null
                    refuels = result.value
                    refresh()
                    if (first) {
                        skeleton?.showContent()
                        scrollMemory?.contentReady()
                    }
                }
                // Uma recarga que falha mantém a lista que já está na tela.
                is HistoryResult.Failure -> if (refuels == null) skeleton?.showError()
            }
        }
    }

    // Pintura

    private fun refresh() {
        val views = binding ?: return
        renderTools(views)
        val state = expensesState(
            ExpensesInput(
                refuels = refuels ?: return,
                cars = vehicles.getVehicles(),
                carId = carId,
                month = month,
                nowMillis = System.currentTimeMillis(),
                zone = ZoneId.systemDefault()
            )
        )
        // Sem mudança, nada é reescrito: o foco do leitor de tela fica onde está.
        if (state == renderedState) return
        renderedState = state
        render(views, state)
    }

    private fun renderTools(views: FragmentExpensesBinding) {
        val tools = expensesTools(vehicles.getSelectedVehicle(), readings.get())
        if (tools == renderedTools) return
        renderedTools = tools
        views.tools.isVisible = tools.trip || tools.monthly
        views.tripRow.isVisible = tools.trip
        views.monthlyRow.isVisible = tools.monthly
    }

    private fun render(views: FragmentExpensesBinding, state: ExpensesState) {
        views.emptyExpenses.isVisible = state is ExpensesState.Empty
        views.monthArea.isVisible = state is ExpensesState.Month
        when (state) {
            is ExpensesState.Empty -> renderEmpty(views, state.hasCar)
            is ExpensesState.Month -> {
                renderFilter(views, state.filter)
                renderNavigation(views, state)
                renderSummary(views, state)
                renderRefuels(views, state)
                renderConsumptions(views, state)
            }
        }
    }

    private fun renderEmpty(views: FragmentExpensesBinding, hasCar: Boolean) {
        val empty = views.emptyExpenses
        if (hasCar) {
            empty.setContent(getString(R.string.expenses_empty_title), getString(R.string.expenses_empty_text))
            empty.setAction(getString(R.string.expenses_add)) { openForm(RefuelActivity.newIntent(requireContext())) }
        } else {
            empty.setContent(getString(R.string.expenses_empty_title), getString(R.string.expenses_empty_no_car))
            empty.setAction(getString(R.string.garage_empty_add)) {
                startActivity(VehicleFormActivity.intent(requireContext()))
            }
        }
    }

    private fun renderFilter(views: FragmentExpensesBinding, filter: CarFilter?) {
        views.carFilterCard.isVisible = filter != null
        if (filter == null) return
        views.carFilter.value = filter.cars.firstOrNull { it.id == filter.selectedId }?.let(::nameOf)
            ?: getString(R.string.expenses_all_cars)
    }

    private fun renderNavigation(views: FragmentExpensesBinding, state: ExpensesState.Month) {
        views.summary.month.text = Formatters.month(state.summary.month).replaceFirstChar(Char::uppercase)
        setUpMonthButton(views.summary.olderMonth, state.older)
        setUpMonthButton(views.summary.newerMonth, state.newer)
    }

    /** Sem mês para onde ir, o botão some, mas o lugar fica: o título não muda de posição. */
    private fun setUpMonthButton(button: ImageButton, target: YearMonth?) {
        button.isInvisible = target == null
        if (target == null) return
        button.contentDescription = getString(R.string.expenses_see_month, Formatters.month(target))
        button.setOnClickListener {
            month = target
            refresh()
        }
    }

    private fun renderSummary(views: FragmentExpensesBinding, state: ExpensesState.Month) {
        views.summary.netTotal.text = Formatters.cents(state.summary.netCents)
        views.summary.change.text = requireContext().changeText(state.summary, state.isCurrent)
        views.summary.summaryLines.removeAllViews()
        requireContext().summaryLines(state).forEach { (label, value) ->
            val line = ViewValueLineBinding.inflate(layoutInflater, views.summary.summaryLines, true)
            line.lineLabel.text = label
            line.lineValue.text = value
        }
        val note = requireContext().savingsNote(state.savings)
        views.summary.savingsNote.isVisible = note != null
        views.summary.savingsNote.text = note
    }

    private fun renderRefuels(views: FragmentExpensesBinding, state: ExpensesState.Month) {
        val refuels = state.summary.refuels
        views.listTitle.text =
            resources.getQuantityString(R.plurals.expenses_refuels, refuels.size, refuels.size)
        // Com um carro filtrado, repetir o nome dele em cada linha não informa nada.
        val names = state.filter?.takeIf { it.selectedId == null }?.cars.orEmpty().associate { it.id to nameOf(it) }
        views.refuels.removeAllViews()
        refuels.forEach { refuel ->
            val row = ExpensesRowBinding.inflate(layoutInflater, views.refuels, true)
            bindRefuel(row, refuel, names[refuel.vehicleId])
        }
    }

    private fun bindRefuel(row: ExpensesRowBinding, refuel: Refuel, carName: String?) {
        val name = getString(refuel.fuel.fullName)
        val details = requireContext().refuelDetails(refuel, carName, ZoneId.systemDefault())
        val total = Formatters.cents(refuel.netCents)
        val note = getString(R.string.expenses_row_cashback).takeIf { refuel.cashback != null }
        row.show(
            fuel = refuel.fuel,
            name = name,
            details = details.joinToString(getString(R.string.expenses_separator)),
            value = total,
            note = note,
            spoken = (listOf(name, total) + listOfNotNull(note) + details).joinToString(", ")
        )
        row.root.setOnClickListener { openForm(RefuelActivity.editIntent(requireContext(), refuel)) }
        ViewCompat.replaceAccessibilityAction(
            row.root, AccessibilityActionCompat.ACTION_CLICK, getString(R.string.expenses_edit_action), null
        )
    }

    private fun renderConsumptions(views: FragmentExpensesBinding, state: ExpensesState.Month) {
        views.consumptionArea.isVisible = state.consumptions.isNotEmpty()
        val cards = ConsumptionCards(views.consumptions, childFragmentManager)
        cards.show(state.consumptions, showNames = state.filter != null && state.filter.selectedId == null)
    }

    private companion object {
        const val KEY_CAR = "car"
        const val KEY_MONTH = "month"
        const val KEY_UNDO = "undoRefuel"
        const val SHEET_CAR = "expenses_car"
    }
}
