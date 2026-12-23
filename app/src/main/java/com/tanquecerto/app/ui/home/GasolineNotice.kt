package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.GasolineReminder
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.ReminderDismissal

/** O aviso do tanque de gasolina no Início. [dismissal] é o que gravar se a pessoa o dispensar. */
data class GasolineNotice(val kmSince: Int, val intervalKm: Int, val dismissal: ReminderDismissal)

/**
 * Só com a conta feita e vencida. Quando não dá para contar, o Início se cala: a edição do veículo
 * diz por quê. [refuels] é só dos abastecimentos de [car].
 */
fun gasolineNotice(car: Vehicle, refuels: List<Refuel>, dismissed: ReminderDismissal?): GasolineNotice? {
    val intervalKm = car.gasolineReminderKm ?: return null
    val last = refuels.maxWithOrNull(Refuel.chronological) ?: return null
    return when (val reminder = GasolineReminder.of(refuels, intervalKm)) {
        is GasolineReminder.Known -> GasolineNotice(
            reminder.kmSince, intervalKm, ReminderDismissal(last.id, intervalKm)
        ).takeIf { reminder.isDue && it.dismissal != dismissed }
        is GasolineReminder.Unknown -> null
    }
}
