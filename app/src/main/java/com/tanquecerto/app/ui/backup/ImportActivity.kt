package com.tanquecerto.app.ui.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.databinding.ActivityImportBinding
import com.tanquecerto.app.databinding.BackupConflictBinding
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.VehicleConflict
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.main.MainActivity
import java.util.UUID

/**
 * Confere um arquivo antes de gravar qualquer coisa. Abre pelas Configurações ou por outro app, que
 * pode mandar qualquer coisa: a tela só age depois do toque da pessoa.
 */
class ImportActivity : AppCompatActivity() {
    private lateinit var binding: ActivityImportBinding
    private lateinit var skeleton: SkeletonController
    private lateinit var key: String
    private var subscription: Subscription? = null
    private var mode = ImportMode.MERGE
    private val choices = mutableMapOf<String, ConflictChoice>()

    /** Preenchido só quando o processo morreu depois de gravar: não há por que ler o arquivo de novo. */
    private var finished: ImportFinish? = null
    private var session: ImportSession? = null

    private val picker = registerForActivityResult(OpenBackup()) { uri -> if (uri != null) reopen(uri) }
    private val holdWhileWriting by lazy { onBackPressedDispatcher.addCallback(this, enabled = false) {} }

    /** Os conflitos que já têm linha, para a escolha não recriar as views. */
    private var conflictViews: Map<VehicleConflict, BackupConflictBinding> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityImportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.backup_import_title)
        restore(savedInstanceState)
        applyInsets()
        setUpActions()
        skeleton = SkeletonController(
            binding.importSkeleton, binding.importScroll, binding.importMessageArea,
            getString(R.string.backup_reading), getString(R.string.backup_read)
        )
        if (finished == null) session = ImportSessions.find(this, key, intent.data)
    }

    override fun onStart() {
        super.onStart()
        subscription = session?.observe(::render)
        render()
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        super.onStop()
    }

    override fun onDestroy() {
        skeleton.cancel()
        if (isFinishing) ImportSessions.close(key)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_SESSION, key)
        outState.putString(KEY_MODE, mode.name)
        outState.putStringArrayList(KEY_CHOICES, ArrayList(choices.flatMap { (id, choice) -> listOf(id, choice.name) }))
        outState.putString(KEY_FINISHED, (finished ?: (session?.stage as? ImportStage.Finished)?.result)?.name)
        super.onSaveInstanceState(outState)
    }

    private fun restore(state: Bundle?) {
        key = state?.getString(KEY_SESSION) ?: UUID.randomUUID().toString()
        state?.getString(KEY_MODE)?.let { mode = ImportMode.valueOf(it) }
        state?.getStringArrayList(KEY_CHOICES)?.chunked(2)
            ?.forEach { (id, choice) -> choices[id] = ConflictChoice.valueOf(choice) }
        finished = state?.getString(KEY_FINISHED)?.let(ImportFinish::valueOf)
    }

    private fun applyInsets() {
        binding.root.applySystemInsets(bottom = false, drawUnderBars = false)
        listOf(binding.importScroll, binding.importMessageArea)
            .forEach { it.applySystemInsets(top = false, horizontal = false) }
    }

    private fun setUpActions() {
        binding.importHeader.setOnBackClickListener { onBackPressedDispatcher.onBackPressed() }
        listOf(binding.importFileSection, binding.importModeSection, binding.importConflictsSection)
            .forEach { ViewCompat.setAccessibilityHeading(it, true) }
        binding.importMode.onSelectionChange = { index ->
            mode = ImportMode.entries[index]
            render()
        }
        listOf(binding.importConfirm, binding.importReplace).forEach { button ->
            button.setOnClickListener { session?.confirm(mode, choices) }
        }
        binding.importMessage.setOnSecondaryActionClickListener { finish() }
    }

    private fun render() {
        val screen = finished?.let(ImportScreen::Finished)
            ?: importScreen(requireNotNull(session).stage, mode, choices)
        holdWhileWriting.isEnabled = false
        when (screen) {
            ImportScreen.Loading -> skeleton.showLoading()
            is ImportScreen.Refused -> showRefusal(screen.refusal)
            is ImportScreen.Full -> showFull(screen)
            is ImportScreen.SharedVehicle -> showShared(screen)
            is ImportScreen.Finished -> showFinished(screen.result)
        }
    }

    private fun showFull(screen: ImportScreen.Full) {
        binding.importDate.subtitle = fileMoment(screen.createdAtMillis)
        binding.importVehicles.title = vehicleCount(screen.vehicleNames.size)
        binding.importVehicles.subtitle = screen.vehicleNames.joinToString(", ")
        binding.importHistory.isVisible = true
        binding.importHistory.title = refuelCount(screen.refuels)
        binding.importHistory.subtitle =
            listOf(priceCount(screen.priceReadings), comparisonCount(screen.comparisons)).joinToString("\n")

        binding.importModeSection.isVisible = screen.asksMode
        binding.importMode.isVisible = screen.asksMode
        binding.importMode.selectedIndex = screen.mode.ordinal
        binding.importMode.isEnabled = !screen.busy
        binding.importExplanation.setText(
            when {
                !screen.asksMode -> R.string.backup_into_empty_app
                screen.mode == ImportMode.MERGE -> R.string.backup_merge_hint
                else -> R.string.backup_replace_hint
            }
        )
        showConflicts(screen.conflicts, screen.busy)
        binding.importErased.isVisible = screen.erased != null
        binding.importErased.text = screen.erased?.let(::erasedText)
        showConfirmation(
            if (screen.asksMode) R.string.backup_merge_confirm else R.string.backup_restore_confirm,
            erases = screen.erased != null,
            screen.notice,
            screen.busy
        )
    }

    private fun showShared(screen: ImportScreen.SharedVehicle) {
        binding.importDate.subtitle = fileMoment(screen.createdAtMillis)
        binding.importVehicles.title = screen.vehicle.name
        binding.importVehicles.subtitle = vehicleSummary(screen.vehicle, hasPhoto = false)
        binding.importHistory.isVisible = false
        binding.importModeSection.isVisible = false
        binding.importMode.isVisible = false
        binding.importExplanation.setText(R.string.backup_shared_hint)
        showConflicts(emptyList(), screen.busy)
        binding.importErased.isVisible = false
        showConfirmation(R.string.backup_shared_confirm, erases = false, screen.notice, screen.busy)
    }

    private fun showConfirmation(@StringRes label: Int, erases: Boolean, notice: ImportNotice?, busy: Boolean) {
        binding.importNotice.isVisible = notice != null
        when (notice) {
            null -> Unit
            ImportNotice.STORED_DATA_CHANGED -> binding.importNotice.setText(R.string.backup_notice_changed)
            ImportNotice.NOT_SAVED -> binding.importNotice.setText(R.string.backup_notice_not_saved)
        }
        binding.importConfirm.isVisible = !erases
        binding.importReplace.isVisible = erases
        binding.importConfirm.setText(label)
        binding.importConfirm.isBusy = busy && !erases
        binding.importReplace.isBusy = busy && erases
        // Sair no meio deixaria a pessoa sem saber se gravou; dura no máximo alguns segundos.
        holdWhileWriting.isEnabled = busy
        skeleton.showContent()
    }

    private fun showConflicts(rows: List<ConflictRow>, busy: Boolean) {
        binding.importConflictsSection.isVisible = rows.isNotEmpty()
        binding.importConflicts.isVisible = rows.isNotEmpty()
        val conflicts = rows.map { it.conflict }
        if (rows.isNotEmpty() && conflictViews.keys != conflicts.toSet()) {
            binding.importConflicts.removeAllViews()
            conflictViews = conflicts.associateWith(::createConflict)
        }
        rows.forEach { row ->
            val views = conflictViews.getValue(row.conflict)
            views.conflictChoice.selectedIndex = row.choice.ordinal
            views.conflictChoice.isEnabled = !busy
            views.conflictBothHint.isVisible = row.choice == ConflictChoice.KEEP_BOTH
        }
    }

    private fun createConflict(conflict: VehicleConflict): BackupConflictBinding {
        val views = BackupConflictBinding.inflate(layoutInflater, binding.importConflicts, true)
        views.conflictName.text = conflict.stored.name
        ViewCompat.setAccessibilityHeading(views.conflictName, true)
        val difference = conflictText(conflict)
        views.conflictStored.isVisible = difference != null
        views.conflictIncoming.isVisible = difference != null
        // Escolher sem saber que a foto também muda faria a pessoa perder a dela.
        views.conflictDetails.isVisible = difference == null || conflict.hasFinerDifference
        views.conflictDetails.setText(
            if (difference == null) R.string.backup_conflict_details else R.string.backup_conflict_more_details
        )
        if (difference != null) {
            views.conflictStored.text = getString(R.string.backup_conflict_stored, difference.stored)
            views.conflictIncoming.text = getString(R.string.backup_conflict_incoming, difference.incoming)
        }
        views.conflictChoice.onSelectionChange = { index ->
            // As opções seguem a ordem do enum.
            choices[conflict.stored.id] = ConflictChoice.entries[index]
            render()
        }
        return views
    }

    private fun showRefusal(refusal: ImportRefusal) {
        val text = when (refusal) {
            is ImportRefusal.InvalidFile -> problemText(refusal.problem)
            ImportRefusal.FileUnavailable -> getString(R.string.backup_file_unavailable)
            ImportRefusal.StoredDataUnavailable -> getString(R.string.backup_stored_unavailable)
        }
        binding.importMessage.setContent(getString(R.string.backup_refused_title), text)
        binding.importMessage.setAction(getString(R.string.backup_pick_other)) { picker.launchPicker(binding.root) }
        binding.importMessage.setSecondaryLabel(getString(R.string.ds_close))
        showMessage(R.string.backup_refused_title)
    }

    private fun showFinished(result: ImportFinish) {
        val (title, text) = when (result) {
            ImportFinish.RESTORED -> R.string.backup_done_title to R.string.backup_done_text
            ImportFinish.RESTORED_WITH_OLD_HISTORY -> R.string.backup_done_title to R.string.backup_done_old_history
            ImportFinish.VEHICLE_ADDED -> R.string.backup_added_title to R.string.backup_added_text
        }
        binding.importMessage.setContent(getString(title), getString(text))
        binding.importMessage.setAction(getString(R.string.backup_open_app), ::openApp)
        binding.importMessage.setSecondaryLabel(null)
        showMessage(title)
    }

    /** O título do painel é o que o leitor de tela diz quando a mensagem toma o lugar da conferência. */
    private fun showMessage(@StringRes title: Int) {
        ViewCompat.setAccessibilityPaneTitle(binding.importMessageArea, getString(title))
        binding.importScroll.isVisible = false
        skeleton.showError()
    }

    private fun reopen(uri: Uri) {
        startActivity(intent(this, uri))
        finish()
    }

    /** Aberta por outro app, esta tela está na tarefa dele. */
    private fun openApp() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        )
        finish()
    }

    companion object {
        private const val KEY_SESSION = "session"
        private const val KEY_MODE = "mode"
        private const val KEY_CHOICES = "choices"
        private const val KEY_FINISHED = "finished"

        fun intent(context: Context, uri: Uri): Intent = Intent(context, ImportActivity::class.java)
            .setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
