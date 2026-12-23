package com.tanquecerto.app.ui.backup

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.data.backup.LeftOut
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupPlace
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.BackupSection
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.VehicleConflict
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.nameRes
import com.tanquecerto.app.ui.common.vehicleDescription
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.home.dateText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** "22/12/2026 às 8h42". */
internal fun Context.fileMoment(createdAtMillis: Long): String {
    val moment = Instant.ofEpochMilli(createdAtMillis).atZone(ZoneId.systemDefault())
    val date = dateText(ReadingMoment.OnDate(moment.toLocalDate(), showYear = true))
    return getString(R.string.backup_moment, date, clockText(moment.toLocalTime()))
}

/** "tanquecerto-2026-12-22.json": em ordem alfabética, o mais novo é o último. */
internal fun backupFileName(today: LocalDate): String =
    "tanquecerto-${today.format(DateTimeFormatter.ISO_LOCAL_DATE)}.json"

/** O que distingue um veículo de outro, em uma linha e sem o nome. */
internal fun Context.vehicleSummary(vehicle: Vehicle, hasPhoto: Boolean): String {
    val consumptions = vehicle.engine.fuelTypes.mapNotNull { consumptionText(vehicle, it) }
    // Com um combustível só, o consumo já diz o motor.
    val engine = engineText(vehicle).takeIf { vehicle.engine.fuelTypes.size > 1 || consumptions.isEmpty() }
    val rest = listOfNotNull(tankText(vehicle), reminderText(vehicle), lookText(vehicle, hasPhoto))
    return (listOfNotNull(modelText(vehicle), engine) + consumptions + rest).joinToString(", ")
}

/** O mesmo veículo no app e no arquivo, só com o que muda de um para o outro. */
internal class ConflictText(val stored: String, val incoming: String)

/** `null` quando nada do que se descreve em uma linha muda; ver [VehicleConflict.hasFinerDifference]. */
internal fun Context.conflictText(conflict: VehicleConflict): ConflictText? {
    val stored = traits(conflict.stored, hasPhoto = conflict.stored.photoPath != null)
    val incoming = traits(conflict.incoming.vehicle, hasPhoto = conflict.incoming.photo != null)
    val different = stored.zip(incoming).filter { (own, other) -> own != other }
    if (different.isEmpty()) return null
    return ConflictText(
        different.mapNotNull { it.first }.joinToString(", "),
        different.mapNotNull { it.second }.joinToString(", ")
    )
}

/** Uma característica por posição, a mesma em qualquer veículo. `null`: não existe nesse motor. */
private fun Context.traits(vehicle: Vehicle, hasPhoto: Boolean): List<String?> = buildList {
    add(vehicle.name)
    add(modelText(vehicle) ?: getString(R.string.backup_vehicle_no_model))
    add(engineText(vehicle))
    FuelType.entries.forEach { type ->
        add(
            if (type !in vehicle.engine.fuelTypes) null
            else consumptionText(vehicle, type)
                ?: getString(R.string.backup_vehicle_no_consumption, getString(type.fullName).lowercase())
        )
    }
    add(tankText(vehicle) ?: getString(R.string.backup_vehicle_no_tank))
    add(reminderText(vehicle) ?: getString(R.string.backup_vehicle_no_reminder))
    add(lookText(vehicle, hasPhoto))
}

private fun modelText(vehicle: Vehicle): String? =
    listOf(vehicle.brand, vehicle.model, vehicle.version).filter(String::isNotBlank).joinToString(" ").ifEmpty { null }

private fun Context.engineText(vehicle: Vehicle): String = getString(vehicle.engine.nameRes).lowercase()

private fun Context.consumptionText(vehicle: Vehicle, type: FuelType): String? = vehicle.kmPerLiter(type)?.let {
    getString(R.string.backup_vehicle_consumption, getString(type.fullName).lowercase(), Formatters.consumption(it))
}

private fun Context.tankText(vehicle: Vehicle): String? =
    vehicle.tankLiters?.let { resources.getQuantityString(R.plurals.backup_vehicle_tank, it, it) }

private fun Context.reminderText(vehicle: Vehicle): String? = vehicle.gasolineReminderKm
    ?.let { getString(R.string.backup_vehicle_reminder, Formatters.distance(it.toDouble())) }

private fun Context.lookText(vehicle: Vehicle, hasPhoto: Boolean): String =
    if (hasPhoto) getString(R.string.backup_vehicle_photo)
    else vehicleDescription(this, vehicle.body, vehicle.color).replaceFirstChar(Char::lowercase)

// O zero tem texto próprio: o plural do português o trataria como singular.

internal fun Context.vehicleCount(count: Int): String =
    if (count == 0) getString(R.string.backup_vehicles_none)
    else resources.getQuantityString(R.plurals.backup_vehicles, count, count)

internal fun Context.refuelCount(count: Int): String =
    if (count == 0) getString(R.string.backup_refuels_none)
    else resources.getQuantityString(R.plurals.backup_refuels, count, count)

internal fun Context.priceCount(count: Int): String =
    if (count == 0) getString(R.string.backup_prices_none)
    else resources.getQuantityString(R.plurals.backup_prices, count, count)

internal fun Context.comparisonCount(count: Int): String =
    if (count == 0) getString(R.string.backup_comparisons_none)
    else resources.getQuantityString(R.plurals.backup_comparisons, count, count)

internal fun Context.erasedText(erased: StoredData): String = getString(
    R.string.backup_erased,
    listOfNotNull(
        erased.vehicles.size.takeIf { it > 0 }?.let(::vehicleCount),
        erased.refuelIds.size.takeIf { it > 0 }?.let(::refuelCount),
        erased.priceReadings.takeIf { it > 0 }?.let(::priceCount),
        erased.comparisons.takeIf { it > 0 }?.let(::comparisonCount),
        erased.unreadable.takeIf { it > 0 }?.let(::unreadableCount)
    ).joinToString(", ")
)

/** Uma frase por tipo de coisa que ficou de fora. */
internal fun Context.leftOutText(leftOut: LeftOut): String = listOfNotNull(
    leftOut.photos.takeIf { it > 0 }
        ?.let { resources.getQuantityString(R.plurals.backup_left_out_photos, it, it) },
    leftOut.unreadable.takeIf { it > 0 }
        ?.let { resources.getQuantityString(R.plurals.backup_left_out_unreadable, it, it) },
    leftOut.refuelsWithoutVehicle.takeIf { it > 0 }
        ?.let { resources.getQuantityString(R.plurals.backup_left_out_refuels, it, it) }
).joinToString("\n\n")

internal fun Context.problemText(problem: BackupProblem): String = when (problem) {
    BackupProblem.NotABackup -> getString(R.string.backup_problem_not_ours)
    BackupProblem.NewerVersion -> getString(R.string.backup_problem_newer)
    BackupProblem.Damaged -> getString(R.string.backup_problem_damaged)
    BackupProblem.TooLarge -> getString(R.string.backup_problem_too_large)
    is BackupProblem.InvalidValue -> getString(R.string.backup_problem_invalid, placeText(problem.place))
}

/** "veículo 2 (tankLiters)". O nome do campo é o do arquivo: serve para achar o lugar nele. */
internal fun Context.placeText(place: BackupPlace): String {
    val section = getString(
        when (place.section) {
            BackupSection.HEADER -> R.string.backup_section_header
            BackupSection.VEHICLE -> R.string.backup_section_vehicle
            BackupSection.SETTINGS -> R.string.backup_section_settings
            BackupSection.MONITORED_APP -> R.string.backup_section_app
            BackupSection.REFUEL -> R.string.backup_section_refuel
            BackupSection.PRICE_READING -> R.string.backup_section_price
            BackupSection.COMPARISON -> R.string.backup_section_comparison
        }
    )
    val item = place.position?.let { getString(R.string.backup_place_position, section, it) } ?: section
    return place.field?.let { getString(R.string.backup_place_field, item, it) } ?: item
}

private fun Context.unreadableCount(count: Int) =
    resources.getQuantityString(R.plurals.backup_unreadable, count, count)
