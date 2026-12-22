package com.tanquecerto.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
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
import com.google.android.material.snackbar.Snackbar
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.VehicleFormActivity
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.FragmentHomeBinding
import com.tanquecerto.app.databinding.ItemHomeFuelBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import com.tanquecerto.app.ui.settings.MonitoredApps
import com.tanquecerto.app.ui.settings.bindWidgetSwitch
import com.tanquecerto.app.ui.settings.openOnboarding
import com.tanquecerto.app.ui.settings.renderWidgetStatus
import java.time.ZoneId
import java.util.concurrent.Executors

/** Início: a última comparação, o carro em uso e o estado do widget. */
class HomeFragment : Fragment(), TabScreen {
    private var binding: FragmentHomeBinding? = null
    private var rendered: HomeState? = null
    private var scrollMemory: ScrollMemory? = null
    private var undo: PendingUndo? = null
    private val subscriptions = mutableListOf<Subscription>()

    private val vehicles by lazy { VehicleStore.from(requireContext()) }
    private val readings by lazy { LastReadingStore.from(requireContext()) }
    private val settings by lazy { SettingsStore.from(requireContext()) }

    // Nomes de apps vêm do PackageManager, fora da thread principal; ficam para a próxima pintura.
    private val executor = Executors.newSingleThreadExecutor()
    private var widgetAppNames: List<String>? = null
    private var readingAppPackage: String? = null
    private var readingAppName: String? = null
    private var restoreUndo = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undo = PendingUndo.from(savedInstanceState)
        restoreUndo = undo != null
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
        ViewCompat.setAccessibilityHeading(views.appTitle, true)
        ViewCompat.setAccessibilityHeading(views.firstTitle, true)
        ViewCompat.setAccessibilityHeading(views.stepCarTitle, true)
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
        undo?.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += vehicles.observe(::refresh)
        subscriptions += settings.observe(::refresh)
        subscriptions += readings.observe {
            loadAppNames()
            refresh()
        }
        subscriptions += AccessibilityAccess.observe(requireContext(), ::refresh)
        // Só aqui a view já está na janela, onde o aviso se prende.
        if (restoreUndo) showUndo()
        restoreUndo = false
    }

    override fun onResume() {
        super.onResume()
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
        val compare = { CompareSheet.show(childFragmentManager) }
        views.stepCarButton.setOnClickListener { openVehicleForm(null) }
        views.onlyCompareButton.setOnClickListener { compare() }
        views.noReadingState.setOnActionClickListener(compare)
        views.cutoffFix.setOnClickListener { openVehicleForm(rendered?.car?.id) }
        views.resultCompare.setOnClickListener { compare() }
        views.resultPrimary.setOnClickListener {
            val body = rendered?.body as? HomeBody.Comparing ?: return@setOnClickListener
            when (body.comparison) {
                is Comparison.Estimate -> openVehicleForm(null)
                is Comparison.MissingPrice -> compare()
                is Comparison.MissingConsumption -> openVehicleForm(rendered?.car?.id)
                // Nestes o botão fica escondido.
                is Comparison.Winner, is Comparison.Tie, Comparison.NoPrices -> Unit
            }
        }
        views.widgetOnButton.setOnClickListener { openOnboarding() }
        bindWidgetSwitch(views.widgetRow)
    }

    private fun openVehicleForm(id: String?) {
        val intent = Intent(requireContext(), VehicleFormActivity::class.java)
        id?.let { intent.putExtra(VehicleFormActivity.EXTRA_ID, it) }
        startActivity(intent)
    }

    private fun announceSwitch(result: Bundle) {
        val previous = result.getString(SwitchCarSheet.KEY_PREVIOUS) ?: return
        val current = result.getString(SwitchCarSheet.KEY_CURRENT) ?: return
        undo = PendingUndo(previous, current, SystemClock.elapsedRealtime() + AppSnackbar.ACTION_MILLIS)
        showUndo()
    }

    private fun showUndo() {
        val view = view ?: return
        val pending = undo ?: return
        val left = (pending.until - SystemClock.elapsedRealtime()).toInt()
        val name = vehicles.getVehicles().firstOrNull { it.id == pending.current }?.name
        if (left <= 0 || name == null) {
            undo = null
            return
        }
        val store = vehicles
        AppSnackbar.show(
            view,
            getString(R.string.switch_car_done, name),
            getString(R.string.action_undo),
            requireActivity().findViewById(R.id.tabBar),
            left
        ) { store.select(pending.previous) }.addCallback(object : Snackbar.Callback() {
            override fun onDismissed(bar: Snackbar?, event: Int) {
                // Trocar de novo substitui o aviso: o antigo não pode apagar o pedido novo.
                if (undo === pending) undo = null
            }
        })
    }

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

    private fun refresh() {
        val views = binding ?: return
        val reading = readings.get()
        val state = homeState(
            HomeInput(
                car = vehicles.getSelectedVehicle(),
                reading = reading,
                widget = AccessibilityAccess.status(requireContext()),
                widgetAppNames = widgetAppNames,
                readingAppName = readingAppName.takeIf { reading?.appPackage == readingAppPackage },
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
        views.origin.text = state.origin?.let(::originText)
        renderWidgetCard(views, state.widget)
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
        views.cutoffCar.text = getString(R.string.home_cutoff_car, body.vehicle.name)
        views.cutoffText.text = body.cutoff
            ?.let { getString(R.string.home_cutoff_text, Formatters.cutoff(it)) }
            ?: body.missing?.let { getString(missingConsumptionTitle(it)) }
        views.cutoffFix.isVisible = body.missing != null
    }

    private fun renderComparison(views: FragmentHomeBinding, body: HomeBody.Comparing) {
        val comparison = body.comparison
        views.headline.isVisible = comparison is Comparison.Winner || comparison is Comparison.Tie
        views.resultEstimate.root.isVisible = comparison is Comparison.Estimate
        views.resultNotice.isVisible =
            comparison is Comparison.MissingPrice || comparison is Comparison.MissingConsumption
        views.resultPrimary.isVisible = false
        views.resultCompare.isVisible = comparison !is Comparison.MissingPrice
        views.fuelRows.removeAllViews()

        when (comparison) {
            is Comparison.Winner -> {
                val costs = Formatters.costsPerKm(comparison.ranking.map { it.costPerKm })
                renderWinner(views, comparison, costs.first())
                comparison.ranking.zip(costs).drop(1).forEach { (cost, text) -> addCostRow(views, cost, text) }
            }
            is Comparison.Tie -> {
                renderTie(views, comparison)
                val costs = Formatters.costsPerKm(comparison.ranking.map { it.costPerKm })
                comparison.ranking.zip(costs).forEach { (cost, text) -> addCostRow(views, cost, text) }
            }
            is Comparison.Estimate -> {
                views.resultEstimate.show(comparison)
                showPrimary(views, R.string.home_register_car, R.drawable.ic_plus)
            }
            is Comparison.MissingPrice -> {
                views.resultNoticeTitle.setText(
                    when (comparison.missing) {
                        FuelType.ETHANOL -> R.string.verdict_missing_ethanol_price
                        FuelType.GASOLINE -> R.string.verdict_missing_gasoline_price
                    }
                )
                views.resultNoticeText.isVisible = false
                addPriceRows(views, body.prices)
                showPrimary(views, R.string.home_complete_prices, R.drawable.ic_edit)
            }
            is Comparison.MissingConsumption -> {
                views.resultNoticeTitle.setText(missingConsumptionTitle(comparison.missing))
                views.resultNoticeText.isVisible = true
                addPriceRows(views, body.prices)
                showPrimary(views, R.string.home_fill_consumption, R.drawable.ic_edit)
            }
            Comparison.NoPrices -> error("Leitura sem preço não chega ao Início")
        }
    }

    private fun renderWinner(views: FragmentHomeBinding, winner: Comparison.Winner, cost: String) {
        val label = getString(R.string.home_best_option)
        val name = getString(fuelName(winner.ranking.first().fuel))
        val against = getString(
            when (winner.against) {
                Fuel.REGULAR -> R.string.home_against_regular
                Fuel.PREMIUM -> R.string.home_against_premium
                Fuel.ETHANOL -> R.string.home_against_ethanol
            }
        )
        val text = getString(R.string.home_savings, Formatters.money(winner.savingsPerTank), against)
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
        views.headlineText.text = text
        views.headline.contentDescription = getString(R.string.home_headline_spoken, label, name, cost, text)
    }

    private fun renderTie(views: FragmentHomeBinding, tie: Comparison.Tie) {
        val label = getString(R.string.verdict_tie)
        val title = getString(R.string.home_tie_title)
        val text = getString(R.string.home_tie_text, Formatters.money(tie.differencePerTank))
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
        views.headlineText.text = text
        views.headline.contentDescription = listOf(label, title, text).joinToString(". ")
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

    private fun addCostRow(views: FragmentHomeBinding, cost: FuelCost, costText: String) {
        val row = addFuelRow(views, cost.fuel, cost.price)
        val name = getString(fuelName(cost.fuel))
        val price = Formatters.price(cost.price)
        row.fuelCostPerKm.text = getString(R.string.home_cost_per_km, costText)
        // Zero só no mais barato de um empate: mostrar "+ R$ 0,00" o apontaria como vencedor.
        val extra = Formatters.money(cost.extraPerTank).takeIf { cost.extraPerTank > 0 }
        row.fuelExtra.isVisible = extra != null
        row.fuelExtra.text = extra?.let { getString(R.string.home_extra_per_tank, it) }
        row.root.contentDescription = if (extra == null) {
            getString(R.string.home_row_spoken_cost, name, price, costText)
        } else {
            getString(R.string.home_row_spoken_extra, name, price, costText, extra)
        }
    }

    private fun addPriceRows(views: FragmentHomeBinding, prices: FuelPrices) {
        Fuel.entries.forEach { fuel ->
            val price = prices[fuel] ?: return@forEach
            val row = addFuelRow(views, fuel, price)
            row.fuelCost.isVisible = false
            row.root.contentDescription =
                getString(R.string.home_row_spoken_price, getString(fuelName(fuel)), Formatters.price(price))
        }
    }

    private fun addFuelRow(views: FragmentHomeBinding, fuel: Fuel, price: PricePerLiter): ItemHomeFuelBinding {
        val row = ItemHomeFuelBinding.inflate(layoutInflater, views.fuelRows, false)
        row.fuelLetter.fuel = fuel
        row.fuelName.setText(fuelName(fuel))
        row.fuelPrice.text = getString(R.string.home_price_per_liter, Formatters.price(price))
        views.fuelRows.addView(row.root)
        return row
    }

    private fun originText(origin: ReadingOrigin): String {
        val moment = when (val moment = origin.moment) {
            is ReadingMoment.Today -> getString(R.string.home_moment_today, clockText(moment.time))
            is ReadingMoment.Yesterday -> getString(R.string.home_moment_yesterday, clockText(moment.time))
            is ReadingMoment.OnDate -> getString(R.string.home_moment_date, dateText(moment))
        }
        return when (origin.source) {
            ReadingSource.TYPED -> getString(R.string.home_origin_typed, moment)
            ReadingSource.SCREEN -> origin.appName
                ?.let { getString(R.string.home_origin_read_app, moment, it) }
                ?: getString(R.string.home_origin_read, moment)
        }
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

    private fun fuelName(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
    }

    private fun missingConsumptionTitle(type: FuelType): Int = when (type) {
        FuelType.ETHANOL -> R.string.verdict_missing_ethanol_consumption
        FuelType.GASOLINE -> R.string.verdict_missing_gasoline_consumption
    }

    private companion object {
        const val CAR_STEP = 1
        const val WIDGET_STEP = 2
    }
}
