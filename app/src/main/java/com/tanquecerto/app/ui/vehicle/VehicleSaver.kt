package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.domain.Vehicle

sealed interface SaveResult {
    data class Saved(val car: Vehicle) : SaveResult

    /** O carro editado foi excluído: não há o que gravar. */
    data object Gone : SaveResult

    /** A foto escolhida sumiu antes de gravar. */
    data object PhotoLost : SaveResult

    /** Não gravou. [photoPath] é onde a foto do rascunho está agora. */
    data class Failed(val photoPath: String?) : SaveResult
}

/**
 * Grava o rascunho: move a foto para as salvas, grava o carro e, se a gravação falhar, devolve a foto.
 *
 * Na edição, o carro é lido de novo e só recebe o que este cadastro mudou em relação a [opened]:
 * o que outra tela gravou nesse meio-tempo fica.
 *
 * @param opened o carro como estava quando o cadastro abriu; `null` no carro novo.
 */
fun saveVehicle(draft: VehicleDraft, opened: Vehicle?, store: VehicleStore, images: VehicleImages): SaveResult {
    val current = opened?.let { car -> store.getVehicles().firstOrNull { it.id == car.id } ?: return SaveResult.Gone }
    val chosen = draft.photoPath.takeIf { draft.photoSelected || draft.only == FormStep.CONSUMPTION }
    if (chosen != null && images.isLost(chosen)) return SaveResult.PhotoLost
    val kept = chosen?.let { images.keep(it) ?: return SaveResult.Failed(draft.photoPath) }
    val edited = draft.toVehicle(opened, kept)
    val car = if (opened == null || current == null) edited else applyChanges(opened, edited, current)
    val written = if (current == null) store.add(car) else store.update(car)
    if (!written) {
        // Se a foto não voltar, o rascunho passa a apontar para onde ela ficou.
        val photo = if (kept != null && kept != chosen) images.release(kept) ?: kept else draft.photoPath
        return SaveResult.Failed(photo)
    }
    // Foto copiada e deixada de fora (ficou o desenho).
    if (chosen == null) images.discard(draft.photoPath)
    return SaveResult.Saved(car)
}

/** [current] com o que mudou de [opened] para [edited]. Campos que dependem um do outro vão juntos. */
internal fun applyChanges(opened: Vehicle, edited: Vehicle, current: Vehicle): Vehicle {
    fun <T> pick(field: (Vehicle) -> T): T = field(if (field(edited) != field(opened)) edited else current)

    val consumption = pick { Triple(it.engine, it.consumption, it.usage) }
    val routes = pick { it.city to it.road }
    val identity = pick { Triple(it.brand, it.model, it.version) }
    return current.copy(
        name = pick { it.name },
        engine = consumption.first,
        consumption = consumption.second,
        usage = consumption.third,
        city = routes.first,
        road = routes.second,
        brand = identity.first,
        model = identity.second,
        version = identity.third,
        tankLiters = pick { it.tankLiters },
        gasolineReminderKm = pick { it.gasolineReminderKm },
        body = pick { it.body },
        color = pick { it.color },
        photoPath = pick { it.photoPath }
    )
}
