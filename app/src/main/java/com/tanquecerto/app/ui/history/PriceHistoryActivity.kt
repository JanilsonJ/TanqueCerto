package com.tanquecerto.app.ui.history

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.tanquecerto.app.R
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.databinding.ActivityPriceHistoryBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.OpenOnce
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.home.CompareSheet
import com.tanquecerto.app.ui.result.ResultActivity
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.ZoneId
import java.util.concurrent.Executors

/** Como anda o preço de cada combustível e as comparações guardadas, com a opção de apagar tudo. */
class PriceHistoryActivity : AppCompatActivity() {

    /** O que veio do banco, com os nomes dos apps já resolvidos. */
    private class Loaded(
        val comparisons: List<PriceComparison>,
        val hasReadings: Boolean,
        val appNames: Map<String, String>
    )

    private lateinit var binding: ActivityPriceHistoryBinding
    private lateinit var skeleton: SkeletonController
    private val adapter = PriceHistoryAdapter(::choose)
    private val history by lazy { HistoryRepository.from(this) }
    private val vehicles by lazy { VehicleStore.from(this) }

    // Nomes de apps vêm do PackageManager, fora da thread principal.
    private val executor = Executors.newSingleThreadExecutor()
    private val subscriptions = mutableListOf<Subscription>()
    private var loading: Subscription? = null
    private val opening = OpenOnce()

    /** Nulo até a primeira leitura dar certo. */
    private var loaded: Loaded? = null
    private var fuel: Fuel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityPriceHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.price_history_title)
        fuel = savedInstanceState?.getString(KEY_FUEL)?.let(Fuel::valueOf)

        binding.root.applySystemInsets(bottom = false, drawUnderBars = false)
        listOf(binding.historyList, binding.historyEmptyArea, binding.historyErrorArea)
            .forEach { it.applySystemInsets(top = false, horizontal = false) }
        binding.header.setOnBackClickListener { finish() }
        binding.header.isActionVisible = false
        binding.header.setOnActionClickListener { PriceHistoryDeleteSheet.show(supportFragmentManager) }
        supportFragmentManager.setFragmentResultListener(PriceHistoryDeleteSheet.RESULT_DELETED, this) { _, _ ->
            AppSnackbar.show(binding.root, getString(R.string.price_history_deleted))
        }
        supportFragmentManager.setFragmentResultListener(CompareSheet.RESULT, this) { _, _ ->
            opening.open { startActivity(ResultActivity.intent(this)) }
        }
        // A rolagem salva só é aplicada quando a lista tiver chegado.
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.historyList.adapter = adapter
        binding.historyList.itemAnimator = null
        binding.historyEmpty.setOnActionClickListener { CompareSheet.show(supportFragmentManager) }
        binding.historyError.setOnActionClickListener(::load)
        skeleton = SkeletonController(
            binding.historySkeleton, binding.historyContent, binding.historyErrorArea,
            getString(R.string.price_history_loading)
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_FUEL, fuel?.name)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += history.observePriceReadings(::load)
        subscriptions += vehicles.observe(::render)
        // Com o app aberto por dias, o prazo dos preços também vence. O histórico atende em ordem.
        history.deleteExpiredPriceReadings(System.currentTimeMillis())
        load()
    }

    override fun onResume() {
        super.onResume()
        opening.release()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroy() {
        loading?.cancel()
        skeleton.cancel()
        executor.shutdown()
        super.onDestroy()
    }

    /** O histórico inteiro: as leituras da média por app também são apagadas daqui. */
    private fun load() {
        if (loaded == null) skeleton.showLoading()
        loading?.cancel()
        loading = history.loadEverything { result ->
            when (result) {
                is HistoryResult.Success -> nameApps(result.value)
                // Uma recarga que falha mantém a lista que já está na tela.
                is HistoryResult.Failure -> if (loaded == null) skeleton.showError()
            }
        }
    }

    private fun nameApps(snapshot: HistorySnapshot) {
        executor.execute {
            val names = snapshot.comparisons.mapNotNull { it.appPackage }.distinct()
                .mapNotNull { app -> MonitoredApps.label(this, app)?.let { app to it } }
                .toMap()
            runOnUiThread {
                if (!isDestroyed) show(Loaded(snapshot.comparisons, snapshot.priceReadings.isNotEmpty(), names))
            }
        }
    }

    private fun show(result: Loaded) {
        val first = loaded == null
        loaded = result
        render()
        if (first) skeleton.showContent()
    }

    private fun choose(chosen: Fuel) {
        fuel = chosen
        render()
    }

    private fun render() {
        val stored = loaded ?: return
        val state = priceHistoryState(
            PriceHistoryInput(
                comparisons = stored.comparisons,
                hasReadings = stored.hasReadings,
                appNames = stored.appNames,
                vehicle = vehicles.getSelectedVehicle(),
                fuel = fuel,
                nowMillis = System.currentTimeMillis(),
                zone = ZoneId.systemDefault()
            )
        )
        binding.header.isActionVisible = state.canDelete
        binding.historyEmptyArea.isVisible = state is PriceHistoryState.Empty
        binding.historyList.isVisible = state is PriceHistoryState.Prices
        adapter.submitList(
            when (state) {
                is PriceHistoryState.Empty -> emptyList()
                is PriceHistoryState.Prices -> state.items()
            }
        )
    }

    companion object {
        private const val KEY_FUEL = "fuel"

        fun intent(context: Context) = Intent(context, PriceHistoryActivity::class.java)
    }
}
