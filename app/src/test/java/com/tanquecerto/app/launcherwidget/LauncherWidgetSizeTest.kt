package com.tanquecerto.app.launcherwidget

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherWidgetSizeTest {
    @Test
    fun picksTheLargestLayoutThatFits() {
        assertEquals(LauncherWidgetSize.COMPACT, LauncherWidgetSize.fitting(150f, 60f))
        assertEquals(LauncherWidgetSize.WIDE, LauncherWidgetSize.fitting(300f, 60f))
        assertEquals(LauncherWidgetSize.TALL, LauncherWidgetSize.fitting(150f, 150f))
        assertEquals(LauncherWidgetSize.LARGE, LauncherWidgetSize.fitting(300f, 150f))
    }

    @Test
    fun fallsBackToTheCompactWhenNothingFits() {
        assertEquals(LauncherWidgetSize.COMPACT, LauncherWidgetSize.fitting(0f, 0f))
    }
}
