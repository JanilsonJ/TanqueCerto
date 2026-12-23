package com.tanquecerto.app.domain.history

/** Um hodômetro que não combina com o de outro registro do mesmo veículo. */
sealed interface OdometerConflict {
    val with: Refuel

    /** Menor que o de um abastecimento anterior. */
    data class BelowEarlier(override val with: Refuel) : OdometerConflict

    /** Maior que o de um abastecimento posterior, lançado antes deste. */
    data class AboveLater(override val with: Refuel) : OdometerConflict
}

/** O painel pode ter sido trocado: a tela avisa, mas não impede. */
object OdometerCheck {
    /** [others] são os outros registros do veículo, em qualquer ordem, sem o que está sendo editado. */
    fun conflict(km: Int, atMillis: Long, others: List<Refuel>): OdometerConflict? {
        val known = others.filter { it.odometerKm != null }
        val highestBefore = known.filter { it.atMillis < atMillis }.maxByOrNull { requireNotNull(it.odometerKm) }
        if (highestBefore != null && km < requireNotNull(highestBefore.odometerKm)) {
            return OdometerConflict.BelowEarlier(highestBefore)
        }
        val lowestAfter = known.filter { it.atMillis > atMillis }.minByOrNull { requireNotNull(it.odometerKm) }
        return lowestAfter
            ?.takeIf { km > requireNotNull(it.odometerKm) }
            ?.let(OdometerConflict::AboveLater)
    }
}
