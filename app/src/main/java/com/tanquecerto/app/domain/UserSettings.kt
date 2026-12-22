package com.tanquecerto.app.domain

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class ButtonSide { LEFT, RIGHT }

/** Onde o botão flutuante ficou. [heightFraction] vai de 0 a 1 na área útil; `null` se nunca foi movido. */
data class ButtonPosition(val side: ButtonSide, val heightFraction: Float? = null)

/** O que a pessoa escolheu e vale também em outro aparelho. */
data class UserSettings(
    val theme: AppTheme,
    val autoCollapse: Boolean,
    val premiumWarningEnabled: Boolean,
    /** Reais a mais por litro, em [FuelRules.PREMIUM_TOLERANCE_RANGE]. */
    val premiumGasolineTolerance: Double,
    val buttonPosition: ButtonPosition
)
