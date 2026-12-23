package com.tanquecerto.app.ui.garage

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.DiscardReason
import com.tanquecerto.app.domain.history.DiscardedStretch
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.expenses.fullDate
import java.time.Instant
import java.time.ZoneId

// Os textos do consumo na Garagem, montados a partir do estado.

/** A linha da tabela como o leitor de tela a diz: combustível, cadastro, medido e a nota. */
internal fun Context.spokenConsumption(row: ConsumptionRow): String {
    fun spoken(kmPerLiter: Double) = getString(R.string.garage_spoken_value, Formatters.consumption(kmPerLiter))
    val registered = row.registered?.let(::spoken) ?: getString(R.string.garage_spoken_unknown)
    val start = getString(R.string.garage_spoken_row, getString(row.type.fullName), registered)
    val measured = when (val cell = row.measured) {
        null -> return start
        is MeasuredCell.Ready -> spoken(cell.kmPerLiter)
        is MeasuredCell.InUse -> spoken(cell.kmPerLiter)
        is MeasuredCell.NeedsMore -> spoken(cell.kmPerLiter)
        MeasuredCell.Missing -> return getString(R.string.garage_spoken_missing, start)
    }
    val sentence = getString(R.string.garage_spoken_measured, start, measured)
    val note = noteOf(row.measured)?.let(::getString)
    return if (note == null) sentence else "$sentence. $note"
}

/** O que vai embaixo da linha; nulo quando o valor não precisa de explicação. */
internal fun noteOf(cell: MeasuredCell?): Int? = when (cell) {
    is MeasuredCell.InUse -> R.string.consumption_in_use
    is MeasuredCell.NeedsMore -> R.string.consumption_needs_more
    is MeasuredCell.Ready, MeasuredCell.Missing, null -> null
}

/** De quando a quando foi o trecho e por que ficou de fora. */
internal fun Context.discardedText(discarded: DiscardedStretch, car: Vehicle, zone: ZoneId): Pair<String, String> {
    val stretch = discarded.stretch
    fun date(refuel: Refuel) = fullDate(Instant.ofEpochMilli(refuel.atMillis).atZone(zone).toLocalDate())
    val title = getString(R.string.consumption_discarded_dates, date(stretch.refuels.first()), date(stretch.refuels.last()))
    val reason = when (discarded.reason) {
        DiscardReason.MISSED_REFUEL -> getString(R.string.consumption_reason_missed)
        DiscardReason.MIXED_FUEL -> getString(R.string.consumption_reason_mixed)
        DiscardReason.ODOMETER_NOT_GROWING -> getString(R.string.consumption_reason_odometer)
        DiscardReason.OUT_OF_RANGE -> getString(
            R.string.consumption_reason_range,
            Formatters.consumption(stretch.kmPerLiter),
            car.kind.consumptionRange.start.toInt(),
            car.kind.consumptionRange.endInclusive.toInt()
        )
        DiscardReason.FAR_FROM_REGISTERED -> {
            // Só há este motivo num trecho de um tipo só, com consumo no cadastro.
            val registered = requireNotNull(car.pumpKmPerLiter(stretch.types.single()))
            getString(
                R.string.consumption_reason_far,
                Formatters.consumption(stretch.kmPerLiter),
                Formatters.consumption(registered)
            )
        }
    }
    return title to reason
}
