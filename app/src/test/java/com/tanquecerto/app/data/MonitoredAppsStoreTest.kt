package com.tanquecerto.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoredAppsStoreTest {
    private val preferences = InMemoryPreferences()
    private val store = MonitoredAppsStore(preferences)

    private fun seed(vararg packages: String) =
        preferences.edit().putStringSet("target_package_names", packages.toSet()).apply()

    @Test
    fun choosingAnAppKeepsTheOthersEvenTheUninstalledOnes() {
        seed("com.abc", "com.removido")

        store.setMonitored("com.novo", true)
        assertEquals(setOf("com.abc", "com.removido", "com.novo"), store.selected())

        store.setMonitored("com.abc", false)
        assertEquals(
            setOf("com.removido", "com.novo"),
            preferences.getStringSet("target_package_names", null)
        )
    }

    @Test
    fun replacingLeavesOnlyTheNewOnesAndTellsWhenTheDiskFails() {
        seed("com.abc")
        var changes = 0
        val subscription = store.observe { changes++ }

        assertTrue(store.replaceAll(setOf("com.novo")))
        assertEquals(setOf("com.novo"), store.selected())
        assertEquals(1, changes)

        subscription.cancel()
        preferences.commitSucceeds = false
        assertFalse(store.replaceAll(emptySet()))
        assertEquals(1, changes)
    }
}
