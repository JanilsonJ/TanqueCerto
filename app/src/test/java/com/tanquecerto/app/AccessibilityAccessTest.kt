package com.tanquecerto.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityAccessTest {
    @Test
    fun runningServiceIsOn() {
        assertEquals(WidgetStatus.ON, AccessibilityAccess.widgetStatus(running = true, switchedOn = true))
        // A lista do Android manda, mesmo que a chave salva ainda não tenha sido atualizada.
        assertEquals(WidgetStatus.ON, AccessibilityAccess.widgetStatus(running = true, switchedOn = false))
    }

    @Test
    fun switchOnWithoutServiceIsStalled() {
        assertEquals(WidgetStatus.STALLED, AccessibilityAccess.widgetStatus(running = false, switchedOn = true))
    }

    @Test
    fun switchOffIsOff() {
        assertEquals(WidgetStatus.OFF, AccessibilityAccess.widgetStatus(running = false, switchedOn = false))
    }
}
