package com.tanquecerto.app.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListTest {
    private val network = InstalledApp("com.coffeeincode.postoaki.rede", "Rede Avenida")
    private val station = InstalledApp("br.a", "AutoPosto Central")
    private val maps = InstalledApp("br.mapas", "Mapas")
    private val agenda = InstalledApp("br.agenda", "Ágenda")
    private val apps = listOf(maps, station, agenda, network)

    private fun rows(selected: Set<String> = emptySet(), query: String = "") = appRows(apps, selected, query)

    private fun labels(rows: List<AppRow>) = rows.filterIsInstance<AppRow.App>().map { it.app.label }

    @Test
    fun splitsFuelAppsFromTheOthersWithPostoAkiFirst() {
        val rows = rows()

        assertEquals(AppRow.Heading(AppSection.FUEL), rows[0])
        assertEquals(AppRow.Heading(AppSection.OTHER), rows[3])
        // O acento não joga o nome para o fim.
        assertEquals(listOf("Rede Avenida", "AutoPosto Central", "Ágenda", "Mapas"), labels(rows))
        assertEquals(AppRow.Footer, rows.last())
    }

    @Test
    fun postoAkiIsAlwaysActiveAndOnlyChosenAppsAreChecked() {
        val rows = rows(selected = setOf("br.mapas", network.packageName, "br.desinstalado"))
            .filterIsInstance<AppRow.App>()

        assertTrue(rows.first().alwaysActive)
        assertFalse(rows.first().checked)
        assertEquals(listOf("Mapas"), rows.filter { it.checked }.map { it.app.label })
        assertEquals(listOf(true, false, true, false), rows.map { it.first })
        assertEquals(listOf(false, true, false, true), rows.map { it.last })
    }

    @Test
    fun searchIgnoresAccentsAndCaseAndDropsEmptySections() {
        val rows = rows(query = "  AGEN ")

        assertEquals(listOf("Ágenda"), labels(rows))
        assertEquals(AppRow.Heading(AppSection.OTHER), rows.first())
        assertEquals(3, rows.size)
    }

    @Test
    fun searchDoesNotLookAtThePackageName() {
        assertEquals(emptyList<AppRow>(), rows(query = "coffeeincode"))
    }

    @Test
    fun deducesFuelAppsFromWholeWordsOfTheName() {
        val fuel = listOf("Posto Shell", "MeuPosto", "Abastece Aí", "Combustível Barato", "Autoposto BR")
        val other = listOf("Meu Imposto de Renda", "Composto", "Aposta", "Refuel")

        fuel.forEach { assertTrue(it, isFuelApp(InstalledApp("br.x", it))) }
        other.forEach { assertFalse(it, isFuelApp(InstalledApp("br.x", it))) }
    }
}
