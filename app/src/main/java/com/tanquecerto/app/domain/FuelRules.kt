package com.tanquecerto.app.domain

/** Constantes das regras de cálculo, em um lugar só. */
object FuelRules {
    /** Abaixo desta diferença relativa entre os dois tipos, a comparação é um empate. */
    const val TIE_THRESHOLD = 0.01

    /** Sem carro: abaixo desta razão o etanol tende a compensar. */
    const val ETHANOL_RULE_OF_THUMB = 0.70

    const val DEFAULT_TANK_LITERS = 50
    const val DEFAULT_PREMIUM_TOLERANCE = 0.15
}
