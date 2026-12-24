package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel

enum class ImportMode {
    /** Acrescenta; o que já existe só muda onde a pessoa pedir. */
    MERGE,

    /** Apaga tudo o que havia. */
    REPLACE
}

enum class ConflictChoice { KEEP_STORED, USE_FILE, KEEP_BOTH }

/** O que gravar, já com todas as escolhas resolvidas. */
data class ImportPlan(
    val mode: ImportMode,
    /** Quem já existe no app com o mesmo id é trocado; os outros entram no fim. */
    val vehicles: List<BackupVehicle>,
    /** Passa a ser o veículo em uso só ao substituir ou se o app não tiver nenhum. */
    val selectedVehicleId: String?,
    /** `null` mantém os ajustes do app. */
    val settings: UserSettings?,
    val monitoredApps: Set<String>,
    val refuels: List<Refuel>,
    /** Só as que ainda estão no prazo. */
    val priceReadings: List<PriceReading>,
    /** Só as que ainda estão no prazo. As que o app já tem, pelo id, ficam como estão. */
    val comparisons: List<PriceComparison>
)

/** Com o app vazio não há o que juntar: entra tudo do arquivo, inclusive os ajustes. */
fun ImportReview.Full.modeFor(chosen: ImportMode): ImportMode =
    if (stored.isEmpty) ImportMode.REPLACE else chosen

/**
 * @param choices pelo id do veículo; sem escolha, fica o do app: nada é trocado sem a pessoa pedir.
 * @param newId um id novo a cada chamada.
 */
fun ImportReview.Full.plan(
    mode: ImportMode,
    choices: Map<String, ConflictChoice>,
    newId: () -> String
): ImportPlan = when (mode) {
    ImportMode.REPLACE -> ImportPlan(
        mode = mode,
        vehicles = file.content.vehicles,
        selectedVehicleId = file.content.selectedVehicleId,
        settings = file.content.settings,
        monitoredApps = file.content.monitoredApps,
        refuels = file.content.refuels,
        priceReadings = priceReadings,
        comparisons = comparisons
    )
    ImportMode.MERGE -> mergePlan(choices, newId)
}

fun ImportReview.SharedVehicle.plan() = ImportPlan(
    mode = ImportMode.MERGE,
    vehicles = listOf(BackupVehicle(vehicle)),
    selectedVehicleId = vehicle.id,
    settings = null,
    monitoredApps = emptySet(),
    refuels = emptyList(),
    priceReadings = emptyList(),
    comparisons = emptyList()
)

private fun ImportReview.Full.mergePlan(choices: Map<String, ConflictChoice>, newId: () -> String): ImportPlan {
    val conflicting = conflicts.map { it.stored.id }.toSet()
    val storedIds = stored.vehicles.map { it.id }.toSet()
    val copies = conflicting.filter { choices[it] == ConflictChoice.KEEP_BOTH }.associateWith { newId() }
    val names = stored.vehicles.map { it.name }.toMutableSet()

    val vehicles = file.content.vehicles.mapNotNull { item ->
        val id = item.vehicle.id
        when {
            id !in storedIds -> item
            // Igual ao do app: não há o que trocar.
            id !in conflicting -> null
            else -> when (choices[id]) {
                null, ConflictChoice.KEEP_STORED -> null
                ConflictChoice.USE_FILE -> item
                ConflictChoice.KEEP_BOTH -> {
                    val name = distinctName(item.vehicle.name, names).also(names::add)
                    item.copy(vehicle = item.vehicle.copy(id = copies.getValue(id), name = name))
                }
            }
        }
    }
    return ImportPlan(
        mode = ImportMode.MERGE,
        vehicles = vehicles,
        selectedVehicleId = file.content.selectedVehicleId?.let { copies[it] ?: it },
        settings = null,
        monitoredApps = file.content.monitoredApps,
        refuels = file.content.refuels.mapNotNull { refuel ->
            val copy = copies[refuel.vehicleId]
            when {
                copy == null -> refuel
                // Já está no veículo do app: repetido na cópia, o mesmo gasto seria somado duas vezes.
                refuel.id in stored.refuelIds -> null
                else -> refuel.copy(vehicleId = copy)
            }
        },
        priceReadings = priceReadings,
        comparisons = comparisons
    )
}

/** "Onix" vira "Onix (2)" ao lado de outro "Onix", para dar para saber qual é qual. */
internal fun distinctName(name: String, taken: Set<String>): String =
    if (name !in taken) name else generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { it !in taken }
