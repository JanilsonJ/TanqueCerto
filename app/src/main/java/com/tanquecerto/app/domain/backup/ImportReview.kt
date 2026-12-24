package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading

/** O que o app já guarda, para a conferência dizer o que muda. */
data class StoredData(
    val vehicles: List<Vehicle>,
    val refuelIds: Set<String>,
    val priceReadings: Int,
    val comparisons: Int,
    /** Veículos e registros que esta versão não entende: ficam ao juntar, somem ao substituir. */
    val unreadable: Int
) {
    val isEmpty: Boolean
        get() = vehicles.isEmpty() && refuelIds.isEmpty() && priceReadings == 0 && comparisons == 0 && unreadable == 0
}

/** O mesmo veículo, pelo id, com dados diferentes no app e no arquivo. */
data class VehicleConflict(val stored: Vehicle, val incoming: BackupVehicle, val samePhoto: Boolean) {
    /** Difere também no uso, na cidade, na estrada ou por trás da foto, que não cabem em uma linha de resumo. */
    val hasFinerDifference: Boolean
        get() {
            val other = incoming.vehicle
            val bothHavePhoto = stored.photoPath != null && incoming.photo != null
            return stored.usage != other.usage || stored.city != other.city || stored.road != other.road ||
                bothHavePhoto && (!samePhoto || stored.body != other.body || stored.color != other.color)
        }
}

/** O arquivo ao lado do que já existe. Nada foi gravado ainda. */
sealed interface ImportReview {
    data class Full(
        val file: BackupFile.Full,
        val stored: StoredData,
        val conflicts: List<VehicleConflict>,
        /** As do arquivo que ainda estão no prazo: são as que a tela conta e as que entram. */
        val priceReadings: List<PriceReading>,
        /** Também só as que ainda estão no prazo. */
        val comparisons: List<PriceComparison>
    ) : ImportReview

    /** [vehicle] é o que vai entrar, já com um nome diferente dos que estão na garagem. */
    data class SharedVehicle(val file: BackupFile.SharedVehicle, val vehicle: Vehicle) : ImportReview
}

/** @param photoOf a foto atual de um veículo do app; só é pedida para os que também estão no arquivo. */
fun reviewImport(
    file: BackupFile,
    stored: StoredData,
    nowMillis: Long,
    photoOf: (Vehicle) -> BackupPhoto?
): ImportReview = when (file) {
    is BackupFile.Full -> {
        // Um backup antigo traz preços que o app já teria apagado, e um editado, de datas que não chegaram.
        val inTime = nowMillis - PriceHistory.RETENTION.toMillis()..PriceHistory.latestCredible(nowMillis)
        ImportReview.Full(
            file = file,
            stored = stored,
            conflicts = conflicts(file, stored, photoOf),
            priceReadings = file.content.priceReadings.filter { it.atMillis in inTime },
            comparisons = file.content.comparisons.filter { it.atMillis in inTime }
        )
    }
    is BackupFile.SharedVehicle -> ImportReview.SharedVehicle(file, named(file.vehicle, stored.vehicles))
}

/** Abrir de novo o mesmo arquivo encontra o veículo que ele criou: esse não conta como outro. */
private fun named(vehicle: Vehicle, stored: List<Vehicle>): Vehicle {
    val taken = stored.filter { it.id != vehicle.id }.map { it.name }.toSet()
    return vehicle.copy(name = distinctName(vehicle.name, taken))
}

private fun conflicts(
    file: BackupFile.Full,
    stored: StoredData,
    photoOf: (Vehicle) -> BackupPhoto?
): List<VehicleConflict> {
    val storedById = stored.vehicles.associateBy { it.id }
    return file.content.vehicles.mapNotNull { incoming ->
        val current = storedById[incoming.vehicle.id] ?: return@mapNotNull null
        val samePhoto = photoOf(current) == incoming.photo
        if (samePhoto && current.copy(photoPath = null) == incoming.vehicle) null
        else VehicleConflict(current, incoming, samePhoto)
    }
}
