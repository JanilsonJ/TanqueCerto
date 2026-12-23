package com.tanquecerto.app.ui.backup

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.data.backup.LeftOut
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupPlace
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.BackupSection
import com.tanquecerto.app.domain.backup.StoredData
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
    val model = listOf(vehicle.brand, vehicle.model, vehicle.version).filter(String::isNotBlank).joinToString(" ")
    val consumptions = vehicle.engine.fuelTypes.mapNotNull { type ->
        vehicle.kmPerLiter(type)?.let {
            getString(R.string.backup_vehicle_consumption, getString(type.fullName).lowercase(), Formatters.consumption(it))
        }
    }
    // Com um combustível só, o consumo já diz o motor.
    val engine = getString(vehicle.engine.nameRes).lowercase()
        .takeIf { vehicle.engine.fuelTypes.size > 1 || consumptions.isEmpty() }
    val tank = vehicle.tankLiters?.let { resources.getQuantityString(R.plurals.backup_vehicle_tank, it, it) }
    val reminder = vehicle.gasolineReminderKm
        ?.let { resources.getQuantityString(R.plurals.backup_vehicle_reminder, it, it) }
    val look = if (hasPhoto) {
        getString(R.string.backup_vehicle_photo)
    } else {
        vehicleDescription(this, vehicle.body, vehicle.color).replaceFirstChar(Char::lowercase)
    }
    return (listOfNotNull(model.ifEmpty { null }, engine) + consumptions + listOfNotNull(tank, reminder, look))
        .joinToString(", ")
}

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

internal fun Context.erasedText(erased: StoredData): String = getString(
    R.string.backup_erased,
    listOfNotNull(
        erased.vehicles.size.takeIf { it > 0 }?.let(::vehicleCount),
        erased.refuelIds.size.takeIf { it > 0 }?.let(::refuelCount),
        erased.priceReadings.takeIf { it > 0 }?.let(::priceCount),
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
        }
    )
    val item = place.position?.let { getString(R.string.backup_place_position, section, it) } ?: section
    return place.field?.let { getString(R.string.backup_place_field, item, it) } ?: item
}

private fun Context.unreadableCount(count: Int) =
    resources.getQuantityString(R.plurals.backup_unreadable, count, count)
