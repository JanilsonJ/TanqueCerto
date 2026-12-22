package com.tanquecerto.app.ui.settings

import com.tanquecerto.app.data.InMemoryPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoredAppsTest {
    private val labels = mapOf(
        "br.postoaki.a" to "Rede Avenida",
        "br.postoaki.b" to "Zeta Postos",
        "com.abc" to "Abastece",
        "com.copia" to "Rede Avenida"
    )

    private fun names(postoAki: List<String>, selected: Set<String>) =
        MonitoredApps.orderNames(postoAki, selected, labels::get)

    @Test
    fun postoAkiComesFirstEvenWhenAnotherNameSortsBefore() {
        assertEquals(
            listOf("Rede Avenida", "Zeta Postos", "Abastece"),
            names(listOf("br.postoaki.b", "br.postoaki.a"), setOf("com.abc"))
        )
    }

    @Test
    fun doesNotRepeatPackageOrName() {
        assertEquals(
            listOf("Rede Avenida"),
            names(listOf("br.postoaki.a"), setOf("br.postoaki.a", "com.copia"))
        )
    }

    @Test
    fun choosingAnAppKeepsTheOthersEvenTheUninstalledOnes() {
        val preferences = InMemoryPreferences()
        preferences.edit().putStringSet("target_package_names", setOf("com.abc", "com.removido")).apply()

        MonitoredApps.setMonitored(preferences, "com.novo", true)
        assertEquals(setOf("com.abc", "com.removido", "com.novo"), MonitoredApps.selected(preferences))

        MonitoredApps.setMonitored(preferences, "com.abc", false)
        assertEquals(
            setOf("com.removido", "com.novo"),
            preferences.getStringSet("target_package_names", null)
        )
    }

    @Test
    fun uninstalledAppIsNotCounted() {
        assertEquals(listOf("Abastece"), names(emptyList(), setOf("com.abc", "com.removido")))
    }
}
