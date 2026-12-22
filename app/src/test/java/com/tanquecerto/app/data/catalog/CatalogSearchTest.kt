package com.tanquecerto.app.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogSearchTest {

    private val onixOld = entry(year = "2023")
    private val onixPremier = entry(version = "PREMIER 1.0T - 12V A-6")
    private val onixLt = entry(version = "LT 1.0 - 12 V M-6")
    private val onixPlus = entry(model = "Onix Plus", year = "2026", version = "LT 1.0T - 12V A-6")
    private val tCross = entry(brand = "Volkswagen", model = "T-Cross", version = "200 TSI A-6")
    private val cactus = entry(brand = "Citroën", model = "C4 Cactus", version = "FEEL 1.6 16v M-5")
    private val hb20x = entry(brand = "Hyundai", model = "HB20X", year = "2021/2022", version = "Vision 1.6-16V M-6")

    private val search = CatalogSearch(Catalog(listOf(onixOld, onixPremier, onixLt, onixPlus, tCross, cactus, hb20x)))

    @Test
    fun putsTheExactModelFirstThenNewestYearThenVersion() {
        assertEquals(listOf(onixLt, onixPremier, onixOld, onixPlus), search.search("onix"))
        assertEquals(listOf(onixPlus), search.search("onix plus"))
    }

    @Test
    fun requiresEveryTypedWordToStartSomeWord() {
        assertEquals(listOf(onixPremier), search.search("chev onix 2024 prem"))
        assertEquals(emptyList<CatalogEntry>(), search.search("nix"))
        assertEquals(emptyList<CatalogEntry>(), search.search("opala 1988"))
    }

    @Test
    fun ignoresAccentCaseAndHyphen() {
        assertEquals(listOf(cactus), search.search("CITROEN cactus"))
        assertEquals(listOf(cactus), search.search("citroën"))
        listOf("tcross", "t-cross", "T Cross", "cross").forEach { assertEquals(it, listOf(tCross), search.search(it)) }
    }

    @Test
    fun knowsVwAndTheSecondYearOfAnEdition() {
        assertEquals(listOf(tCross), search.search("vw"))
        assertEquals(listOf(hb20x), search.search("2022"))
    }

    @Test
    fun returnsNothingForABlankQuery() {
        assertEquals(emptyList<CatalogEntry>(), search.search("  - "))
    }
}
