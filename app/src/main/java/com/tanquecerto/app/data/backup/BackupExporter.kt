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

    data object NotWritten : ExportResult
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

    var state: ExportState = ExportState.Idle
        private set(value) {
            field = value
            listeners.notifyChanged()
        }

    fun observe(listener: () -> Unit): Subscription = listeners.add(listener)

    fun export(destination: BackupDestination) {
        if (state == ExportState.Running) return
        state = ExportState.Running
        history.loadEverything { loaded ->
            when (loaded) {
                is HistoryResult.Failure -> finish(destination) { ExportResult.HistoryUnavailable }
                is HistoryResult.Success -> finish(destination) { write(destination, loaded.value) }
            }
        }
    }

    /** O resultado já foi mostrado. */
    fun acknowledge() {
        if (state is ExportState.Finished) state = ExportState.Idle
    }

    private fun finish(destination: BackupDestination, export: () -> ExportResult) = background.execute {
        val result = export()
        // Um arquivo vazio ou pela metade em Downloads passaria por backup.
        if (result !is ExportResult.Success) destination.discard()
        main.execute { state = ExportState.Finished(result) }
    }

    private fun write(destination: BackupDestination, snapshot: HistorySnapshot): ExportResult = try {
        val collected = collector.collect(snapshot)
        val bytes = BackupEncoder.encode(BackupFile.Full(origin(), collected.content)).toByteArray()
        // Descobrir na restauração que o arquivo não serve seria tarde demais.
        when (val check = BackupDecoder.decode(bytes, sharedVehicleId = "")) {
            is BackupDecoding.Refused -> ExportResult.NotRestorable(check.problem)
            is BackupDecoding.Success ->
                if (destination.write(bytes)) ExportResult.Success(collected.leftOut) else ExportResult.NotWritten
        }
    } catch (error: OutOfMemoryError) {
        Log.w(LOG_TAG, "Backup grande demais para a memória", error)
        ExportResult.NotRestorable(BackupProblem.TooLarge)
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
