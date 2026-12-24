package com.tanquecerto.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityAccessTest {
    @Test
    fun runningServiceIsOn() {
        assertEquals(WidgetStatus.ON, AccessibilityAccess.widgetStatus(declared = true, running = true, switchedOn = true))
        // A lista do Android manda, mesmo que a chave salva ainda não tenha sido atualizada.
        assertEquals(WidgetStatus.ON, AccessibilityAccess.widgetStatus(declared = true, running = true, switchedOn = false))
    }

    @Test
    fun switchOnWithoutServiceIsStalled() {
        assertEquals(WidgetStatus.STALLED, AccessibilityAccess.widgetStatus(declared = true, running = false, switchedOn = true))
    }

    @Test
    fun switchOffIsOff() {
        assertEquals(WidgetStatus.OFF, AccessibilityAccess.widgetStatus(declared = true, running = false, switchedOn = false))
    }

    /** A chave pode ter ficado ligada de uma versão que tinha o serviço. */
    @Test
    fun withoutTheDeclarationItIsAlwaysBlocked() {
        for (running in listOf(true, false)) for (switchedOn in listOf(true, false)) {
            assertEquals(WidgetStatus.BLOCKED, AccessibilityAccess.widgetStatus(declared = false, running, switchedOn))
        }
    }
}
