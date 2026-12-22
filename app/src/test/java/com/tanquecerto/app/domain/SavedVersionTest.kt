package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedVersionTest {
    @Test
    fun splitsWhatTheOldAndTheNewFormSave() {
        val saved = SavedVersion("10MT HB 1.0 - 12 V M-6", "2024")

        assertEquals("10MT HB 1.0 - 12 V M-6 • 2024", saved.stored())
        assertEquals(saved, SavedVersion.parse(saved.stored()))
        assertEquals("2021/2022", SavedVersion.parse("Vision • 2021/2022")?.year)
    }

    @Test
    fun theEditionThatCameInsideTheNameIsNotShownTwice() {
        assertEquals("1.6 Flex Aut.", SavedVersion.parse("1.6 Flex Aut. • 2021/2022 • 2021")?.label)
        assertEquals("10MT HB", SavedVersion.parse("10MT HB • 2024")?.label)
    }

    @Test
    fun aTypedVersionHasNoEdition() {
        assertNull(SavedVersion.parse("2019 turbo"))
        assertNull(SavedVersion.parse("LT • completo"))
        assertNull(SavedVersion.parse(""))
    }
}
