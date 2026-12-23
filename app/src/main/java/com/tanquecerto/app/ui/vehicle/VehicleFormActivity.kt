package com.tanquecerto.app.ui.vehicle

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.os.BundleCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleCodec
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.catalog.CatalogRepository
import com.tanquecerto.app.data.catalog.LoadedCatalog
import com.tanquecerto.app.databinding.ActivityVehicleFormBinding
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.choose
import java.util.UUID
import java.util.concurrent.Executors

sealed interface CatalogState {
    data object Loading : CatalogState
    data class Ready(val loaded: LoadedCatalog) : CatalogState
    data object Failed : CatalogState
}

/**
 * Cadastro e edição do veículo. Guarda o [VehicleDraft], cuida da navegação entre os passos, da cópia
 * da foto e da gravação; cada passo é um [StepFragment] que só desenha o rascunho.
 */
class VehicleFormActivity : AppCompatActivity() {
    private lateinit var binding: ActivityVehicleFormBinding
    private val store by lazy { VehicleStore.from(this) }
    private val images by lazy { VehicleImages.from(this) }
    private val imageExecutor = Executors.newSingleThreadExecutor()
    private var importGeneration = 0
    private var counted = false

    lateinit var draft: VehicleDraft
        private set

    /** O carro como estava quando o cadastro abriu; `null` no cadastro de um novo. */
    var original: Vehicle? = null
        private set

    var catalog: CatalogState = CatalogState.Loading
        private set

    /** A gravação falhou: a mensagem fica junto do botão até a próxima tentativa. */
    var saveFailed = false
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_TanqueCerto)
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_ID)
        val stored = id?.let { wanted -> store.getVehicles().firstOrNull { it.id == wanted } }
        if (id != null && stored == null) {
            finish()
            return
        }
        // Depois de recriada, a comparação é com o carro que a pessoa viu, não com o de agora.
        original = savedInstanceState?.getString(KEY_OPENED)?.let { VehicleCodec.decode(it, null) } ?: stored
        draft = savedInstanceState?.let { BundleCompat.getSerializable(it, KEY_DRAFT, VehicleDraft::class.java) }
            ?: initialDraft()
        saveFailed = savedInstanceState?.getBoolean(KEY_SAVE_FAILED) == true

        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Sem isto o teclado não vira inset nas versões antigas e cobriria o botão.
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        binding = ActivityVehicleFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemInsets(drawUnderBars = false)
        binding.formHeader.setOnBackClickListener(::navigateBack)
        onBackPressedDispatcher.addCallback(this) { navigateBack() }
        listenToSheets()
        showStep()

        // Com outro cadastro aberto, as fotos dele ainda não estão em carro nenhum. Na thread
        // principal, a limpeza não se cruza com uma gravação.
        if (savedInstanceState == null && openForms == 0) images.sweep(store.storedText())
        openForms++
        counted = true
        draft.importing?.let { startImport(it.toUri()) }
        loadCatalog()
    }

    private fun initialDraft(): VehicleDraft {
        val step = intent.getStringExtra(EXTRA_STEP)?.let(FormStep::valueOf)
        val car = original ?: return newDraft(UUID.randomUUID().toString(), step)
        return editDraft(car, step)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::draft.isInitialized) return
        outState.putSerializable(KEY_DRAFT, draft)
        outState.putBoolean(KEY_SAVE_FAILED, saveFailed)
        original?.let { outState.putString(KEY_OPENED, VehicleCodec.encode(it)) }
    }

    override fun onDestroy() {
        if (counted) openForms--
        if (isFinishing && ::draft.isInitialized) images.discard(draft.photoPath)
        // shutdown, e não shutdownNow: a cópia em andamento termina e é apagada por quem a pediu.
        imageExecutor.shutdown()
        super.onDestroy()
    }

    /** Muda o rascunho sem trocar de passo; quem chama redesenha o que precisar. */
    fun update(change: (VehicleDraft) -> VehicleDraft) {
        draft = change(draft)
    }

    fun goTo(next: VehicleDraft) {
        draft = next
        saveFailed = false
        WindowCompat.getInsetsController(window, binding.root).hide(WindowInsetsCompat.Type.ime())
        showStep()
    }

    private fun showStep() {
        val step = draft.step
        val title = getString(
            when (step) {
                FormStep.MODEL -> R.string.vehicle_title_model
                FormStep.CONSUMPTION -> R.string.vehicle_title_consumption
                FormStep.APPEARANCE -> R.string.vehicle_title_appearance
            }
        )
        val number = step.ordinal + 1
        binding.formHeader.title = title
        // O leitor de tela lê o título da janela ao abrir.
        setTitle(title)
        binding.formHeader.step =
            if (draft.only == null) getString(R.string.vehicle_step, number, FormStep.entries.size) else null
        binding.formProgress.isVisible = draft.only == null
        binding.formProgress.currentStep = number
        // O leitor de tela anuncia a troca de passo.
        ViewCompat.setAccessibilityPaneTitle(binding.formContainer, title)
        if (supportFragmentManager.findFragmentByTag(step.name) == null) {
            val fragment = when (step) {
                FormStep.MODEL -> ModelStepFragment()
                FormStep.CONSUMPTION -> ConsumptionStepFragment()
                FormStep.APPEARANCE -> AppearanceStepFragment()
            }
            supportFragmentManager.beginTransaction()
                .replace(R.id.formContainer, fragment, step.name)
                .commit()
        }
    }

    private fun renderStep() {
        val fragment = supportFragmentManager.findFragmentByTag(draft.step.name) as? StepFragment ?: return
        if (fragment.view != null) fragment.render()
    }

    private fun navigateBack() {
        val previous = draft.back()
        if (previous != null) {
            goTo(previous)
            renderStep()
            return
        }
        draft = draft.copy(savePending = false)
        if (draft.hasChanges(original)) confirmDiscard() else finish()
    }

    // Catálogo

    fun loadCatalog() {
        val ready = CatalogRepository.peek()
        if (ready != null) {
            onCatalog(CatalogState.Ready(ready))
            return
        }
        onCatalog(CatalogState.Loading)
        val appContext = applicationContext
        catalogExecutor.execute {
            val state = try {
                CatalogState.Ready(CatalogRepository.loadIndexed(appContext))
            } catch (error: IllegalStateException) {
                Log.e(LOG_TAG, "Falha ao carregar o catálogo", error)
                CatalogState.Failed
            }
            runOnUiThread { if (!isDestroyed) onCatalog(state) }
        }
    }

    private fun onCatalog(state: CatalogState) {
        catalog = state
        val car = original
        if (state is CatalogState.Ready && car != null && draft.entry == null && !draft.manual) {
            draft = draft.copy(entry = findEntry(state.loaded.catalog.entries, car))
        }
        renderStep()
    }

    // Foto

    fun importPhoto(uri: Uri) {
        draft = draft.copy(importing = uri.toString(), photoProblem = null, photoSelected = true)
        renderStep()
        startImport(uri)
    }

    fun removePhoto() {
        images.discard(draft.photoPath)
        draft = draft.copy(photoPath = null, photoProblem = null)
        renderStep()
    }

    private fun startImport(uri: Uri) {
        val generation = ++importGeneration
        imageExecutor.execute {
            val path = images.import(uri)
            runOnUiThread {
                // Tela encerrada ou recriada, ou escolha substituída: a cópia não tem dono.
                if (isFinishing || isDestroyed || generation != importGeneration) {
                    images.discard(path)
                    return@runOnUiThread
                }
                onImported(path)
            }
        }
    }

    private fun onImported(path: String?) {
        val saveNow = draft.savePending && path != null
        if (path != null) images.discard(draft.photoPath)
        draft = draft.copy(
            photoPath = path ?: draft.photoPath,
            importing = null,
            photoProblem = if (path == null) PhotoProblem.UNREADABLE else null,
            savePending = false
        )
        renderStep()
        // Os campos podem ter mudado enquanto a foto era copiada: valida de novo.
        if (saveNow) (supportFragmentManager.findFragmentByTag(draft.step.name) as? AppearanceStepFragment)?.submit()
    }

    // Gravação

    /** Chamado com os campos já validados. Com a foto ainda sendo copiada, grava quando ela chegar. */
    fun requestSave() {
        saveFailed = false
        val waitsForPhoto = draft.photoSelected && draft.only != FormStep.CONSUMPTION
        if (draft.importing != null && waitsForPhoto) {
            draft = draft.copy(savePending = true)
            renderStep()
            return
        }
        draft = draft.copy(savePending = false)
        save()
    }

    private fun save() {
        when (val result = saveVehicle(draft, original, store, images)) {
            is SaveResult.Saved -> {
                draft = draft.copy(photoPath = result.car.photoPath)
                SavedNotice.announce(
                    application,
                    if (original == null) getString(R.string.vehicle_saved_and_selected, result.car.name)
                    else getString(R.string.vehicle_saved)
                )
                finish()
            }
            SaveResult.Gone -> {
                SavedNotice.announce(application, getString(R.string.vehicle_gone))
                finish()
            }
            SaveResult.PhotoLost -> {
                draft = draft.copy(photoPath = original?.photoPath, photoProblem = PhotoProblem.LOST)
                renderStep()
            }
            is SaveResult.Failed -> {
                draft = draft.copy(photoPath = result.photoPath)
                saveFailed = true
                renderStep()
            }
        }
    }

    // Gavetas

    fun askUsage(usage: UsageProfile) {
        val name = getString(
            when (usage) {
                UsageProfile.CITY -> R.string.vehicle_usage_city_spoken
                UsageProfile.MIXED -> R.string.vehicle_usage_mixed_spoken
                UsageProfile.ROAD -> R.string.vehicle_usage_road_spoken
            }
        )
        VehicleChoiceSheet.show(
            supportFragmentManager,
            SHEET_USAGE,
            title = getString(R.string.vehicle_usage_question, name),
            message = getString(
                if (draft.overwritesUntouchedValues) R.string.vehicle_usage_question_saved
                else R.string.vehicle_usage_question_text
            ),
            primary = getString(R.string.vehicle_usage_apply),
            secondary = getString(R.string.vehicle_usage_keep),
            argument = usage.name
        )
    }

    private fun confirmDiscard() {
        val editing = draft.editing
        VehicleChoiceSheet.show(
            supportFragmentManager,
            SHEET_DISCARD,
            title = getString(
                if (editing) R.string.vehicle_discard_edit_title
                else draft.body.kind.choose(R.string.vehicle_discard_title, R.string.vehicle_discard_title_motorcycle)
            ),
            message = getString(
                if (editing) R.string.vehicle_discard_edit_text else R.string.vehicle_discard_text
            ),
            primary = getString(if (editing) R.string.vehicle_keep_editing else R.string.vehicle_keep_registering),
            secondary = getString(R.string.vehicle_discard)
        )
    }

    private fun listenToSheets() {
        supportFragmentManager.setFragmentResultListener(SHEET_DISCARD, this) { _, result ->
            if (!VehicleChoiceSheet.choseFirst(result)) finish()
        }
        supportFragmentManager.setFragmentResultListener(SHEET_USAGE, this) { _, result ->
            if (VehicleChoiceSheet.choseFirst(result)) {
                val usage = UsageProfile.valueOf(requireNotNull(VehicleChoiceSheet.argument(result)))
                draft = draft.applyUsage(usage)
                renderStep()
            }
        }
    }

    companion object {
        private const val EXTRA_ID = "vehicle_id"
        private const val EXTRA_STEP = "step"
        private const val KEY_DRAFT = "draft"
        private const val KEY_SAVE_FAILED = "save_failed"
        private const val KEY_OPENED = "opened"
        private const val SHEET_DISCARD = "vehicle_discard"
        private const val SHEET_USAGE = "vehicle_usage"
        private const val LOG_TAG = "TanqueCerto"

        /** Cadastros vivos no processo: enquanto há um, as fotos sem carro podem ser dele. */
        private var openForms = 0

        /** Do processo: o catálogo é lido uma vez e sobrevive à tela. */
        private val catalogExecutor = Executors.newSingleThreadExecutor()

        /**
         * Sem [vehicleId], cadastra um carro novo; com [FormStep.CONSUMPTION], já no consumo à mão.
         * Com ele, edita; [step] abre só a parte que a pessoa quer mudar.
         */
        fun intent(context: Context, vehicleId: String? = null, step: FormStep? = null): Intent =
            Intent(context, VehicleFormActivity::class.java)
                .putExtra(EXTRA_ID, vehicleId)
                .putExtra(EXTRA_STEP, step?.name)
    }
}
