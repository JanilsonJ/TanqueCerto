package com.tanquecerto.app.data.backup

import android.content.Context
import androidx.annotation.MainThread
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryArchive
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.Vehicle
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

    /** Tudo do arquivo entrou, mas os abastecimentos antigos não puderam ser apagados. */
    DONE_WITH_OLD_HISTORY,

    /** Nada mudou. */
    FAILED
}

/**
 * Grava um backup em três lugares sem transação em comum: banco, fotos e preferências. A ordem garante
 * que, parando em qualquer ponto, o que existia continua lá:
 *
 * 1. as fotos do arquivo são gravadas à parte;
 * 2. o histórico do arquivo é somado ao do app, sem apagar nada, mesmo ao substituir;
 * 3. as preferências viram a chave, com os veículos por último. Até aqui, falhou, desfaz;
 * 4. só então o antigo é apagado: as fotos sem uso e, ao substituir, o histórico.
 *
 * Se o processo morrer entre 3 e 4, sobra histórico antigo, que uma nova restauração apaga.
 */
@MainThread
class BackupImporter(
    private val history: HistoryArchive,
    private val vehicles: VehicleStore,
    private val images: VehicleImages,
    private val settings: SettingsStore,
    private val monitoredApps: MonitoredAppsStore,
    private val background: Executor,
    private val main: Executor
) {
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
                        unreadable = loaded.value.unreadable + vehicles.countUnreadable()
                    )
                    val review = reviewImport(file, stored, ::photoOf)
                    main.execute { onResult(review) }
                }
            }
        }
    }

    fun apply(plan: ImportPlan, onResult: (ImportOutcome) -> Unit) {
        background.execute {
            val staged = stagePhotos(plan)
            main.execute { if (staged == null) onResult(ImportOutcome.FAILED) else addHistory(plan, staged, onResult) }
        }
    }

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

    private fun addHistory(plan: ImportPlan, staged: Map<String, String>, onResult: (ImportOutcome) -> Unit) {
        history.restore(plan.refuels, plan.priceReadings, RestoreMode.MERGE) { added ->
            when (added) {
                is HistoryResult.Failure -> {
                    images.discardRestored(staged.values)
                    onResult(ImportOutcome.FAILED)
                }
                is HistoryResult.Success -> when {
                    switchPreferences(plan, staged) -> eraseOldHistory(plan, onResult)
                    // As leituras de preço somadas ficam: são verdadeiras e não pertencem a veículo nenhum.
                    else -> history.deleteRefuels(added.value) { onResult(ImportOutcome.FAILED) }
                }
            }
        }
    }

    /** Sem sair da thread principal: nem o cadastro nem a limpeza de fotos dele entram no meio. */
    private fun switchPreferences(plan: ImportPlan, staged: Map<String, String>): Boolean {
        val photos = publish(staged) ?: return false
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
            vehicles.restore(restored, plan.selectedVehicleId, replaceAll)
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
            ImportMode.REPLACE -> history.restore(plan.refuels, plan.priceReadings, RestoreMode.REPLACE) { replaced ->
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
            background,
            main
        )
    }
}
