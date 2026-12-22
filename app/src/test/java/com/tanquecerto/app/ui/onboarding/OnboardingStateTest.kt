package com.tanquecerto.app.ui.onboarding

import com.tanquecerto.app.WidgetStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingStateTest {
    private fun state(
        status: WidgetStatus,
        protection: Boolean = false,
        returned: Boolean = false,
        sdk: Int = 34
    ) = onboardingState(status, protection, returned, sdk)

    private fun asking(protection: Boolean = false, stalled: Boolean = false, help: Boolean = false) =
        OnboardingState.Asking(protection, stalled, help)

    @Test
    fun runningServiceEndsTheScreen() {
        assertEquals(OnboardingState.Done, state(WidgetStatus.ON, protection = true, returned = true))
    }

    @Test
    fun restrictedHelpOnlyAfterReturningWithTheSwitchOff() {
        assertEquals(asking(), state(WidgetStatus.OFF))
        assertEquals(asking(help = true), state(WidgetStatus.OFF, returned = true))
        // Chave ligada não é bloqueio: é serviço parado.
        assertEquals(asking(stalled = true), state(WidgetStatus.STALLED, returned = true))
    }

    @Test
    fun noRestrictedHelpBeforeAndroid13() {
        assertEquals(asking(), state(WidgetStatus.OFF, returned = true, sdk = 32))
        assertEquals(asking(help = true), state(WidgetStatus.OFF, returned = true, sdk = 33))
    }

    @Test
    fun advancedProtectionReplacesTheOtherAdvice() {
        assertEquals(asking(protection = true), state(WidgetStatus.OFF, protection = true, returned = true))
        assertEquals(asking(protection = true), state(WidgetStatus.STALLED, protection = true))
    }
}
