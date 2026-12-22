package com.tanquecerto.app.domain

/** Constantes das regras de cálculo, em um lugar só. */
object FuelRules {
    /** Abaixo desta diferença relativa entre os dois tipos, a comparação é um empate. */
    const val TIE_THRESHOLD = 0.01

    /** Etanol anidro na gasolina dos ensaios do Inmetro (E22). */
    const val TABLE_ETHANOL_SHARE = 0.22

    /**
     * Etanol anidro na comum e na aditivada vendidas nos postos. 32% é temporário: Resolução CNPE
     * nº 9/2026, 180 dias desde 01/08/2026, prorrogável uma vez. A premium tem 25%, mas o leitor
     * não a distingue da aditivada.
     */
    const val PUMP_ETHANOL_SHARE = 0.32

    // Poder calorífico inferior (kcal/kg) x densidade (kg/L): BEN 2026 da EPE, tabela VIII.9.
    private const val PURE_GASOLINE_KCAL_PER_LITER = 10_400 * 0.742
    private const val ANHYDROUS_ETHANOL_KCAL_PER_LITER = 6_750 * 0.791

    /**
     * Quanto a gasolina do posto rende em relação à da tabela, estimado pela energia por litro.
     * Não é medição.
     */
    val PUMP_GASOLINE_YIELD = blendEnergy(PUMP_ETHANOL_SHARE) / blendEnergy(TABLE_ETHANOL_SHARE)

    /** A regra dos 70%, que supõe a gasolina da tabela. */
    private const val TABLE_RULE_OF_THUMB = 0.70

    /** Sem carro: abaixo desta razão o etanol tende a compensar. */
    val ETHANOL_RULE_OF_THUMB = TABLE_RULE_OF_THUMB / PUMP_GASOLINE_YIELD

    const val DEFAULT_PREMIUM_TOLERANCE = 0.15

    /** Faixa do aviso da aditivada, em reais a mais por litro. */
    val PREMIUM_TOLERANCE_RANGE: ClosedFloatingPointRange<Double> = 0.05..1.00

    private fun blendEnergy(ethanolShare: Double) =
        PURE_GASOLINE_KCAL_PER_LITER * (1 - ethanolShare) + ANHYDROUS_ETHANOL_KCAL_PER_LITER * ethanolShare
}
