package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.catalog.Catalog
import com.tanquecerto.app.data.catalog.CatalogSearch
import com.tanquecerto.app.data.catalog.LoadedCatalog
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.data.catalog.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchContentTest {
    private val manual = entry()
    private val automatic = entry(version = "10TAT LT 1.0T - 12 V A-6")
    private val unknown = entry(version = "JOY")
    private val plus = entry(model = "Onix Plus")
    private val old = entry(year = "2023")

    private val catalog = Catalog(listOf(manual, automatic, unknown, plus, old))
    private val loaded = LoadedCatalog(catalog, CatalogSearch(catalog))

    private fun content(query: String = "", filter: Transmission? = null) =
        searchContent(loaded, SearchInput(query, filter = filter))

    @Test
    fun startsWithTheBrandsAndDrillsDown() {
        assertEquals(SearchContent.Brands(listOf("Chevrolet")), content())
        assertEquals(
            SearchContent.Years("Chevrolet", "Onix", listOf("2024", "2023")),
            searchContent(loaded, SearchInput("", "Chevrolet", "Onix"))
        )
    }

    @Test
    fun withoutAYearListsModelsAndYears() {
        val results = content("onix") as SearchContent.Results

        assertEquals(listOf("Onix 2024", "Onix 2023", "Onix Plus 2024"), results.cars.map { "${it.model} ${it.year}" })
    }

    @Test
    fun withModelAndYearListsTheVersionsByModel() {
        val versions = content("onix 2024") as SearchContent.Versions

        assertEquals(listOf("Onix", "Onix Plus"), versions.groups.map { it.car.model })
    }

    @Test
    fun aBrandAndAYearStillAskForTheModel() {
        assertTrue(content("chevrolet 2024") is SearchContent.Results)
    }

    @Test
    fun transmissionFilterNeedsBothKindsAndHidesTheUnidentified() {
        val all = content("onix 2024") as SearchContent.Versions
        val onlyAutomatic = content("onix 2024", Transmission.AUTOMATIC) as SearchContent.Versions
        val noChoice = content("onix 2023", Transmission.AUTOMATIC) as SearchContent.Versions

        assertTrue(all.canFilter)
        assertTrue(unknown in all.groups.first().entries)
        assertEquals(listOf(automatic), onlyAutomatic.groups.flatMap { it.entries })
        assertNull(noChoice.filter)
        assertEquals(listOf(old), noChoice.groups.flatMap { it.entries })
    }

    @Test
    fun noResultNamesTheSearchAndTheEditions() {
        assertEquals(SearchContent.NoResult("opala 1988", 2023..2024), content(" opala 1988 "))
    }
}
