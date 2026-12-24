package com.tanquecerto.app.ui.result

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.databinding.ActivityResultBinding
import com.tanquecerto.app.domain.costs
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.OpenOnce
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.expenses.RefuelOutcome
import com.tanquecerto.app.ui.expenses.refuelPrefill
import com.tanquecerto.app.ui.home.CompareSheet
import com.tanquecerto.app.ui.home.HowSheet
import com.tanquecerto.app.ui.settings.MonitoredApps
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.time.ZoneId
import java.util.concurrent.Executors

/** Resultado da última comparação. Acompanha o carro em uso, os preços e o histórico enquanto aberta. */
class ResultActivity : AppCompatActivity() {
    private lateinit var binding: ActivityResultBinding
    private lateinit var content: ResultContent
    private var rendered: ResultState? = null
    private val subscriptions = mutableListOf<Subscription>()

    private val opening = OpenOnce()
    private val refuelForm = registerForActivityResult(RefuelActivity.Contract(), ::onRefuelClosed)

    private val vehicles by lazy { VehicleStore.from(this) }
    private val readings by lazy { LastReadingStore.from(this) }
    private val history by lazy { HistoryRepository.from(this) }

    /** Os preços já lidos no app [pastPricesOf]; nulo até chegarem do banco. */
    private var pastPrices: List<PriceReading>? = null
    private var pastPricesOf: String? = null
    private var pastPricesRequest: Subscription? = null

    /** As comparações guardadas, pedidas para a leitura [comparisonsOf]; nulo até chegarem do banco. */
    private var comparisons: List<PriceComparison>? = null
    private var comparisonsOf: LastReading? = null
    private var comparisonsRequest: Subscription? = null

    // O nome do app vem do PackageManager, fora da thread principal; fica para a próxima pintura.
    private val executor = Executors.newSingleThreadExecutor()
    private var appName: String? = null
    private var appNameOf: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityResultBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.result_title)
        binding.root.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.resultScroll.applySystemInsets(top = false, horizontal = false)
        content = ResultContent(binding)
        setUpActions()
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        refresh()
        if (savedInstanceState == null) openRequested(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        CompareSheet.dismissOpen(supportFragmentManager, keepsThis = intent.asksToCompare)
        // Com outros preços, a resposta é outra, e ela fica no alto.
        binding.resultScroll.scrollTo(0, 0)
        openRequested(intent)
    }

    private fun openRequested(intent: Intent) {
        if (intent.asksToCompare) changePrices()
    }

    private val Intent.asksToCompare: Boolean get() = getBooleanExtra(EXTRA_COMPARE, false)

    override fun onStart() {
        super.onStart()
        subscriptions += vehicles.observe(::refresh)
        subscriptions += readings.observe(::load)
        subscriptions += history.observePriceReadings(::loadHistory)
        // O widget e as outras telas podem ter gravado com esta parada, e o dia pode ter virado.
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
        pastPricesRequest?.cancel()
        comparisonsRequest?.cancel()
        executor.shutdown()
        super.onDestroy()
    }

    private fun setUpActions() {
        binding.resultHeader.setOnBackClickListener { finish() }
        binding.resultEmpty.setOnActionClickListener(::changePrices)
        binding.resultChange.setOnClickListener { changePrices() }
        binding.resultHow.setOnClickListener { HowSheet.show(supportFragmentManager) }
        binding.resultNext.setOnClickListener {
            val state = rendered as? ResultState.Comparing ?: return@setOnClickListener
            when (state.nextStep) {
                NextStep.REFUEL -> openRefuel(state)
                NextStep.REGISTER_CAR -> startActivity(VehicleFormActivity.intent(this))
                NextStep.COMPLETE_PRICES -> changePrices()
                NextStep.FILL_CONSUMPTION ->
                    startActivity(VehicleFormActivity.intent(this, state.carId, FormStep.CONSUMPTION))
            }
        }
    }

    /** O aviso de que a gaveta terminou não interessa aqui: a tela já acompanha a última leitura. */
    private fun changePrices() = CompareSheet.show(supportFragmentManager)

    private fun openRefuel(state: ResultState.Comparing) {
        val carId = state.carId ?: return
        opening.open { refuelForm.launch(RefuelActivity.newIntent(this, refuelPrefill(carId, state.comparison.costs))) }
    }

    private fun onRefuelClosed(outcome: RefuelOutcome?) {
        when (outcome) {
            // Daqui só se abre um registro novo, que não tem o que excluir.
            null, is RefuelOutcome.Deleted -> Unit
            is RefuelOutcome.Saved -> AppSnackbar.show(binding.root, getString(R.string.expenses_saved))
        }
    }

    private fun load() {
        loadAppName()
        loadHistory()
        refresh()
    }

    private fun loadAppName() {
        val source = readings.get()?.appPackage ?: return
        executor.execute {
            val name = MonitoredApps.label(applicationContext, source)
            runOnUiThread {
                if (!isDestroyed) {
                    appName = name
                    appNameOf = source
                    refresh()
                }
            }
        }
    }

    private fun loadHistory() {
        val reading = readings.get()
        loadPastPrices(reading?.appPackage)
        loadComparisons(reading)
    }

    private fun loadPastPrices(from: String?) {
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
                // Já foi registrada; sem o histórico, a tela só não diz se o preço está bom.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    private fun loadComparisons(reading: LastReading?) {
        comparisonsRequest?.cancel()
        // As de antes não têm a leitura nova: por um instante, a tela diria que ela não foi guardada.
        if (reading != comparisonsOf) comparisons = null
        comparisonsOf = reading
        comparisonsRequest = history.loadComparisons { result ->
            when (result) {
                is HistoryResult.Success -> {
                    comparisons = result.value
                    refresh()
                }
                // Já foi registrada; sem o histórico, a tela não afirma que a comparação foi guardada.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    private fun refresh() {
        val reading = readings.get()
        val state = resultState(
            ResultInput(
                car = vehicles.getSelectedVehicle(),
                reading = reading,
                readingAppName = appName.takeIf { reading?.appPackage == appNameOf },
                pastPrices = pastPrices.takeIf { reading?.appPackage == pastPricesOf },
                comparisons = comparisons.takeIf { reading == comparisonsOf },
                nowMillis = System.currentTimeMillis(),
                zone = ZoneId.systemDefault()
            )
        )
        // Sem mudança, nada é reescrito: o leitor de tela não repete o resultado.
        if (state == rendered) return
        rendered = state
        content.show(state)
    }

    companion object {
        private const val EXTRA_COMPARE = "compare"

        /** Mostra a última leitura, que já precisa estar gravada. */
        fun intent(context: Context): Intent = Intent(context, ResultActivity::class.java)

        /** Abre já com os campos de preço por cima. */
        fun compareIntent(context: Context): Intent = intent(context).putExtra(EXTRA_COMPARE, true)
    }
}
