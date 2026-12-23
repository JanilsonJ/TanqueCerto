package com.tanquecerto.app.ui.backup

import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.VehicleConflict
import com.tanquecerto.app.domain.backup.modeFor

data class ConflictRow(val conflict: VehicleConflict, val choice: ConflictChoice)

/** O que a tela de conferência mostra. */
sealed interface ImportScreen {
    data object Loading : ImportScreen

    data class Refused(val refusal: ImportRefusal) : ImportScreen

    data class Full(
        val createdAtMillis: Long,
        val vehicleNames: List<String>,
        val refuels: Int,
        val priceReadings: Int,
        val comparisons: Int,
        /** Com o app vazio não há o que perguntar: entra tudo. */
        val asksMode: Boolean,
        val mode: ImportMode,
        val conflicts: List<ConflictRow>,
        /** O que some do app; `null` quando nada some. */
        val erased: StoredData?,
        val notice: ImportNotice?,
        val busy: Boolean
    ) : ImportScreen

    data class SharedVehicle(
        val createdAtMillis: Long,
        val vehicle: Vehicle,
        val notice: ImportNotice?,
        val busy: Boolean
    ) : ImportScreen

    data class Finished(val result: ImportFinish) : ImportScreen
}

fun importScreen(stage: ImportStage, mode: ImportMode, choices: Map<String, ConflictChoice>): ImportScreen =
    when (stage) {
        ImportStage.Reading -> ImportScreen.Loading
        is ImportStage.Refused -> ImportScreen.Refused(stage.refusal)
        is ImportStage.Reviewing -> reviewScreen(stage.review, mode, choices, stage.notice, busy = false)
        is ImportStage.Applying -> reviewScreen(stage.review, mode, choices, notice = null, busy = true)
        is ImportStage.Finished -> ImportScreen.Finished(stage.result)
    }

private fun reviewScreen(
    review: ImportReview,
    chosenMode: ImportMode,
    choices: Map<String, ConflictChoice>,
    notice: ImportNotice?,
    busy: Boolean
): ImportScreen = when (review) {
    is ImportReview.SharedVehicle ->
        ImportScreen.SharedVehicle(review.file.origin.createdAtMillis, review.vehicle, notice, busy)
    is ImportReview.Full -> {
        val mode = review.modeFor(chosenMode)
        val content = review.file.content
        ImportScreen.Full(
            createdAtMillis = review.file.origin.createdAtMillis,
            vehicleNames = content.vehicles.map { it.vehicle.name },
            refuels = content.refuels.size,
            priceReadings = content.priceReadings.size,
            comparisons = review.comparisons.size,
            asksMode = !review.stored.isEmpty,
            mode = mode,
            conflicts = when (mode) {
                ImportMode.MERGE -> review.conflicts.map {
                    ConflictRow(it, choices[it.stored.id] ?: ConflictChoice.KEEP_STORED)
                }
                ImportMode.REPLACE -> emptyList()
            },
            erased = when (mode) {
                ImportMode.MERGE -> null
                ImportMode.REPLACE -> review.stored.takeUnless { it.isEmpty }
            },
            notice = notice,
            busy = busy
        )
    }
}
