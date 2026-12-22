package com.tanquecerto.app.ui.onboarding

import android.os.Build
import com.tanquecerto.app.WidgetStatus

/** O que a tela de ativação mostra. */
internal sealed interface OnboardingState {
    /** O widget já está ligado: não há o que pedir. */
    data object Done : OnboardingState

    data class Asking(
        val advancedProtection: Boolean,
        /** Chave ligada com o serviço encerrado: o pedido vira "religar". */
        val stalled: Boolean,
        val offerRestrictedHelp: Boolean
    ) : OnboardingState
}

/** A "Configuração restrita" só existe a partir do Android 13. */
private const val FIRST_SDK_WITH_RESTRICTED_SETTINGS = Build.VERSION_CODES.TIRAMISU

internal fun onboardingState(
    status: WidgetStatus,
    advancedProtection: Boolean,
    returnedFromSettings: Boolean,
    sdk: Int
): OnboardingState = if (status == WidgetStatus.ON) {
    OnboardingState.Done
} else {
    OnboardingState.Asking(
        advancedProtection = advancedProtection,
        // Com a Proteção Avançada, desligar e ligar não resolve, nem liberar a configuração restrita.
        stalled = status == WidgetStatus.STALLED && !advancedProtection,
        offerRestrictedHelp = returnedFromSettings && status == WidgetStatus.OFF && !advancedProtection &&
            sdk >= FIRST_SDK_WITH_RESTRICTED_SETTINGS
    )
}
