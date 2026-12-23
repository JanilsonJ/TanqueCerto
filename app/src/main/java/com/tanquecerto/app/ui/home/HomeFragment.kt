package com.tanquecerto.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.FragmentHomeBinding
import com.tanquecerto.app.databinding.ViewFuelRowBinding
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.costs
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.CarSwitchUndo
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.cashbackText
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.common.missingPriceTitle
import com.tanquecerto.app.ui.common.priceLevelText
import com.tanquecerto.app.ui.common.pumpPriceText
import com.tanquecerto.app.ui.common.singleFuelNote
import com.tanquecerto.app.ui.common.singleFuelTitle
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.expenses.RefuelOutcome
import com.tanquecerto.app.ui.expenses.refuelPrefill
import com.tanquecerto.app.ui.main.HeaderMenu
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import com.tanquecerto.app.ui.screenshot.ScreenshotActivity
import com.tanquecerto.app.ui.settings.MonitoredApps
import com.tanquecerto.app.ui.settings.bindWidgetSwitch
import com.tanquecerto.app.ui.settings.openOnboarding
import com.tanquecerto.app.ui.settings.renderWidgetStatus
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.time.ZoneId
import java.util.concurrent.Executors

/** Início: a última comparação, o carro em uso e o estado do widget. */
class HomeFragment : Fragment(), TabScreen {
    private var binding: FragmentHomeBinding? = null
    private var rendered: HomeState? = null
    private var scrollMemory: ScrollMemory? = null
    private lateinit var undo: CarSwitchUndo
    private val subscriptions = mutableListOf<Subscription>()

    /** Dois toques rápidos abririam dois formulários. */
    private var openingRefuel = false
    private val refuelForm = registerForActivityResult(RefuelActivity.Contract(), ::onRefuelClosed)

    private val vehicles by lazy { VehicleStore.from(requireContext()) }
    private val readings by lazy { LastReadingStore.from(requireContext()) }
    private val settings by lazy { SettingsStore.from(requireContext()) }
    private val history by lazy { HistoryRepository.from(requireContext()) }

    /** Os preços já lidos no app [pastPricesOf]; nulo até chegarem do banco. */
    private var pastPrices: List<PriceReading>? = null
    private var pastPricesOf: String? = null
    private var pastPricesRequest: Subscription? = null

    /** Os abastecimentos do veículo [refuelsOf], só com o lembrete dele ligado; nulo até chegarem. */
    private var refuels: List<Refuel>? = null
    private var refuelsOf: String? = null
    private var refuelsRequest: Subscription? = null

    // Nomes de apps vêm do PackageManager, fora da thread principal; ficam para a próxima pintura.
    private val executor = Executors.newSingleThreadExecutor()
    private var widgetAppNames: List<String>? = null
    private var readingAppPackage: String? = null
    private var readingAppName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undo = CarSwitchUndo(savedInstanceState)
        history.deleteExpiredPriceReadings(System.currentTimeMillis())
        childFragmentManager.setFragmentResultListener(SwitchCarSheet.RESULT, this) { _, result ->
            announceSwitch(result)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentHomeBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        view.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        views.homeScroll.applyTabInsets(top = false)
        ViewCompat.setAccessibilityHeading(views.firstTitle, true)
        ViewCompat.setAccessibilityHeading(views.stepCarTitle, true)
        ViewCompat.setAccessibilityHeading(views.reminderTitle, true)
        // O selo com o número não é lido: o título diz o passo.
        views.stepCarTitle.contentDescription = listOf(
            getString(R.string.home_step_spoken, CAR_STEP),
            getString(R.string.home_step_car_title)
        ).joinToString(". ")
        // Recorta a rua da ilustração nos cantos do bloco.
        views.hero.clipToOutline = true
        // Recorta o ripple da linha nos cantos do cartão (o atributo XML só existe no Android 12).
        views.widgetCard.clipToOutline = true
        setUpCarSelector(views)
        setUpActions(views)
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        refresh()
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        scrollMemory = ScrollMemory(requireNotNull(binding).homeScroll, savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scrollMemory?.save(outState)
        undo.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += vehicles.observe {
            loadRefuels()
            refresh()
        }
        subscriptions += settings.observe(::refresh)
        subscriptions += readings.observe {
            loadAppNames()
            loadPastPrices()
            refresh()
        }
        subscriptions += history.observePriceReadings(::loadPastPrices)
        subscriptions += history.observeRefuels(::loadRefuels)
        // O widget e as outras telas podem ter gravado com esta parada.
        loadPastPrices()
        loadRefuels()
        subscriptions += AccessibilityAccess.observe(requireContext(), ::refresh)
        // Só aqui a view já está na janela, onde o aviso se prende.
        undo.restore(requireView(), tabBar(), vehicles)
    }

    override fun onResume() {
        super.onResume()
        openingRefuel = false
        // Apps podem ter sido escolhidos ou desinstalados, e o dia pode ter virado.
        loadAppNames()
        refresh()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroyView() {
        pastPricesRequest?.cancel()
        refuelsRequest?.cancel()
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
        val compare = { CompareSheet.show(childFragmentManager) }
        views.stepCarButton.setOnClickListener { openVehicleForm(null) }
        views.onlyCompareButton.setOnClickListener { compare() }
        views.noReadingState.setOnActionClickListener(compare)
        views.cutoffFix.setOnClickListener { openVehicleForm(rendered?.car?.id, FormStep.CONSUMPTION) }
        views.resultCompare.setOnClickListener { compare() }
        listOf(views.resultScreenshot, views.noReadingScreenshot).forEach { button ->
            button.setOnClickListener { startActivity(ScreenshotActivity.newIntent(requireContext())) }
        }
        views.resultHow.setOnClickListener { HowSheet.show(childFragmentManager) }
        views.budgetRow.setOnClickListener { BudgetSheet.show(childFragmentManager) }
        views.detourRow.setOnClickListener { DetourSheet.show(childFragmentManager) }
        views.reminderEdit.setOnClickListener { openVehicleForm(rendered?.car?.id, FormStep.CONSUMPTION) }
        views.reminderDismiss.setOnClickListener { dismissReminder() }
        views.resultPrimary.setOnClickListener {
            val body = rendered?.body as? HomeBody.Comparing ?: return@setOnClickListener
            when (body.comparison) {
                is Comparison.Estimate -> openVehicleForm(null)
                is Comparison.MissingPrice -> compare()
                is Comparison.MissingConsumption -> openVehicleForm(rendered?.car?.id, FormStep.CONSUMPTION)
                is Comparison.Winner, is Comparison.Tie, is Comparison.SingleFuel -> openRefuel(body.comparison)
                Comparison.NoPrices -> error("Leitura sem preço não chega ao Início")
            }
        }
        views.widgetOnButton.setOnClickListener { openOnboarding() }
        bindWidgetSwitch(views.widgetRow)
    }

    private fun openVehicleForm(id: String?, step: FormStep? = null) {
        val intent = VehicleFormActivity.intent(requireContext(), id, step)
        startActivity(intent)
    }

    /** A tela é redesenhada pelo aviso dos ajustes. */
    private fun dismissReminder() {
        val state = rendered ?: return
        val car = state.car ?: return
        val notice = state.reminder ?: return
        settings.dismissReminder(car.id, notice.dismissal)
        AppSnackbar.show(requireView(), getString(R.string.reminder_dismissed), tabBar())
    }

    private fun openRefuel(comparison: Comparison) {
        val car = rendered?.car ?: return
        if (openingRefuel) return
        openingRefuel = true
        refuelForm.launch(RefuelActivity.newIntent(requireContext(), refuelPrefill(car.id, comparison.costs)))
    }

    private fun onRefuelClosed(outcome: RefuelOutcome?) {
        when (outcome) {
            // Daqui só se abre um registro novo, que não tem o que excluir.
            null, is RefuelOutcome.Deleted -> Unit
            is RefuelOutcome.Saved -> AppSnackbar.show(requireView(), getString(R.string.expenses_saved), tabBar())
        }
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
        val source = readings.get()?.appPackage
        executor.execute {
            val apps = MonitoredApps.names(context)
            val label = source?.let { MonitoredApps.label(context, it) }
            activity.runOnUiThread {
                widgetAppNames = apps
                readingAppPackage = source
                readingAppName = label
                refresh()
            }
        }
    }

    private fun loadPastPrices() {
        val from = readings.get()?.appPackage
        pastPricesRequest?.cancel()
        // Os de outro app não servem de média nem enquanto os novos não chegam.
        if (from != pastPricesOf) pastPrices = null
        pastPricesOf = from
        if (from == null) return
        pastPricesRequest = history.loadPriceReadings(from) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    pastPrices = result.value
                    refresh()
                }
                // Já foi registrada; sem o histórico, o Início só não diz se o preço está bom.
                is HistoryResult.Failure -> Unit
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

    private fun refresh() {
        val views = binding ?: return
        val car = vehicles.getSelectedVehicle()
        val reading = readings.get()
        val state = homeState(
            HomeInput(
                car = car,
                reading = reading,
                widget = AccessibilityAccess.status(requireContext()),
                widgetAppNames = widgetAppNames,
                readingAppName = readingAppName.takeIf { reading?.appPackage == readingAppPackage },
                pastPrices = pastPrices.takeIf { reading?.appPackage == pastPricesOf },
                refuels = refuels.takeIf { car?.id == refuelsOf },
                dismissedReminder = car?.let { settings.dismissedReminder(it.id) },
                nowMillis = System.currentTimeMillis(),
                zone = ZoneId.systemDefault()
            )
        )
        // Sem mudança, nada é reescrito: o leitor de tela não repete o resultado.
        if (state == rendered) return
        rendered = state
        render(views, state)
    }

    private fun render(views: FragmentHomeBinding, state: HomeState) {
        renderStalled(views, state.stalled)
        renderCar(views, state.car)

        views.firstUse.isVisible = state.body is HomeBody.FirstUse
        views.noReading.isVisible = state.body is HomeBody.NoReading
        views.resultCard.isVisible = state.body is HomeBody.Comparing
        when (val body = state.body) {
            is HomeBody.FirstUse -> renderWidgetStep(views, body.widgetOn)
            is HomeBody.NoReading -> renderCutoff(views, body)
            is HomeBody.Comparing -> renderComparison(views, body)
        }

        views.origin.isVisible = state.origin != null
        views.origin.text = state.origin?.let { requireContext().originText(it) }
        renderReminder(views, state.reminder)
        renderTools(views, state)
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

    /** "Quanto rodo" precisa de um carro e dos preços; o desvio, também do consumo. */
    private fun renderTools(views: FragmentHomeBinding, state: HomeState) {
        val body = state.body as? HomeBody.Comparing
        views.toolsCard.isVisible = state.car != null && body != null && !body.prices.isEmpty
        views.detourRow.isVisible = body != null && body.comparison.costs.isNotEmpty()
    }

    private fun renderStalled(views: FragmentHomeBinding, stalled: Boolean) {
        if (!stalled) {
            views.stalledNotice.isVisible = false
            return
        }
        views.stalledNotice.show(
            getString(R.string.home_stalled_title),
            getString(R.string.home_stalled_text),
            getString(R.string.home_stalled_action)
        ) { openOnboarding() }
    }

    private fun renderCar(views: FragmentHomeBinding, car: Vehicle?) {
        views.carSelector.isVisible = car != null
        if (car == null) return
        views.carThumb.show(car)
        views.carName.text = car.name
        views.carSupport.setText(
            when (car.usage) {
                UsageProfile.CITY -> R.string.home_usage_city
                UsageProfile.MIXED -> R.string.home_usage_mixed
                UsageProfile.ROAD -> R.string.home_usage_road
                null -> R.string.home_usage_manual
            }
        )
    }

    private fun renderWidgetStep(views: FragmentHomeBinding, done: Boolean) {
        views.stepWidgetBadge.setBackgroundResource(
            if (done) R.drawable.home_badge_active else R.drawable.home_badge_idle
        )
        views.stepWidgetNumber.isInvisible = done
        views.stepWidgetCheck.isVisible = done
        views.stepWidget.contentDescription = listOf(
            getString(if (done) R.string.home_step_spoken_done else R.string.home_step_spoken, WIDGET_STEP),
            getString(R.string.home_step_widget_title),
            getString(R.string.home_step_widget_text)
        ).joinToString(". ")
    }

    private fun renderCutoff(views: FragmentHomeBinding, body: HomeBody.NoReading) {
        views.cutoffCar.text = body.vehicle.name
        views.cutoffText.text = when (val cutoff = body.cutoff) {
            is CarCutoff.Known -> getString(R.string.home_cutoff_text, Formatters.cutoff(cutoff.ratio))
            is CarCutoff.SingleFuel -> getString(
                R.string.home_single_fuel_consumption,
                getString(cutoff.type.fullName),
                Formatters.consumption(cutoff.kmPerLiter)
            )
            is CarCutoff.Missing -> getString(missingConsumptionTitle(cutoff.types))
        }
        views.cutoffFix.isVisible = body.cutoff is CarCutoff.Missing
    }

    private fun renderComparison(views: FragmentHomeBinding, body: HomeBody.Comparing) {
        val comparison = body.comparison
        val hasCosts = comparison.costs.isNotEmpty()
        views.headline.isVisible = hasCosts
        views.resultEstimate.root.isVisible = comparison is Comparison.Estimate
        views.resultNotice.isVisible =
            comparison is Comparison.MissingPrice || comparison is Comparison.MissingConsumption
        views.resultPrimary.isVisible = false
        views.resultCompare.isVisible = comparison !is Comparison.MissingPrice
        views.resultHow.isVisible = hasCosts || comparison is Comparison.Estimate
        views.fuelRows.removeAllViews()
        if (hasCosts) showPrimary(views, R.string.refuel_action, R.drawable.ic_receipt)
        renderPriceLevel(views, body)

        when (comparison) {
            is Comparison.Winner -> {
                val costs = Formatters.costsPerKm(comparison.ranking.map { it.costPerKm })
                renderWinner(views, comparison, costs.first())
                comparison.ranking.zip(costs).drop(1).forEach { (cost, text) -> addCostRow(views, cost, text) }
            }
            is Comparison.Tie -> {
                renderTie(views, comparison)
                addCostRows(views, comparison.ranking)
            }
            is Comparison.SingleFuel -> {
                renderSingleFuel(views, comparison)
                addCostRows(views, comparison.ranking)
            }
            is Comparison.Estimate -> {
                views.resultEstimate.show(comparison)
                showPrimary(views, R.string.home_register_car, R.drawable.ic_plus)
            }
            is Comparison.MissingPrice -> {
                views.resultNoticeTitle.setText(comparison.missing.missingPriceTitle)
                views.resultNoticeText.isVisible = body.prices.isEmpty
                views.resultNoticeText.setText(R.string.only_other_fuels)
                addPriceRows(views, body.prices)
                showPrimary(views, R.string.home_complete_prices, R.drawable.ic_edit)
            }
            is Comparison.MissingConsumption -> {
                views.resultNoticeTitle.setText(comparison.missing.missingConsumptionTitle)
                views.resultNoticeText.isVisible = true
                views.resultNoticeText.setText(R.string.home_missing_consumption_text)
                addPriceRows(views, body.prices)
                showPrimary(views, R.string.home_fill_consumption, R.drawable.ic_edit)
            }
            Comparison.NoPrices -> error("Leitura sem preço não chega ao Início")
        }
    }

    private fun renderPriceLevel(views: FragmentHomeBinding, body: HomeBody.Comparing) {
        val text = when (val level = body.level) {
            is PriceAssessment.Known ->
                requireContext().priceLevelText(body.comparison.costs.first().fuel, level)
            is PriceAssessment.NotEnoughData ->
                resources.getQuantityString(
                    R.plurals.price_level_not_yet,
                    PriceHistory.MIN_READINGS,
                    PriceHistory.MIN_READINGS,
                    PriceHistory.MIN_DAYS
                )
            null -> null
        }
        views.priceLevel.isVisible = text != null
        views.priceLevel.text = text
        // Avisar que faltam leituras importa menos que a resposta.
        views.priceLevel.setTextColor(
            color(
                if (body.level is PriceAssessment.Known) {
                    com.google.android.material.R.attr.colorOnSurface
                } else {
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                }
            )
        )
    }

    private fun renderWinner(views: FragmentHomeBinding, winner: Comparison.Winner, cost: String) {
        val best = winner.ranking.first()
        val label = getString(R.string.home_best_option_price, Formatters.price(best.price))
        val name = getString(best.fuel.fullName)
        val against = getString(
            when (winner.against) {
                Fuel.REGULAR -> R.string.home_against_regular
                Fuel.PREMIUM -> R.string.home_against_premium
                Fuel.ETHANOL -> R.string.home_against_ethanol
                Fuel.DIESEL, Fuel.DIESEL_S10 -> error("Diesel não disputa com outro tipo")
            }
        )
        val text = listOfNotNull(
            getString(R.string.home_savings, Formatters.money(winner.savingsPerTank), against),
            best.cashback?.let {
                getString(R.string.cashback_in_result, requireContext().cashbackText(it))
            }
        ).joinToString(" ")
        paintHeadline(
            views,
            R.drawable.home_winner_block,
            color(R.attr.colorOnWinner),
            color(R.attr.colorOnWinnerSoft),
            color(R.attr.colorOnWinner)
        )
        views.headlineLabel.text = label
        views.headlineTitle.text = name
        views.headlineCost.isVisible = true
        views.headlineCostValue.text = cost
        views.headlineText.isVisible = true
        views.headlineText.text = text
        views.headline.contentDescription = getString(R.string.home_headline_spoken, label, name, cost, text)
    }

    private fun renderTie(views: FragmentHomeBinding, tie: Comparison.Tie) = renderPlainHeadline(
        views,
        label = getString(R.string.verdict_tie),
        title = getString(R.string.home_tie_title),
        text = getString(R.string.home_tie_text, Formatters.money(tie.differencePerTank))
    )

    private fun renderSingleFuel(views: FragmentHomeBinding, comparison: Comparison.SingleFuel) = renderPlainHeadline(
        views,
        label = getString(R.string.home_single_fuel_label),
        title = requireContext().singleFuelTitle(comparison.ranking),
        text = singleFuelNote(comparison.ranking)?.let(::getString)
    )

    /** Sem a cor do vencedor, porque aqui não há um. */
    private fun renderPlainHeadline(views: FragmentHomeBinding, label: String, title: String, text: String?) {
        paintHeadline(
            views,
            R.drawable.home_tie_block,
            color(com.google.android.material.R.attr.colorOnSurface),
            color(com.google.android.material.R.attr.colorOnSurfaceVariant),
            color(com.google.android.material.R.attr.colorOnSurface)
        )
        views.headlineLabel.text = label
        views.headlineTitle.text = title
        views.headlineCost.isVisible = false
        views.headlineText.isVisible = text != null
        views.headlineText.text = text
        views.headline.contentDescription = listOfNotNull(label, title, text).joinToString(". ")
    }

    private fun paintHeadline(views: FragmentHomeBinding, background: Int, title: Int, label: Int, text: Int) {
        views.headline.setBackgroundResource(background)
        views.headlineTitle.setTextColor(title)
        views.headlineLabel.setTextColor(label)
        views.headlineText.setTextColor(text)
    }

    private fun color(attribute: Int): Int = MaterialColors.getColor(requireNotNull(binding).root, attribute)

    private fun showPrimary(views: FragmentHomeBinding, label: Int, icon: Int) {
        views.resultPrimary.isVisible = true
        views.resultPrimary.setText(label)
        views.resultPrimary.setIconResource(icon)
    }

    private fun addCostRows(views: FragmentHomeBinding, ranking: List<FuelCost>) {
        val costs = Formatters.costsPerKm(ranking.map { it.costPerKm })
        ranking.zip(costs).forEach { (cost, text) -> addCostRow(views, cost, text) }
    }

    private fun addCostRow(views: FragmentHomeBinding, cost: FuelCost, costText: String) {
        val row = addFuelRow(views, cost.fuel, cost.price, cost.cashback)
        val name = getString(cost.fuel.fullName)
        val price = Formatters.price(cost.price)
        row.rowValue.text = getString(R.string.home_cost_per_km, costText)
        // Zero só no mais barato de um empate: mostrar "+ R$ 0,00" o apontaria como vencedor.
        val extra = Formatters.money(cost.extraPerTank).takeIf { cost.extraPerTank > 0 }
        row.rowNote.isVisible = extra != null
        row.rowNote.text = extra?.let { getString(R.string.home_extra_per_tank, it) }
        val spoken = if (extra == null) {
            getString(R.string.home_row_spoken_cost, name, price, costText)
        } else {
            getString(R.string.home_row_spoken_extra, name, price, costText, extra)
        }
        row.root.contentDescription = withCashback(spoken, cost.cashback)
    }

    private fun withCashback(spoken: String, cashback: PricePerLiter?): String =
        listOfNotNull(spoken, cashback?.let(requireContext()::cashbackText)).joinToString(", ")

    private fun addPriceRows(views: FragmentHomeBinding, prices: FuelPrices) {
        Fuel.entries.forEach { fuel ->
            val price = prices[fuel] ?: return@forEach
            val cashback = prices.cashback[fuel]
            val row = addFuelRow(views, fuel, price, cashback)
            row.rowEnd.isVisible = false
            row.root.contentDescription = withCashback(
                getString(R.string.home_row_spoken_price, getString(fuel.fullName), Formatters.price(price)),
                cashback
            )
        }
    }

    private fun addFuelRow(
        views: FragmentHomeBinding,
        fuel: Fuel,
        price: PricePerLiter,
        cashback: PricePerLiter?
    ): ViewFuelRowBinding {
        val row = ViewFuelRowBinding.inflate(layoutInflater, views.fuelRows, false)
        row.rowLetter.fuel = fuel
        row.rowName.setText(fuel.fullName)
        row.rowDetails.text = requireContext().pumpPriceText(price, cashback)
        views.fuelRows.addView(row.root)
        return row
    }

    private fun renderWidgetCard(views: FragmentHomeBinding, card: WidgetCard) {
        views.widgetCard.isVisible = card != WidgetCard.Hidden
        views.widgetOnButton.isVisible = card == WidgetCard.Off
        when (card) {
            is WidgetCard.On -> {
                views.widgetRow.trailing = ListRowView.Trailing.SWITCH
                views.widgetRow.renderWidgetStatus(WidgetStatus.ON, card.appNames)
            }
            WidgetCard.Off -> {
                views.widgetRow.trailing = ListRowView.Trailing.NONE
                views.widgetRow.renderWidgetStatus(WidgetStatus.OFF, null)
            }
            WidgetCard.Hidden -> Unit
        }
    }

    private companion object {
        const val CAR_STEP = 1
        const val WIDGET_STEP = 2
    }
}
