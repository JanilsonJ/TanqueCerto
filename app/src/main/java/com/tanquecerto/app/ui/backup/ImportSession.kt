package com.tanquecerto.app.ui.backup

import android.content.Context
import android.net.Uri
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.backup.BackupImporter
import com.tanquecerto.app.data.backup.BackupOpener
import com.tanquecerto.app.data.backup.ImportOutcome
import com.tanquecerto.app.data.backup.OpenedBackup
import com.tanquecerto.app.data.backup.backupThreads
import com.tanquecerto.app.data.history.ChangeListeners
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.modeFor
import com.tanquecerto.app.domain.backup.plan
import com.tanquecerto.app.ui.common.applyTheme
import java.util.UUID
import java.util.concurrent.Executor

sealed interface ImportStage {
    data object Reading : ImportStage

    data class Refused(val refusal: ImportRefusal) : ImportStage

    /** Esperando a pessoa. [notice] diz por que a confirmação anterior não gravou nada. */
    data class Reviewing(val review: ImportReview, val notice: ImportNotice? = null) : ImportStage

    data class Applying(val review: ImportReview) : ImportStage

    data class Finished(val result: ImportFinish) : ImportStage
}

sealed interface ImportRefusal {
    data class InvalidFile(val problem: BackupProblem) : ImportRefusal

    data object FileUnavailable : ImportRefusal

    /** O histórico do app não abriu: sem ele não dá para dizer o que muda. */
    data object StoredDataUnavailable : ImportRefusal
}

enum class ImportNotice { STORED_DATA_CHANGED, NOT_SAVED }

enum class ImportFinish { RESTORED, RESTORED_WITH_OLD_HISTORY, VEHICLE_ADDED }

/**
 * Uma importação, da leitura do arquivo à gravação. Vive fora da tela para que girar o celular não
 * leia o arquivo de novo nem grave duas vezes.
 */
@MainThread
class ImportSession internal constructor(
    private val open: () -> OpenedBackup,
    private val importer: BackupImporter,
    private val newId: () -> String,
    private val useTheme: (AppTheme) -> Unit,
    background: Executor,
    main: Executor
) {
    private val listeners = ChangeListeners()

    var stage: ImportStage = ImportStage.Reading
        private set(value) {
            field = value
            listeners.notifyChanged()
        }

    init {
        background.execute {
            val opened = open()
            main.execute { onOpened(opened) }
        }
    }

    fun observe(listener: () -> Unit): Subscription = listeners.add(listener)

    /**
     * Grava o que a pessoa conferiu. Se o app mudou desde então, nada é gravado e a conferência
     * recomeça com os dados de agora.
     */
    fun confirm(mode: ImportMode, choices: Map<String, ConflictChoice>) {
        val shown = (stage as? ImportStage.Reviewing)?.review ?: return
        stage = ImportStage.Applying(shown)
        importer.review(fileOf(shown)) { current ->
            when (current) {
                null -> stage = ImportStage.Reviewing(shown, ImportNotice.NOT_SAVED)
                shown -> apply(shown, mode, choices)
                else -> stage = ImportStage.Reviewing(current, ImportNotice.STORED_DATA_CHANGED)
            }
        }
    }

    private fun onOpened(opened: OpenedBackup) {
        when (opened) {
            OpenedBackup.Unavailable -> refuse(ImportRefusal.FileUnavailable)
            is OpenedBackup.Refused -> refuse(ImportRefusal.InvalidFile(opened.problem))
            is OpenedBackup.Ready -> importer.review(opened.file) { review ->
                if (review == null) {
                    refuse(ImportRefusal.StoredDataUnavailable)
                } else {
                    stage = ImportStage.Reviewing(review)
                }
            }
        }
    }

    private fun refuse(refusal: ImportRefusal) {
        stage = ImportStage.Refused(refusal)
    }

    private fun apply(review: ImportReview, mode: ImportMode, choices: Map<String, ConflictChoice>) {
        val plan = when (review) {
            is ImportReview.Full -> review.plan(review.modeFor(mode), choices, newId)
            is ImportReview.SharedVehicle -> review.plan()
        }
        importer.apply(plan) { outcome ->
            if (outcome != ImportOutcome.FAILED) plan.settings?.let { useTheme(it.theme) }
            stage = when (outcome) {
                ImportOutcome.DONE -> ImportStage.Finished(finishOf(review))
                ImportOutcome.DONE_WITH_OLD_HISTORY -> ImportStage.Finished(ImportFinish.RESTORED_WITH_OLD_HISTORY)
                ImportOutcome.FAILED -> ImportStage.Reviewing(review, ImportNotice.NOT_SAVED)
            }
        }
    }

    private fun fileOf(review: ImportReview): BackupFile = when (review) {
        is ImportReview.Full -> review.file
        is ImportReview.SharedVehicle -> review.file
    }

    private fun finishOf(review: ImportReview): ImportFinish = when (review) {
        is ImportReview.Full -> ImportFinish.RESTORED
        is ImportReview.SharedVehicle -> ImportFinish.VEHICLE_ADDED
    }
}

/** As importações abertas. A tela guarda a chave no estado salvo e reencontra a sua ao ser recriada. */
@MainThread
internal object ImportSessions {
    private val sessions = mutableMapOf<String, ImportSession>()

    /** Fotos à parte só sobram quando o processo morre no meio: basta limpar na primeira importação dele. */
    private var leftoversDiscarded = false

    fun find(context: Context, key: String, uri: Uri?): ImportSession = sessions.getOrPut(key) {
        create(context.applicationContext, key, uri, discardsLeftovers = !leftoversDiscarded)
            .also { leftoversDiscarded = true }
    }

    /** Uma gravação em andamento é concluída mesmo assim. */
    fun close(key: String) {
        sessions.remove(key)
    }

    private fun create(context: Context, key: String, uri: Uri?, discardsLeftovers: Boolean): ImportSession {
        val main = ContextCompat.getMainExecutor(context)
        val opener = BackupOpener.from(context)
        return ImportSession(
            open = {
                if (discardsLeftovers) VehicleImages.from(context).discardStaged()
                // A chave é o id do veículo compartilhado: se o processo morrer depois de gravar, abrir de
                // novo encontra o mesmo veículo em vez de criar outro.
                if (uri == null) OpenedBackup.Unavailable else opener.open(uri, sharedVehicleId = key)
            },
            importer = BackupImporter.from(context, backupThreads, main),
            newId = { UUID.randomUUID().toString() },
            useTheme = ::applyTheme,
            background = backupThreads,
            main = main
        )
    }
}
