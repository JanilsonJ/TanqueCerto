package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.Vehicle

/** O que o app já guarda, para a conferência dizer o que muda. */
data class StoredData(
    val vehicles: List<Vehicle>,
    val refuels: Int,
    val priceReadings: Int,
    /** Veículos e registros que esta versão não entende: ficam ao juntar, somem ao substituir. */
    val unreadable: Int
) {
    val isEmpty: Boolean get() = vehicles.isEmpty() && refuels == 0 && priceReadings == 0 && unreadable == 0
}

/** O mesmo veículo, pelo id, com dados diferentes no app e no arquivo. */
data class VehicleConflict(val stored: Vehicle, val incoming: BackupVehicle)

/** O arquivo ao lado do que já existe. Nada foi gravado ainda. */
sealed interface ImportReview {
    data class Full(
        val file: BackupFile.Full,
        val stored: StoredData,
        val conflicts: List<VehicleConflict>
    ) : ImportReview

    data class SharedVehicle(val file: BackupFile.SharedVehicle) : ImportReview
}

/** @param photoOf a foto atual de um veículo do app; só é pedida quando ela decide se há conflito. */
fun reviewImport(file: BackupFile, stored: StoredData, photoOf: (Vehicle) -> BackupPhoto?): ImportReview =
    when (file) {
        is BackupFile.Full -> ImportReview.Full(file, stored, conflicts(file, stored, photoOf))
        is BackupFile.SharedVehicle -> ImportReview.SharedVehicle(file)
    }

private fun conflicts(
    file: BackupFile.Full,
    stored: StoredData,
    photoOf: (Vehicle) -> BackupPhoto?
): List<VehicleConflict> {
    val storedById = stored.vehicles.associateBy { it.id }
    return file.content.vehicles.mapNotNull { incoming ->
        val current = storedById[incoming.vehicle.id] ?: return@mapNotNull null
        val same = current.copy(photoPath = null) == incoming.vehicle && photoOf(current) == incoming.photo
        if (same) null else VehicleConflict(current, incoming)
    }
}
