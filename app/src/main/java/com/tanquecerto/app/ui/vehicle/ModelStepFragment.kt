package com.tanquecerto.app.ui.vehicle

import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.LoadedCatalog
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.databinding.VehicleStepModelBinding
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleKind
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.VehicleDrawable
import com.tanquecerto.app.ui.common.nameRes
import java.util.concurrent.Executors

/**
 * Passo 1: carro ou moto e, para o carro, achar a versão na tabela do Inmetro, por marca ou por busca.
 * A moto não está na tabela e segue direto para o consumo.
 */
class ModelStepFragment : StepFragment() {
    private var binding: VehicleStepModelBinding? = null
    private var skeleton: SkeletonController? = null
    private var loading = false

    /** Cada pedido tem um número: resultado que chega depois de outro pedido é descartado. */
    private var request = 0
    private var shown: SearchInput? = null
    private var pendingSearch: Runnable? = null

    private val adapter = SearchAdapter(::open, ::pick, ::filter)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        VehicleStepModelBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        views.modelList.layoutManager = LinearLayoutManager(view.context)
        views.modelList.adapter = adapter
        views.modelList.itemAnimator = null
        ViewCompat.setAccessibilityHeading(views.skeletonHeading, true)
        views.motorcycleState.setIllustration(motorcycle(view))
        skeleton = SkeletonController(
            views.modelSkeleton,
            views.modelContent,
            views.modelFailed,
            getString(R.string.vehicle_loading_cars)
        )
        loading = false
        shown = null
    }

    /** O tamanho vem da camada: o desenho sozinho teria o de uma miniatura. */
    private fun motorcycle(view: View): Drawable =
        LayerDrawable(arrayOf(VehicleDrawable(view.context, VehicleKind.MOTORCYCLE.defaultBody, CarColor.RED))).apply {
            setLayerSize(
                0,
                resources.getDimensionPixelSize(R.dimen.vehicle_motorcycle_width),
                resources.getDimensionPixelSize(R.dimen.vehicle_motorcycle_height)
            )
        }

    override fun onSaveInstanceState(outState: Bundle) {
        rememberScroll()
        super.onSaveInstanceState(outState)
    }

    private fun rememberScroll() {
        val input = shown ?: return
        val list = binding?.modelList ?: return
        val layout = list.layoutManager as? LinearLayoutManager ?: return
        val position = layout.findFirstVisibleItemPosition()
        val first = layout.findViewByPosition(position) ?: return
        form.update { it.copy(listScroll = ListScroll(input, position, first.top - list.paddingTop)) }
    }

    override fun onDestroyView() {
        rememberScroll()
        cancelPendingSearch()
        skeleton?.cancel()
        skeleton = null
        binding = null
        request++
        super.onDestroyView()
    }

    override fun bind() {
        val views = requireNotNull(binding)
        views.kind.setOptions(VehicleKind.entries.map { getString(it.nameRes) })
        views.kind.onSelectionChange = { index ->
            hideKeyboard()
            form.update { it.withKind(VehicleKind.entries[index]) }
            render()
        }
        views.searchField.text = form.draft.query
        views.searchField.editText.doAfterTextChanged { onTyped(views.searchField.text) }
        views.searchField.editText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) hideKeyboard()
            action == EditorInfo.IME_ACTION_SEARCH
        }
        val manual = View.OnClickListener { form.goTo(form.draft.chooseManual(form.original)) }
        views.manualButton.setOnClickListener(manual)
        views.manualPrimaryButton.setOnClickListener(manual)
        views.modelFailedState.setOnActionClickListener { form.loadCatalog() }
    }

    override fun render() {
        val views = binding ?: return
        val kind = form.draft.body.kind
        views.kind.isVisible = form.draft.choosesKind
        views.kind.selectedIndex = kind.ordinal
        views.carSearch.isVisible = kind == VehicleKind.CAR
        views.motorcycleIntro.isVisible = kind == VehicleKind.MOTORCYCLE
        when (kind) {
            VehicleKind.CAR -> renderSearch(views)
            VehicleKind.MOTORCYCLE -> {
                // Um resultado que chegasse agora mexeria nos botões.
                cancelPendingSearch()
                request++
                setManualAsPrimary(true)
            }
        }
    }

    private fun renderSearch(views: VehicleStepModelBinding) {
        // O campo só diverge do rascunho quando o "voltar" limpa a busca.
        if (views.searchField.text != form.draft.query) views.searchField.text = form.draft.query
        views.skeletonHeading.isVisible = form.draft.query.isBlank()
        when (val state = form.catalog) {
            CatalogState.Loading -> {
                setManualAsPrimary(false)
                if (!loading) {
                    loading = true
                    skeleton?.showLoading()
                }
            }
            CatalogState.Failed -> {
                loading = false
                setManualAsPrimary(false)
                skeleton?.showError()
            }
            is CatalogState.Ready -> search(state.loaded)
        }
    }

    private fun onTyped(text: String) {
        if (text == form.draft.query) return
        form.update { it.copy(query = text, browseBrand = null, browseModel = null, browseYear = null) }
        cancelPendingSearch()
        // Espera a pessoa parar de digitar; sem catálogo ainda, a busca sai quando ele chegar.
        val search = Runnable { render() }
        pendingSearch = search
        binding?.root?.postDelayed(search, TYPING_PAUSE_MILLIS)
    }

    private fun cancelPendingSearch() {
        pendingSearch?.let { binding?.root?.removeCallbacks(it) }
        pendingSearch = null
    }

    private fun search(loaded: LoadedCatalog) {
        cancelPendingSearch()
        val input = form.draft.searchInput
        val number = ++request
        searcher.execute {
            val content = searchContent(loaded, input)
            binding?.root?.post { if (number == request) show(input, content) }
        }
    }

    private fun show(input: SearchInput, content: SearchContent) {
        val views = binding ?: return
        val noResult = content as? SearchContent.NoResult
        views.noResultScroll.isVisible = noResult != null
        views.modelList.isVisible = noResult == null
        if (noResult != null) {
            views.noResult.setContent(
                getString(R.string.vehicle_no_result_title, noResult.query),
                getString(R.string.vehicle_no_result_text, noResult.editions.first, noResult.editions.last)
            )
        }
        setManualAsPrimary(noResult != null)
        val moved = shown != input
        // Lista recriada com o mesmo conteúdo (volta do passo 2, rotação): fica onde estava.
        val restore = form.draft.listScroll?.takeIf { shown == null && it.input == input }
        shown = input
        adapter.submitList(rows(content)) {
            val layout = binding?.modelList?.layoutManager as? LinearLayoutManager ?: return@submitList
            if (restore != null) layout.scrollToPositionWithOffset(restore.position, restore.offset)
            else if (moved) layout.scrollToPosition(0)
        }
        loading = false
        skeleton?.showContent()
    }

    private fun setManualAsPrimary(primary: Boolean) {
        val views = binding ?: return
        views.manualPrimaryButton.isVisible = primary
        views.manualButton.isVisible = !primary
    }

    private fun open(choice: SearchRow.Choice) {
        hideKeyboard()
        form.update { it.copy(browseBrand = choice.brand, browseModel = choice.model, browseYear = choice.year) }
        render()
    }

    private fun filter(transmission: Transmission?) {
        form.update { it.copy(filter = transmission) }
        render()
    }

    private fun pick(entry: CatalogEntry) {
        form.goTo(form.draft.pickEntry(entry))
    }

    private fun hideKeyboard() {
        val views = binding ?: return
        WindowCompat.getInsetsController(requireActivity().window, views.root).hide(WindowInsetsCompat.Type.ime())
    }

    private fun rows(content: SearchContent): List<SearchRow> = when (content) {
        is SearchContent.Brands -> listOf(SearchRow.Heading(getString(R.string.vehicle_choose_brand))) +
            content.brands.mapIndexed { index, brand ->
                choice(brand, null, brand, null, null, index, content.brands.size)
            }
        is SearchContent.Models ->
            listOf(SearchRow.Heading(getString(R.string.vehicle_choose_model, content.brand))) +
                content.models.mapIndexed { index, model ->
                    choice(model, null, content.brand, model, null, index, content.models.size)
                }
        is SearchContent.Years ->
            listOf(SearchRow.Heading(getString(R.string.vehicle_choose_year, content.model))) +
                content.years.mapIndexed { index, year ->
                    choice(year, null, content.brand, content.model, year, index, content.years.size)
                }
        is SearchContent.Results -> buildList {
            add(SearchRow.Heading(getString(R.string.vehicle_choose_model_year)))
            content.cars.forEachIndexed { index, car ->
                val title = getString(R.string.vehicle_model_year, car.model, car.year)
                add(choice(title, car.brand, car.brand, car.model, car.year, index, content.cars.size))
            }
            if (content.truncated) add(SearchRow.Heading(getString(R.string.vehicle_refine, MAX_RESULTS)))
        }
        is SearchContent.Versions -> buildList {
            if (content.canFilter) add(SearchRow.Filters(TRANSMISSION_FILTERS.indexOf(content.filter)))
            content.groups.forEach { addAll(versionRows(it)) }
        }
        is SearchContent.NoResult -> emptyList()
    }

    private fun choice(
        title: String,
        subtitle: String?,
        brand: String,
        model: String?,
        year: String?,
        index: Int,
        count: Int
    ) = SearchRow.Choice(title, subtitle, brand, model, year, first = index == 0, last = index == count - 1)

    private fun versionRows(group: VersionGroup): List<SearchRow> {
        val count = group.entries.size
        val heading = resources.getQuantityString(
            R.plurals.vehicle_versions_heading, count, count, group.car.model, group.car.year
        )
        val texts = group.entries.map { entry ->
            val title = VersionDetails.title(entry.version)
            title.name to details(entry, title.turbo)
        }
        // Cortado o motor, duas versões podem ficar iguais: aí vale o nome inteiro da tabela.
        val repeated = texts.groupingBy { it }.eachCount()
        return listOf(SearchRow.Heading(heading)) + group.entries.mapIndexed { index, entry ->
            val (name, details) = texts[index]
            SearchRow.Version(
                entry = entry,
                title = if (repeated.getValue(texts[index]) > 1) entry.version else name,
                details = details,
                ethanol = Formatters.consumption(entry.ethanolCity),
                gasoline = Formatters.consumption(entry.gasolineCity),
                first = index == 0,
                last = index == count - 1
            )
        }
    }

    /** "1.0 turbo, manual de 6 marchas". O que a versão não diz fica de fora. */
    private fun details(entry: CatalogEntry, turbo: Boolean): String {
        val parsed = VersionDetails.parse(entry.version)
        val engine = parsed.engineLiters?.let {
            if (turbo) getString(R.string.vehicle_engine_turbo, it.toString()) else it.toString()
        }
        val gears = parsed.gears
        val transmission = when (parsed.transmission) {
            Transmission.MANUAL ->
                if (gears == null) getString(R.string.vehicle_manual)
                else resources.getQuantityString(R.plurals.vehicle_manual_gears, gears, gears)
            Transmission.AUTOMATIC ->
                if (gears == null) getString(R.string.vehicle_automatic)
                else getString(R.string.vehicle_automatic_gears, gears)
            null -> null
        }
        return listOfNotNull(engine, transmission).joinToString(", ")
    }

    private companion object {
        const val TYPING_PAUSE_MILLIS = 150L

        /** Do processo: o índice é imutável e uma thread basta. */
        val searcher = Executors.newSingleThreadExecutor()
    }
}
