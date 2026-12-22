package com.tanquecerto.app.ui.about

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutRulesTest {
    private fun tapped(times: Int) = (1..times).fold(Diagnostics()) { state, _ -> state.tap() }

    @Test
    fun seventhTapUnlocksTheDiagnostics() {
        assertFalse(tapped(6).unlocked)
        assertTrue(tapped(7).unlocked)
        assertEquals(tapped(7), tapped(20))
    }

    @Test
    fun loggingAlreadyOnShowsTheSwitch() {
        assertTrue(Diagnostics(loggingOn = true).unlocked)
    }

    @Test
    fun catalogShowsTheFirstAndLastEdition() {
        assertEquals(CatalogStatus.Ready(2009, 2026), catalogStatus(2009..2026))
        assertEquals(CatalogStatus.Failed, catalogStatus(IntRange.EMPTY))
    }

    @Test
    fun reflowJoinsWrappedLinesAndKeepsParagraphsAndRules() {
        val wrapped = "-------\r\nTITLE 1.1\r\n-------\r\n\r\nfirst line\r\nsecond line\r\n\r\n\r\nother\r\n"
        val rule = "-".repeat(20)
        assertEquals("$rule\nTITLE 1.1\n$rule\n\nfirst line second line\n\nother", reflow(wrapped))
    }

    @Test
    fun reflowKeepsEveryWordOfTheShippedLicense() {
        val license = File("src/main/assets/licenses/figtree_OFL.txt").readText()
        // As linhas de traços são encurtadas de propósito; o resto é palavra por palavra.
        val words = { text: String -> text.split(Regex("\\s+")).filter { it.isNotEmpty() && !it.startsWith("-----") } }
        assertEquals(words(license), words(reflow(license)))
    }

    @Test
    fun reflowKeepsHeadingsApartButNotTheCapitalsOfAParagraph() {
        assertEquals("PERMISSION & CONDITIONS\nPermission is granted", reflow("PERMISSION & CONDITIONS\nPermission is\ngranted"))
        assertEquals("THE FONT IS PROVIDED AS IS, WITHOUT ANY WARRANTY OF ANY KIND", reflow("THE FONT IS PROVIDED AS IS, WITHOUT ANY\nWARRANTY OF ANY KIND"))
    }
}
