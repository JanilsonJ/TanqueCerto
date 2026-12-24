package com.tanquecerto.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.FragmentHomeBinding
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.apps.AppsActivity
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.CarSwitchUndo
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.common.OpenOnce
import com.tanquecerto.app.ui.common.VehicleDrawable
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.expenses.RefuelOutcome
import com.tanquecerto.app.ui.history.PriceHistoryActivity
import com.tanquecerto.app.ui.main.HeaderMenu
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import com.tanquecerto.app.ui.result.ResultActivity
import com.tanquecerto.app.ui.screenshot.ScreenshotActivity
import com.tanquecerto.app.ui.settings.MonitoredApps
import com.tanquecerto.app.ui.settings.WidgetBlockedSheet
import com.tanquecerto.app.ui.settings.openOnboarding
import com.tanquecerto.app.ui.trip.TripActivity
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.util.concurrent.Executors

/** Início: o carro em uso, por onde comparar preços, os atalhos e o estado do widget. */
class HomeFragment : Fragment(), TabScreen {
    private var binding: FragmentHomeBinding? = null
    private var rendered: HomeState? = null
    private var scrollMemory: ScrollMemory? = null
    private lateinit var undo: CarSwitchUndo
    private val subscriptions = mutableListOf<Subscription>()

    private val vehicles by lazy { VehicleStore.from(requireContext()) }
    private val readings by lazy { LastReadingStore.from(requireContext()) }
    private val settings by lazy { SettingsStore.from(requireContext()) }
    private val history by lazy { HistoryRepository.from(requireContext()) }

    /** Os abastecimentos do veículo [refuelsOf], só com o lembrete dele ligado; nulo até chegarem. */
    private var refuels: List<Refuel>? = null
    private var refuelsOf: String? = null
    private var refuelsRequest: Subscription? = null

    /** Se há preço no histórico; falso até o banco responder. Guardado, a linha não pisca ao girar. */
    private var hasStoredPrices = false
    private var storedPricesRequest: Subscription? = null
    private var storedPricesChanges: Subscription? = null

    // Nomes de apps vêm do PackageManager, fora da thread principal; ficam para a próxima pintura.
    private val executor = Executors.newSingleThreadExecutor()
    private var widgetAppNames: List<String>? = null

    private val opening = OpenOnce()
    private val refuelForm = registerForActivityResult(RefuelActivity.Contract(), ::onRefuelClosed)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undo = CarSwitchUndo(savedInstanceState)
        hasStoredPrices = savedInstanceState?.getBoolean(KEY_STORED_PRICES) ?: false
        childFragmentManager.setFragmentResultListener(SwitchCarSheet.RESULT, this) { _, result ->
            announceSwitch(result)
        }
        childFragmentManager.setFragmentResultListener(CompareSheet.RESULT, this) { _, result ->
            val shortcut = HomeShortcut.from(result)
            if (shortcut == null) openScreen(ResultActivity.intent(requireContext())) else open(shortcut)
        }
        childFragmentManager.setFragmentResultListener(ShortcutNeedSheet.RESULT, this) { _, result ->
            resolve(ShortcutNeedSheet.need(result), ShortcutNeedSheet.shortcut(result))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentHomeBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        view.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        views.homeScroll.applyTabInsets(top = false)
        listOf(views.startTitle, views.estimateTitle, views.compareTitle, views.reminderTitle)
            .forEach { ViewCompat.setAccessibilityHeading(it, true) }
        views.startCar.setImageDrawable(VehicleDrawable(view.context, VehicleBody.HATCH, CarColor.GRAY))
        setUpCarSelector(views)
        setUpActions(views)
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        refresh()
        // Mesmo com outra tela na frente: ao voltar, a linha do histórico já está como deve ficar.
        storedPricesChanges = history.observePriceReadings(::loadStoredPrices)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        scrollMemory = ScrollMemory(requireNotNull(binding).homeScroll, savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scrollMemory?.save(outState)
        undo.save(outState)
        outState.putBoolean(KEY_STORED_PRICES, hasStoredPrices)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += vehicles.observe {
            loadRefuels()
            refresh()
        }
        subscriptions += settings.observe(::refresh)
        subscriptions += readings.observe(::refresh)
        subscriptions += history.observeRefuels(::loadRefuels)
        // O widget e as outras telas podem ter gravado com esta parada.
        loadRefuels()
        // Com o app aberto por dias, o prazo dos preços também vence. O histórico atende em ordem.
        history.deleteExpiredPriceReadings(System.currentTimeMillis())
        loadStoredPrices()
        subscriptions += AccessibilityAccess.observe(requireContext(), ::refresh)
        // Só aqui a view já está na janela, onde o aviso se prende.
        undo.restore(requireView(), tabBar(), vehicles)
    }

    override fun onResume() {
        super.onResume()
        opening.release()
        // Apps podem ter sido escolhidos ou desinstalados.
        loadAppNames()
        refresh()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroyView() {
        refuelsRequest?.cancel()
        storedPricesRequest?.cancel()
        storedPricesChanges?.cancel()
        binding = null
        rendered = null
        scrollMemory = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    override fun scrollToTop() {
        binding?.homeScroll?.smoothScrollTo(0, 0)
    }

    private fun setUpCarSelector(views: FragmentHomeBinding) {
        views.carSelector.setOnClickListener { SwitchCarSheet.show(childFragmentManager) }
        views.carSelector.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = android.widget.Button::class.java.name
            }
        }
        ViewCompat.replaceAccessibilityAction(
            views.carSelector,
            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK,
            getString(R.string.home_switch_car_action),
            null
        )
    }

    private fun setUpActions(views: FragmentHomeBinding) {
        views.header.setOnActionClickListener { HeaderMenu.show(childFragmentManager) }
        views.registerCar.setOnClickListener { openVehicleForm(null) }
        views.onlyCompare.setOnClickListener { CompareSheet.show(childFragmentManager) }
        views.historyRow.setOnClickListener { open(HomeShortcut.PRICE_HISTORY) }
        views.comparePrices.setOnClickListener { CompareSheet.show(childFragmentManager) }
        views.compareScreenshot.setOnClickListener { openScreen(ScreenshotActivity.newIntent(requireContext())) }
        views.reminderEdit.setOnClickListener { openVehicleForm(renderedCar?.vehicle?.id, FormStep.CONSUMPTION) }
        views.reminderDismiss.setOnClickListener { dismissReminder() }
        views.shortcuts.onShortcutClick = { shortcut ->
            // Um segundo toque pode chegar antes de a tela ou a gaveta do primeiro cobrir a grade.
            if (!opening.isOpening && childFragmentManager.fragments.none { it is DialogFragment }) open(shortcut)
        }
        views.widgetTurnOn.setOnClickListener { opening.open { openOnboarding() } }
    }

    /** O que está na tela, com veículo; nulo sem ele. */
    private val renderedCar: HomeBody.WithCar? get() = rendered?.body as? HomeBody.WithCar

    /** Abre o atalho ou diz o que falta. Decide com o que está guardado agora, e não com o que foi pintado. */
    private fun open(shortcut: HomeShortcut) {
        val need = missingFor(shortcut, vehicles.getSelectedVehicle(), readings.get()?.prices)
        if (need != null) {
            ShortcutNeedSheet.show(childFragmentManager, shortcut, need)
            return
        }
        when (shortcut) {
            HomeShortcut.REFUEL -> opening.open { refuelForm.launch(RefuelActivity.newIntent(requireContext())) }
            HomeShortcut.PRICE_HISTORY -> openScreen(PriceHistoryActivity.intent(requireContext()))
            HomeShortcut.TRIP -> openScreen(TripActivity.intent(requireContext()))
            HomeShortcut.BUDGET -> BudgetSheet.show(childFragmentManager)
            HomeShortcut.MONTHLY -> MonthlySheet.show(childFragmentManager)
            HomeShortcut.DETOUR -> DetourSheet.show(childFragmentManager)
        }
    }

    private fun resolve(need: ShortcutNeed, shortcut: HomeShortcut) = when (need) {
        ShortcutNeed.VEHICLE -> openVehicleForm(null)
        ShortcutNeed.PRICES -> CompareSheet.show(childFragmentManager, shortcut.toBundle())
        ShortcutNeed.CONSUMPTION -> openVehicleForm(vehicles.getSelectedVehicle()?.id, FormStep.CONSUMPTION)
    }

    private fun openVehicleForm(id: String?, step: FormStep? = null) =
        openScreen(VehicleFormActivity.intent(requireContext(), id, step))

    private fun openScreen(intent: Intent) = opening.open { startActivity(intent) }

    private fun onRefuelClosed(outcome: RefuelOutcome?) {
        when (outcome) {
            // Daqui só se abre um registro novo, que não tem o que excluir.
            null, is RefuelOutcome.Deleted -> Unit
            is RefuelOutcome.Saved ->
                view?.let { AppSnackbar.show(it, getString(R.string.expenses_saved), tabBar()) }
        }
    }

    /** A tela é redesenhada pelo aviso dos ajustes. */
    private fun dismissReminder() {
        val body = renderedCar ?: return
        val notice = body.reminder ?: return
        settings.dismissReminder(body.vehicle.id, notice.dismissal)
        AppSnackbar.show(requireView(), getString(R.string.reminder_dismissed), tabBar())
    }

    private fun announceSwitch(result: Bundle) {
        val previous = result.getString(SwitchCarSheet.KEY_PREVIOUS) ?: return
        val current = result.getString(SwitchCarSheet.KEY_CURRENT) ?: return
        undo.announce(view ?: return, tabBar(), vehicles, previous, current)
    }

    private fun tabBar(): View = requireActivity().findViewById(R.id.tabBar)

    private fun loadAppNames() {
        val context = requireContext().applicationContext
        val activity = requireActivity()
        executor.execute {
            val apps = MonitoredApps.names(context)
            activity.runOnUiThread {
                widgetAppNames = apps
                refresh()
            }
        }
    }

    private fun loadRefuels() {
        val id = vehicles.getSelectedVehicle()?.takeIf { it.gasolineReminderKm != null }?.id
        refuelsRequest?.cancel()
        if (id != refuelsOf) refuels = null
        refuelsOf = id
        if (id == null) return
        refuelsRequest = history.loadRefuels(id) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    refuels = result.value
                    refresh()
                }
                // Já foi registrada, e a aba Gastos mostra o erro.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    private fun loadStoredPrices() {
        storedPricesRequest?.cancel()
        storedPricesRequest = history.hasPrices { result ->
            when (result) {
                is HistoryResult.Success -> {
                    hasStoredPrices = result.value
                    refresh()
                }
                // Já foi registrada; vale o que se sabia, e a própria tela do histórico mostra o erro.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    private fun refresh() {
        val views = binding ?: return
        val car = vehicles.getSelectedVehicle()
        val state = homeState(
            HomeInput(
                car = car,
                hasReading = readings.get() != null,
                hasStoredPrices = hasStoredPrices,
                widget = AccessibilityAccess.status(requireContext()),
                widgetAppNames = widgetAppNames,
                refuels = refuels.takeIf { car?.id == refuelsOf },
                dismissedReminder = car?.let { settings.dismissedReminder(it.id) }
            )
        )
        // Sem mudança, nada é reescrito: o leitor de tela não repete o que já disse.
        if (state == rendered) return
        rendered = state
        render(views, state)
    }

    private fun render(views: FragmentHomeBinding, state: HomeState) {
        renderStalled(views, state.stalled)
        val withCar = state.body is HomeBody.WithCar
        views.firstUse.isVisible = !withCar
        views.carSelector.isVisible = withCar
        views.compareBlock.isVisible = withCar
        views.shortcuts.isVisible = withCar
        when (val body = state.body) {
            is HomeBody.FirstUse -> {
                views.historyCard.isVisible = body.offersHistory
                renderReminder(views, null)
            }
            is HomeBody.WithCar -> {
                renderCar(views, body)
                renderCompare(views, body)
                renderReminder(views, body.reminder)
            }
        }
        renderWidgetCard(views, state.widget)
    }

    private fun renderReminder(views: FragmentHomeBinding, notice: GasolineNotice?) {
        views.reminderCard.isVisible = notice != null
        if (notice == null) return
        views.reminderText.text = getString(
            R.string.reminder_text,
            Formatters.distance(notice.kmSince.toDouble()),
            Formatters.distance(notice.intervalKm.toDouble())
        )
    }

    private fun renderStalled(views: FragmentHomeBinding, stalled: Boolean) {
        if (!stalled) {
            views.stalledNotice.isVisible = false
            return
        }
        views.stalledNotice.show(
            getString(R.string.widget_stalled_title),
            getString(R.string.home_stalled_text),
            getString(R.string.home_stalled_action)
        ) { opening.open { openOnboarding() } }
    }

    private fun renderCar(views: FragmentHomeBinding, body: HomeBody.WithCar) {
        views.carThumb.show(body.vehicle)
        views.carName.text = body.vehicle.name
        views.carSupport.text = when (val cutoff = body.cutoff) {
            is CarCutoff.Known -> getString(R.string.home_cutoff_text, Formatters.cutoff(cutoff.ratio))
            is CarCutoff.SingleFuel -> getString(
                R.string.home_single_fuel_consumption,
                getString(cutoff.type.fullName),
                Formatters.consumption(cutoff.kmPerLiter)
            )
            is CarCutoff.Missing -> getString(missingConsumptionTitle(cutoff.types))
        }
    }

    private fun renderCompare(views: FragmentHomeBinding, body: HomeBody.WithCar) {
        val (title, text) = if (body.comparesTypes) {
            R.string.home_compare_title to R.string.home_compare_text
        } else {
            R.string.home_compare_title_single_fuel to R.string.home_compare_text_single_fuel
        }
        views.compareTitle.setText(title)
        views.compareText.text = getString(text, body.vehicle.name)
    }

    private fun renderWidgetCard(views: FragmentHomeBinding, card: WidgetCard) {
        views.widgetCard.isVisible = card != WidgetCard.Hidden
        views.widgetTurnOnArea.isVisible = card == WidgetCard.Off
        val row = views.widgetRow
        when (card) {
            is WidgetCard.On -> {
                row.title = getString(R.string.widget_row_on)
                row.subtitle = card.appNames?.let { MonitoredApps.summary(requireContext(), it) }
                row.setIcon(AppCompatResources.getDrawable(requireContext(), R.drawable.home_widget_on), tinted = false)
                row.setOnClickListener { openScreen(Intent(requireContext(), AppsActivity::class.java)) }
                row.trailing = ListRowView.Trailing.ARROW
            }
            WidgetCard.Off -> {
                row.title = getString(R.string.widget_row_off)
                row.subtitle = getString(R.string.home_widget_off_hint)
                row.setIcon(AppCompatResources.getDrawable(requireContext(), R.drawable.home_widget_off), tinted = false)
                row.setOnClickListener(null)
                row.trailing = ListRowView.Trailing.NONE
            }
            WidgetCard.Blocked -> {
                row.title = getString(R.string.widget_row_blocked)
                row.subtitle = getString(R.string.home_widget_blocked_hint)
                row.setIcon(AppCompatResources.getDrawable(requireContext(), R.drawable.home_widget_off), tinted = false)
                row.setOnClickListener { WidgetBlockedSheet.show(childFragmentManager) }
                row.trailing = ListRowView.Trailing.ARROW
            }
            WidgetCard.Hidden -> Unit
        }
    }

    private companion object {
        const val KEY_STORED_PRICES = "stored_prices"
    }
}
