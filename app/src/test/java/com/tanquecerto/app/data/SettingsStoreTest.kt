package com.tanquecerto.app.data

import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.history.ReminderDismissal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreTest {
    private val preferences = InMemoryPreferences()
    private val store = SettingsStore(preferences)

    @Test
    fun hasTheDocumentedDefaults() {
        assertEquals(0.15, store.premiumGasolineTolerance, 0.0)
        assertTrue(store.premiumWarningEnabled)
        assertTrue(store.autoCollapse)
        assertFalse(store.detailedLogging)
        assertEquals(0L, store.activationRequestedAt)
        assertEquals(AppTheme.SYSTEM, store.theme)
        assertEquals(ButtonPosition(ButtonSide.RIGHT, null), store.buttonPosition)
        assertNull(store.legacyTankLiters)
    }

    @Test
    fun readsValuesSavedByTheCurrentVersion() {
        preferences.edit()
            .putFloat("premium_gasoline_tolerance", 0.35f)
            .putInt("default_tank_capacity", 44)
            .putString("widget_position", "LEFT")
            .putBoolean("auto_collapse", false)
            .putBoolean("detailed_logging", true)
            .putBoolean("onboarding_shown", true)
            .putLong("activation_requested_at", 123L)
            .apply()

        assertEquals(0.35, store.premiumGasolineTolerance, 0.0)
        assertEquals(44, store.legacyTankLiters)
        assertEquals(ButtonPosition(ButtonSide.LEFT, null), store.buttonPosition)
        assertFalse(store.autoCollapse)
        assertTrue(store.detailedLogging)
        assertEquals(123L, store.activationRequestedAt)
    }

    @Test
    fun oldToleranceOutsideTheRangeBecomesTheNearestLimit() {
        preferences.edit().putFloat("premium_gasoline_tolerance", 0f).apply()
        assertEquals(0.05, store.premiumGasolineTolerance, 0.0)

        preferences.edit().putFloat("premium_gasoline_tolerance", 5f).apply()
        assertEquals(1.0, store.premiumGasolineTolerance, 0.0)
    }

    @Test
    fun savesUnderTheExistingKeys() {
        store.premiumGasolineTolerance = 0.2
        store.premiumWarningEnabled = false
        store.autoCollapse = false
        store.detailedLogging = true
        store.activationRequestedAt = 99L
        store.theme = AppTheme.DARK

        assertEquals(0.2f, preferences.getFloat("premium_gasoline_tolerance", 0f), 0f)
        assertFalse(preferences.getBoolean("auto_collapse", true))
        assertTrue(preferences.getBoolean("detailed_logging", false))
        assertEquals(99L, preferences.getLong("activation_requested_at", 0L))
        val reopened = SettingsStore(preferences)
        assertFalse(reopened.premiumWarningEnabled)
        assertEquals(AppTheme.DARK, reopened.theme)
    }

    @Test
    fun remembersTheButtonPosition() {
        store.buttonPosition = ButtonPosition(ButtonSide.LEFT, 0.25f)

        assertEquals(ButtonPosition(ButtonSide.LEFT, 0.25f), store.buttonPosition)
        assertEquals("LEFT", preferences.getString("widget_position", null))

        store.buttonPosition = ButtonPosition(ButtonSide.RIGHT, 3f)
        assertEquals(ButtonPosition(ButtonSide.RIGHT, 1f), store.buttonPosition)

        store.buttonPosition = ButtonPosition(ButtonSide.RIGHT)
        assertNull(store.buttonPosition.heightFraction)
    }

    @Test
    fun restoresEverythingInOneWriteAndLeavesTheDiagnosticsAlone() {
        val settings = UserSettings(
            theme = AppTheme.DARK,
            autoCollapse = false,
            premiumWarningEnabled = false,
            premiumGasolineTolerance = 0.35,
            buttonPosition = ButtonPosition(ButtonSide.LEFT, 0.25f)
        )
        store.detailedLogging = true
        val writes = preferences.writes

        assertTrue(store.restore(settings))

        assertEquals(settings, store.userSettings())
        assertEquals(writes + 1, preferences.writes)
        assertTrue(store.detailedLogging)

        val neverMoved = settings.copy(buttonPosition = ButtonPosition(ButtonSide.RIGHT))
        preferences.commitSucceeds = false
        assertFalse(store.restore(neverMoved))
        preferences.commitSucceeds = true
        assertTrue(store.restore(neverMoved))
        assertEquals(neverMoved, store.userSettings())
    }

    @Test
    fun remembersTheDismissedReminderOfEachVehicle() {
        store.dismissReminder("onix", ReminderDismissal("a|b", 10_000))

        assertEquals(ReminderDismissal("a|b", 10_000), store.dismissedReminder("onix"))
        assertNull(store.dismissedReminder("biz"))

        // Restaurar um backup neste aparelho não mexe no que foi dispensado nele.
        store.restore(store.userSettings())
        assertEquals(ReminderDismissal("a|b", 10_000), store.dismissedReminder("onix"))
    }

    @Test
    fun observerHearsChangesUntilCancelled() {
        var calls = 0
        val subscription = store.observe { calls++ }

        store.theme = AppTheme.LIGHT
        assertEquals(1, calls)

        subscription.cancel()
        store.theme = AppTheme.DARK
        assertEquals(1, calls)
    }
}
