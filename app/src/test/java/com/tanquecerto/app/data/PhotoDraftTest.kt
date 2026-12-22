package com.tanquecerto.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoDraftTest {
    private val discarded = mutableListOf<String>()

    private fun draft(original: String?, current: String? = original) = PhotoDraft(original, current, discarded::add)

    @Test
    fun replacingAnUnsavedPhotoDiscardsIt() {
        val draft = draft(original = null)

        draft.choose("a.jpg")
        draft.choose("b.jpg")

        assertEquals("b.jpg", draft.current)
        assertEquals(listOf("a.jpg"), discarded)
    }

    @Test
    fun removingAnUnsavedPhotoDiscardsIt() {
        val draft = draft(original = null)

        draft.choose("a.jpg")
        draft.choose(null)

        assertNull(draft.current)
        assertEquals(listOf("a.jpg"), discarded)
    }

    @Test
    fun abandoningDiscardsOnlyWhatWasNotSaved() {
        val draft = draft(original = "salva.jpg")
        draft.choose("nova.jpg")

        draft.abandon()

        assertEquals(listOf("nova.jpg"), discarded)
    }

    @Test
    fun theSavedPhotoIsNeverDiscarded() {
        val draft = draft(original = "salva.jpg")

        draft.choose(null)
        draft.choose("salva.jpg")
        draft.abandon()

        assertEquals(emptyList<String>(), discarded)
    }

    @Test
    fun restoredDraftStillOwnsThePendingPhoto() {
        draft(original = "salva.jpg", current = "nova.jpg").abandon()

        assertEquals(listOf("nova.jpg"), discarded)
    }
}
