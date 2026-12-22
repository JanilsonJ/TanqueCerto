package com.tanquecerto.app.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {

    private val catalog = Catalog(
        listOf(
            entry(year = "2021", version = "LTZ"),
            entry(year = "2022", version = "LT"),
            entry(year = "2021/2022"),
            entry(year = "2022", version = "AT"),
            entry(model = "Cruze", year = "2019"),
            entry(brand = "Citroën", model = "C3"),
            entry(brand = "Fiat", model = "Argo")
        )
    )

    @Test
    fun listsBrandsAndModelsAlphabetically() {
        assertEquals(listOf("Chevrolet", "Citroën", "Fiat"), catalog.brands())
        assertEquals(listOf("Cruze", "Onix"), catalog.models("Chevrolet"))
    }

    @Test
    fun listsYearsFromNewestToOldest() {
        assertEquals(listOf("2022", "2021/2022", "2021"), catalog.years("Chevrolet", "Onix"))
    }

    @Test
    fun listsVersionsOfOneYearInOrder() {
        assertEquals(listOf("AT", "LT"), catalog.versions("Chevrolet", "Onix", "2022").map { it.version })
    }

    @Test
    fun tellsWhichEditionsItCovers() {
        assertEquals(2019..2024, catalog.editionYears)
        assertTrue(Catalog(emptyList()).editionYears.isEmpty())
    }
}
