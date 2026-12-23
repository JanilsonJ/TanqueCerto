package com.tanquecerto.app.data.backup

import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupContent
import com.tanquecerto.app.domain.backup.BackupLimits
import com.tanquecerto.app.domain.backup.BackupPhoto
import com.tanquecerto.app.domain.backup.BackupVehicle

/** O que existe no app e não coube no arquivo. A pessoa precisa saber antes de confiar nele. */
data class LeftOut(
    /** Fotos que não abrem ou que passariam do tamanho do arquivo. */
    val photos: Int = 0,
    /** Veículos e registros do histórico que esta versão não entende. */
    val unreadable: Int = 0,
    /** Abastecimentos de veículos que não estão no arquivo. */
    val refuelsWithoutVehicle: Int = 0
) {
    val isEmpty: Boolean get() = photos == 0 && unreadable == 0 && refuelsWithoutVehicle == 0
}

data class CollectedBackup(val content: BackupContent, val leftOut: LeftOut)

/** Junta o que vai no backup completo. Lê as fotos do disco: fora da thread principal. */
class BackupCollector(
    private val vehicles: VehicleStore,
    private val settings: SettingsStore,
    private val monitoredApps: MonitoredAppsStore,
    private val readPhoto: (String) -> ByteArray?
) {
    fun collect(history: HistorySnapshot): CollectedBackup {
        val stored = vehicles.getVehicles()
        val withPhotos = withPhotos(stored)
        val ids = stored.map { it.id }.toSet()
        val refuels = history.refuels.filter { it.vehicleId in ids }
        return CollectedBackup(
            BackupContent(
                vehicles = withPhotos,
                selectedVehicleId = vehicles.getSelectedVehicle()?.id,
                settings = settings.userSettings(),
                monitoredApps = monitoredApps.selected(),
                refuels = refuels,
                priceReadings = history.priceReadings,
                comparisons = history.comparisons
            ),
            LeftOut(
                photos = stored.count { it.photoPath != null } - withPhotos.count { it.photo != null },
                unreadable = vehicles.countUnreadable() + history.unreadable,
                refuelsWithoutVehicle = history.refuels.size - refuels.size
            )
        )
    }

    private fun withPhotos(stored: List<Vehicle>): List<BackupVehicle> {
        var available = BackupLimits.MAX_PHOTOS_BYTES
        return stored.map { vehicle ->
            val bytes = vehicle.photoPath?.let(readPhoto)?.takeIf { it.size <= available }
            val photo = bytes?.let(BackupPhoto::of)
            if (photo != null) available -= bytes.size
            BackupVehicle(vehicle.copy(photoPath = null), photo)
        }
    }
}
