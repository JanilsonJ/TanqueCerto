package com.tanquecerto.app.data.backup

import android.content.Context
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryArchive
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupContent
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupPhoto
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportPlan
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.reviewImport
import java.util.concurrent.Executor

enum class ImportOutcome {
    DONE,

    /** Tudo do arquivo entrou, mas o histórico antigo não pôde ser apagado. */
    DONE_WITH_OLD_HISTORY,

    /** Nada mudou. */
    FAILED
}

/**
 * Grava um backup em três lugares sem transação em comum: banco, fotos e preferências. A ordem garante
 * que, parando em qualquer ponto, o que existia continua lá:
 *
 * 1. as fotos do arquivo são gravadas à parte e, ao substituir, também o histórico dele;
 * 2. o histórico do arquivo é somado ao do app, sem apagar nada, mesmo ao substituir;
 * 3. as preferências viram a chave, com os veículos por último. Até aqui, falhou, desfaz;
 * 4. só então o antigo é apagado: as fotos sem uso e, ao substituir, o histórico.
 *
 * Se o processo morrer entre 3 e 4 ao substituir, [resume] termina na próxima abertura. Se morrer entre
 * 2 e 3, o histórico do arquivo já entrou e os veículos não: uma nova restauração acerta.
 */
@MainThread
class BackupImporter(
    private val history: HistoryArchive,
    private val vehicles: VehicleStore,
    private val images: VehicleImages,
    private val settings: SettingsStore,
    private val monitoredApps: MonitoredAppsStore,
    private val pendingHistory: PendingHistory,
    private val now: () -> Long,
    private val background: Executor,
    private val main: Executor
) {
    /** O que o passo 1 deixou gravado à parte. */
    private class Prepared(
        /** Os caminhos das fotos, pelo id do veículo. */
        val photos: Map<String, String>,
        /** Só ao substituir. */
        val history: String?
    )

    /** Compara o arquivo com o que o app tem agora. Responde `null` se o histórico não abrir. */
    fun review(file: BackupFile, onResult: (ImportReview?) -> Unit) {
        history.loadEverything { loaded ->
            when (loaded) {
                is HistoryResult.Failure -> onResult(null)
                is HistoryResult.Success -> background.execute {
                    val stored = StoredData(
                        vehicles = vehicles.getVehicles(),
                        refuelIds = loaded.value.refuels.map { it.id }.toSet(),
                        priceReadings = loaded.value.priceReadings.size,
                        comparisons = loaded.value.comparisons.size,
                        unreadable = loaded.value.unreadable + vehicles.countUnreadable()
                    )
                    val review = reviewImport(file, stored, now(), ::photoOf)
                    main.execute { onResult(review) }
                }
            }
        }
    }

    fun apply(plan: ImportPlan, onResult: (ImportOutcome) -> Unit) {
        background.execute {
            val prepared = prepare(plan)
            main.execute {
                if (prepared == null) {
                    onResult(ImportOutcome.FAILED)
                } else {
                    addHistory(plan, prepared) { outcome ->
                        // Mesmo sem ter apagado o antigo: a pessoa é avisada, e tentar de novo depois
                        // apagaria também o que ela registrasse até lá.
                        if (prepared.history != null) forgetPendingHistory()
                        onResult(outcome)
                    }
                }
            }
        }
    }

    /**
     * Termina a substituição que a morte do processo interrompeu. Só antes de qualquer outro pedido ao
     * histórico: como ele atende em ordem, o que a pessoa registrar daqui em diante não é apagado. Lê o
     * arquivo na própria thread principal por isso; é pequeno e o caso é raro.
     */
    fun resume() {
        val name = vehicles.pendingHistory() ?: return
        val content = pendingHistory.read(name) ?: return forgetPendingHistory()
        history.restore(content.refuels, content.priceReadings, content.comparisons, RestoreMode.REPLACE) { forgetPendingHistory() }
    }

    private fun forgetPendingHistory() {
        // Apagar o arquivo vem antes: sem ele, uma marca que sobre não faz nada.
        pendingHistory.delete()
        vehicles.forgetPendingHistory()
    }

    /** `null` se algo não pôde ser gravado. */
    private fun prepare(plan: ImportPlan): Prepared? {
        val photos = stagePhotos(plan) ?: return null
        return when (plan.mode) {
            ImportMode.MERGE -> Prepared(photos, history = null)
            ImportMode.REPLACE -> {
                val name = pendingHistory.save(contentOf(plan))
                if (name == null) images.discardRestored(photos.values)
                name?.let { Prepared(photos, it) }
            }
        }
    }

    private fun contentOf(plan: ImportPlan) = BackupContent(
        plan.vehicles,
        plan.selectedVehicleId,
        plan.settings ?: settings.userSettings(),
        plan.monitoredApps,
        plan.refuels,
        plan.priceReadings,
        plan.comparisons
    )

    private fun photoOf(vehicle: Vehicle): BackupPhoto? =
        vehicle.photoPath?.let(images::read)?.let(BackupPhoto::of)

    /** Pelo id do veículo; `null` se alguma não pôde ser gravada. */
    private fun stagePhotos(plan: ImportPlan): Map<String, String>? {
        val staged = mutableMapOf<String, String>()
        plan.vehicles.forEach { item ->
            val photo = item.photo ?: return@forEach
            val path = images.stage(photo.bytes())
            if (path == null) {
                images.discardRestored(staged.values)
                return null
            }
            staged[item.vehicle.id] = path
        }
        return staged
    }

    private fun addHistory(plan: ImportPlan, prepared: Prepared, onResult: (ImportOutcome) -> Unit) {
        history.restore(plan.refuels, plan.priceReadings, plan.comparisons, RestoreMode.MERGE) { added ->
            when (added) {
                is HistoryResult.Failure -> {
                    images.discardRestored(prepared.photos.values)
                    onResult(ImportOutcome.FAILED)
                }
                is HistoryResult.Success -> when {
                    switchPreferences(plan, prepared) -> eraseOldHistory(plan, onResult)
                    else -> history.deleteAdded(added.value) { onResult(ImportOutcome.FAILED) }
                }
            }
        }
    }

    /** Sem sair da thread principal: nem o cadastro nem a limpeza de fotos dele entram no meio. */
    private fun switchPreferences(plan: ImportPlan, prepared: Prepared): Boolean {
        val photos = publish(prepared.photos) ?: return false
        val restored = plan.vehicles.map { it.vehicle.copy(photoPath = photos[it.vehicle.id]) }
        val previousSettings = settings.userSettings()
        val previousApps = monitoredApps.selected()
        val replaceAll = when (plan.mode) {
            ImportMode.REPLACE -> true
            ImportMode.MERGE -> false
        }
        val apps = if (replaceAll) plan.monitoredApps else previousApps + plan.monitoredApps
        val saved = (plan.settings == null || settings.restore(plan.settings)) &&
            monitoredApps.replaceAll(apps) &&
            vehicles.restore(restored, plan.selectedVehicleId, replaceAll, prepared.history)
        if (!saved) {
            // Mesmo com o disco cheio, corrige o que o Android já mudou na memória.
            settings.restore(previousSettings)
            monitoredApps.replaceAll(previousApps)
            images.discardRestored(photos.values)
        }
        return saved
    }

    private fun publish(staged: Map<String, String>): Map<String, String>? {
        val published = mutableMapOf<String, String>()
        staged.forEach { (id, path) ->
            val photo = images.publish(path)
            if (photo == null) {
                images.discardRestored(staged.values + published.values)
                return null
            }
            published[id] = photo
        }
        return published
    }

    private fun eraseOldHistory(plan: ImportPlan, onResult: (ImportOutcome) -> Unit) {
        when (plan.mode) {
            ImportMode.MERGE -> onResult(ImportOutcome.DONE)
            ImportMode.REPLACE -> history.restore(plan.refuels, plan.priceReadings, plan.comparisons, RestoreMode.REPLACE) { replaced ->
                onResult(
                    when (replaced) {
                        is HistoryResult.Success -> ImportOutcome.DONE
                        is HistoryResult.Failure -> ImportOutcome.DONE_WITH_OLD_HISTORY
                    }
                )
            }
        }
    }

    companion object {
        fun from(context: Context, background: Executor, main: Executor) = BackupImporter(
            HistoryRepository.from(context),
            VehicleStore.from(context),
            VehicleImages.from(context),
            SettingsStore.from(context),
            MonitoredAppsStore.from(context),
            PendingHistory.from(context),
            System::currentTimeMillis,
            background,
            main
        )

        /** Ao iniciar o processo, antes de qualquer tela ou serviço. */
        fun resumeInterrupted(context: Context) {
            // Montar o importador sem precisar abriria o banco em todo início do serviço.
            if (VehicleStore.from(context).pendingHistory() == null) return
            from(context, backupThreads, ContextCompat.getMainExecutor(context)).resume()
        }
    }
}
