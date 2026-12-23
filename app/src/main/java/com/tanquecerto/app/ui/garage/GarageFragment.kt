package com.tanquecerto.app.ui.garage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.tanquecerto.app.R
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.FragmentGarageBinding
import com.tanquecerto.app.databinding.GarageFeaturedBinding
import com.tanquecerto.app.databinding.GarageRowBinding
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleKind
import com.tanquecerto.app.ui.backup.ShareVehicleSheet
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.CarSwitchUndo
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.StatView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.choose
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.common.nameRes
import com.tanquecerto.app.ui.main.HeaderMenu
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity

/** Garagem: o veículo em uso em destaque, os outros e as ações de cada um. */
class GarageFragment : Fragment(), TabScreen {
    private var binding: FragmentGarageBinding? = null
    private var rendered: GarageState? = null
    private var scrollMemory: ScrollMemory? = null
    private lateinit var undo: CarSwitchUndo
    private var subscription: Subscription? = null
    private var countRequest: Subscription? = null
    private var historySubscription: Subscription? = null
    private var refuelRequest: Subscription? = null

    /** A última resposta do banco; pode ser de um carro que já não está em uso. */
    private var records: VehicleRefuels? = null

    /** Linhas já criadas, para a foto não ser decodificada de novo a cada mudança. */
    private val rows = mutableMapOf<String, GarageRowBinding>()

    private val store by lazy { VehicleStore.from(requireContext()) }
    private val history by lazy { HistoryRepository.from(requireContext()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        undo = CarSwitchUndo(savedInstanceState)
        childFragmentManager.setFragmentResultListener(GarageOptionsSheet.RESULT, this) { _, result ->
            onOption(GarageOptionsSheet.option(result), GarageOptionsSheet.carId(result))
        }
        childFragmentManager.setFragmentResultListener(GarageDeleteSheet.RESULT_DELETED, this) { _, _ ->
            announce(getString(R.string.garage_deleted))
        }
        childFragmentManager.setFragmentResultListener(UseConsumptionSheet.RESULT_UPDATED, this) { _, result ->
            announce(getString(R.string.consumption_updated, UseConsumptionSheet.carName(result)))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentGarageBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        view.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        views.garageScroll.applyTabInsets(top = false)
        setUpActions(views)
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        refresh()
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        scrollMemory = ScrollMemory(requireNotNull(binding).garageScroll, savedInstanceState, waitForContent = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scrollMemory?.save(outState)
        undo.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscription = store.observe(::onCarsChanged)
        historySubscription = history.observeRefuels(::loadRefuels)
        onCarsChanged()
        // Só aqui a view já está na janela, onde o aviso se prende.
        undo.restore(requireView(), tabBar(), store)
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        historySubscription?.cancel()
        historySubscription = null
        super.onStop()
    }

    override fun onDestroyView() {
        countRequest?.cancel()
        countRequest = null
        refuelRequest?.cancel()
        refuelRequest = null
        records = null
        binding = null
        rendered = null
        scrollMemory = null
        rows.clear()
        super.onDestroyView()
    }

    override fun scrollToTop() {
        binding?.garageScroll?.smoothScrollTo(0, 0)
    }

    private fun setUpActions(views: FragmentGarageBinding) {
        views.header.setOnActionClickListener { HeaderMenu.show(childFragmentManager) }
        views.addVehicle.setOnClickListener { openForm() }
        views.emptyGarage.setOnActionClickListener { openForm(step = FormStep.MODEL) }
        views.emptyGarage.setOnSecondaryActionClickListener { openForm(step = FormStep.CONSUMPTION) }
        ViewCompat.setAccessibilityHeading(views.othersTitle, true)

        val featured = views.featured
        // Recorta a imagem nos cantos do cartão (o atributo XML só existe no Android 12).
        featured.root.clipToOutline = true
        // O mesmo no bloco do consumo, que termina em uma linha tocável.
        featured.consumption.root.clipToOutline = true
        featured.cover.isCover = true
        ViewCompat.setScreenReaderFocusable(featured.identity, true)
        ViewCompat.setAccessibilityHeading(featured.name, true)
        ViewCompat.setAccessibilityHeading(featured.consumption.header.consumptionMain, true)
    }

    private fun openForm(id: String? = null, step: FormStep? = null) =
        startActivity(VehicleFormActivity.intent(requireContext(), id, step))

    private fun onOption(option: GarageOption, id: String) {
        when (option) {
            GarageOption.USE -> use(id)
            GarageOption.EDIT_CONSUMPTION -> openForm(id, FormStep.CONSUMPTION)
            GarageOption.EDIT_APPEARANCE -> openForm(id, FormStep.APPEARANCE)
            GarageOption.SHARE -> ShareVehicleSheet.show(childFragmentManager, id)
            GarageOption.DELETE -> confirmDelete(id)
        }
    }

    /** A confirmação diz quantos abastecimentos somem com o carro. */
    private fun confirmDelete(id: String) {
        countRequest?.cancel()
        countRequest = history.countRefuelsOf(id) { result ->
            val refuels = when (result) {
                is HistoryResult.Success -> result.value
                is HistoryResult.Failure -> null
            }
            // A pessoa saiu do app antes da resposta: ela pede de novo ao voltar.
            if (!childFragmentManager.isStateSaved) GarageDeleteSheet.show(childFragmentManager, id, refuels)
        }
    }

    private fun use(id: String) {
        val previous = store.getSelectedVehicle()?.id ?: return
        if (previous == id) return
        store.select(id)
        undo.announce(view ?: return, tabBar(), store, previous, id)
    }

    private fun tabBar(): View = requireActivity().findViewById(R.id.tabBar)

    private fun announce(message: String) {
        AppSnackbar.show(view ?: return, message, tabBar())
    }

    private fun onCarsChanged() {
        // Pintar antes de pedir: o cartão do carro novo aparece já, sem o que era do anterior.
        refresh()
        loadRefuels()
    }

    /** Os abastecimentos do carro em uso. O pedido anterior é descartado. */
    private fun loadRefuels() {
        refuelRequest?.cancel()
        val id = store.getSelectedVehicle()?.id
        if (id == null) {
            scrollMemory?.contentReady()
            return
        }
        refuelRequest = history.loadRefuels(id) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    records = VehicleRefuels(id, result.value)
                    refresh()
                }
                // Já registrada. Sem resposta deste carro, a coluna fica fora; o erro é dito em Gastos.
                is HistoryResult.Failure -> Unit
            }
            scrollMemory?.contentReady()
        }
    }

    private fun refresh() {
        val views = binding ?: return
        val state = garageState(store.getVehicles(), store.getSelectedVehicle()?.id, records)
        // Sem mudança, nada é reescrito: o foco do leitor de tela fica onde está.
        if (state == rendered) return
        rendered = state
        render(views, state)
    }

    private fun render(views: FragmentGarageBinding, state: GarageState) {
        views.emptyArea.isVisible = state is GarageState.Empty
        views.carsArea.isVisible = state is GarageState.Cars
        when (state) {
            GarageState.Empty -> renderOthers(views, emptyList())
            is GarageState.Cars -> {
                renderFeatured(views.featured, state.featured)
                renderOthers(views, state.others)
            }
        }
    }

    private fun renderFeatured(views: GarageFeaturedBinding, featured: FeaturedCar) {
        val car = featured.vehicle
        views.cover.show(car)
        views.name.text = car.name
        views.description.text = featured.description ?: kindAndEngine(car)
        views.more.contentDescription = getString(R.string.garage_options_spoken, car.name)
        views.more.setOnClickListener { GarageOptionsSheet.show(childFragmentManager, car.id) }
        ConsumptionViews(views.consumption, childFragmentManager).show(car, featured.consumption)

        val cutoff = featured.cutoff
        val missing = cutoff as? CarCutoff.Missing
        views.missing.isVisible = missing != null
        views.missing.text = missing?.let { getString(missingConsumptionTitle(it.types)) }
        views.fillConsumption.isVisible = missing != null
        views.fillConsumption.setOnClickListener { openForm(car.id, FormStep.CONSUMPTION) }

        showStat(views.cutoff, (cutoff as? CarCutoff.Known)?.let { Formatters.cutoff(it.ratio) })
        showStat(views.odometer, featured.odometerKm?.let { Formatters.distance(it.toDouble()) })
        showStat(views.refueled, featured.refueled?.let { Formatters.shortDate(it.date, it.showYear) })
        views.stats.isVisible = views.stats.children.any { it.isVisible }
    }

    private fun showStat(stat: StatView, value: String?) {
        stat.isVisible = value != null
        stat.value = value.orEmpty()
    }

    /** "Moto flex", "Carro a diesel". */
    private fun kindAndEngine(car: Vehicle): String {
        val text = when (car.engine) {
            EngineType.FLEX -> R.string.garage_kind_flex
            EngineType.GASOLINE -> R.string.garage_kind_gasoline
            EngineType.DIESEL -> R.string.garage_kind_diesel
        }
        return getString(text, getString(car.body.kind.nameRes))
    }

    private fun renderOthers(views: FragmentGarageBinding, cars: List<Vehicle>) {
        views.othersTitle.isVisible = cars.isNotEmpty()
        views.otherCars.removeAllViews()
        rows.keys.retainAll(cars.map { it.id }.toSet())
        cars.forEach { car ->
            val row = rows.getOrPut(car.id) { createRow(views.otherCars) }
            bindRow(row, car)
            views.otherCars.addView(row.root)
        }
    }

    private fun createRow(parent: ViewGroup): GarageRowBinding =
        GarageRowBinding.inflate(layoutInflater, parent, false).also {
            it.thumbBlock.clipToOutline = true
            ViewCompat.setScreenReaderFocusable(it.texts, true)
        }

    private fun bindRow(row: GarageRowBinding, car: Vehicle) {
        row.thumb.show(car)
        row.name.text = car.name
        row.support.text = consumptionSummary(car)
        row.use.contentDescription = getString(R.string.garage_use_spoken, car.name)
        row.use.setOnClickListener { use(car.id) }
        row.more.contentDescription = getString(R.string.garage_options_spoken, car.name)
        row.more.setOnClickListener { GarageOptionsSheet.show(childFragmentManager, car.id) }
    }

    private fun consumptionSummary(car: Vehicle): String {
        val known = car.engine.fuelTypes.mapNotNull { type ->
            val text = when (type) {
                FuelType.ETHANOL -> R.string.garage_row_ethanol
                FuelType.GASOLINE -> R.string.garage_row_gasoline
                FuelType.DIESEL -> R.string.garage_row_diesel
            }
            car.kmPerLiter(type)?.let { getString(text, Formatters.consumption(it)) }
        }
        val kind = car.body.kind
        if (known.isEmpty()) return getString(kind.choose(R.string.garage_row_none, R.string.garage_row_motorcycle_none))
        val values = known.joinToString(", ")
        // O desenho já mostra o tipo, menos quando há foto e para quem usa leitor de tela.
        return when (kind) {
            VehicleKind.CAR -> values
            VehicleKind.MOTORCYCLE -> getString(R.string.garage_row_motorcycle, values)
        }
    }
}
