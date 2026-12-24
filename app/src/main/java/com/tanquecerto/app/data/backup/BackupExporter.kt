package com.tanquecerto.app.data.backup

import android.content.Context
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.ChangeListeners
import com.tanquecerto.app.data.history.HistoryArchive
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupEncoder
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupOrigin
import com.tanquecerto.app.domain.backup.BackupProblem
import java.util.concurrent.Executor

sealed interface ExportResult {
    data class Success(val leftOut: LeftOut) : ExportResult

    /** O histórico não abriu. */
    data object HistoryUnavailable : ExportResult

    /** O arquivo sairia de um jeito que o próprio app recusaria na volta. */
    data class NotRestorable(val problem: BackupProblem) : ExportResult

    /** O arquivo escolhido não abriu para gravação. */
    data object NotOpened : ExportResult

    /** @param overOldFile o arquivo já tinha conteúdo, que se perdeu. */
    data class NotWritten(val overOldFile: Boolean) : ExportResult
}

sealed interface ExportState {
    data object Idle : ExportState

    data object Running : ExportState

    data class Finished(val result: ExportResult) : ExportState
}

/**
 * Exporta tudo para o arquivo escolhido. É do processo, não da tela: girar o celular não repete a
 * exportação nem perde o resultado, que fica em [state] até [acknowledge].
 */
@MainThread
class BackupExporter internal constructor(
    private val history: HistoryArchive,
    private val collector: BackupCollector,
    private val origin: () -> BackupOrigin,
    private val background: Executor,
    private val main: Executor
) {
    private val listeners = ChangeListeners()

    /** Os destinos escolhidos e ainda não gravados. O seletor já criou o arquivo de cada um, vazio. */
    private val waiting = ArrayDeque<BackupDestination>()

    /** O que contar quando não houver mais destino. */
    private var pendingResult: ExportResult? = null

    var state: ExportState = ExportState.Idle
        private set(value) {
            field = value
            listeners.notifyChanged()
        }

    fun observe(listener: () -> Unit): Subscription = listeners.add(listener)

    /** Com outra exportação em andamento, espera a vez: ignorado, o arquivo ficaria vazio. */
    fun export(destination: BackupDestination) {
        waiting += destination
        if (state == ExportState.Running) return
        pendingResult = null
        state = ExportState.Running
        exportNext()
    }

    private fun exportNext() {
        val destination = waiting.removeFirst()
        history.loadEverything { loaded ->
            when (loaded) {
                is HistoryResult.Failure -> finish(destination) { ExportResult.HistoryUnavailable }
                is HistoryResult.Success -> finish(destination) { export(destination, loaded.value) }
            }
        }
    }

    /** O resultado já foi mostrado. */
    fun acknowledge() {
        if (state is ExportState.Finished) state = ExportState.Idle
    }

    private fun finish(destination: BackupDestination, export: () -> ExportResult) = background.execute {
        val result = export()
        if (leavesUselessFile(destination, result)) destination.discard()
        main.execute { onExported(result) }
    }

    /** O aviso é um só: um arquivo que saiu bem não esconde o que não saiu. */
    private fun onExported(result: ExportResult) {
        val told = pendingResult?.takeUnless { it is ExportResult.Success } ?: result
        pendingResult = told
        if (waiting.isEmpty()) state = ExportState.Finished(told) else exportNext()
    }

    /**
     * Um arquivo vazio ou pela metade em Downloads passaria por backup. Já um que tinha conteúdo só é
     * apagado se a gravação começou e quebrou: antes disso, ele pode ser o único backup da pessoa.
     */
    private fun leavesUselessFile(destination: BackupDestination, result: ExportResult): Boolean = when (result) {
        is ExportResult.Success -> false
        is ExportResult.NotWritten -> true
        ExportResult.HistoryUnavailable, is ExportResult.NotRestorable, ExportResult.NotOpened -> destination.isEmpty()
    }

    /** Só toca em [destination] com o backup inteiro na memória e conferido: gravar corta o que havia. */
    private fun export(destination: BackupDestination, snapshot: HistorySnapshot): ExportResult {
        val collected: CollectedBackup
        val bytes: ByteArray
        try {
            collected = collector.collect(snapshot)
            bytes = BackupEncoder.encode(BackupFile.Full(origin(), collected.content)).toByteArray()
            // Descobrir na restauração que o arquivo não serve seria tarde demais.
            when (val check = BackupDecoder.decode(bytes, sharedVehicleId = "")) {
                is BackupDecoding.Refused -> return ExportResult.NotRestorable(check.problem)
                is BackupDecoding.Success -> Unit
            }
        } catch (error: OutOfMemoryError) {
            Log.w(LOG_TAG, "Backup grande demais para a memória", error)
            return ExportResult.NotRestorable(BackupProblem.TooLarge)
        }
        val overOldFile = !destination.isEmpty()
        return when (destination.write(bytes)) {
            WriteOutcome.WRITTEN -> ExportResult.Success(collected.leftOut)
            WriteOutcome.NOT_STARTED -> ExportResult.NotOpened
            WriteOutcome.BROKEN -> ExportResult.NotWritten(overOldFile)
        }
    }

    companion object {
        private const val LOG_TAG = "TanqueCerto"

        private var shared: BackupExporter? = null

        @MainThread
        fun from(context: Context): BackupExporter =
            shared ?: create(context.applicationContext).also { shared = it }

        private fun create(context: Context) = BackupExporter(
            history = HistoryRepository.from(context),
            collector = BackupCollector(
                VehicleStore.from(context),
                SettingsStore.from(context),
                MonitoredAppsStore.from(context),
                VehicleImages.from(context)::read
            ),
            origin = { currentOrigin(context) },
            background = backupThreads,
            main = ContextCompat.getMainExecutor(context)
        )
    }
}

internal fun currentOrigin(context: Context) = BackupOrigin(
    createdAtMillis = System.currentTimeMillis(),
    appVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
)
