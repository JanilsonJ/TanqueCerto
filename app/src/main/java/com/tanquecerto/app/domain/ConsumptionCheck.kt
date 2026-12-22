package com.tanquecerto.app.domain

/** Consumos dentro da faixa que ainda assim merecem uma conferida. Não bloqueia o cadastro. */
object ConsumptionCheck {
    private const val LOWEST_USUAL_RATIO = 0.5

    /** Etanol rendendo tanto quanto a gasolina, ou mais, ou menos da metade dela. */
    fun isUnusual(ethanolKmPerLiter: Double, gasolineKmPerLiter: Double): Boolean =
        ethanolKmPerLiter >= gasolineKmPerLiter || ethanolKmPerLiter < gasolineKmPerLiter * LOWEST_USUAL_RATIO
}
