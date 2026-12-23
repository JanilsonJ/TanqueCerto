package com.tanquecerto.app.ui.backup

import com.tanquecerto.app.domain.backup.BackupVehicle
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.VehicleConflict
import com.tanquecerto.app.domain.backup.fullFile
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.onix
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportScreenTest {
    private val conflict = VehicleConflict(motorcycle.copy(name = "Outra"), BackupVehicle(motorcycle), samePhoto = true)
    private val stored = StoredData(listOf(conflict.stored), refuelIds = setOf("1", "2", "3"), priceReadings = 0, unreadable = 0)
    private val empty = StoredData(emptyList(), refuelIds = emptySet(), priceReadings = 0, unreadable = 0)

    private fun full(
        stored: StoredData,
        mode: ImportMode,
        choices: Map<String, ConflictChoice> = emptyMap(),
        notice: ImportNotice? = null
    ) = importScreen(
        ImportStage.Reviewing(ImportReview.Full(fullFile, stored, listOf(conflict)), notice), mode, choices
    ) as ImportScreen.Full

    @Test
    fun mergingAsksAboutEachConflictAndErasesNothing() {
        val screen = full(stored, ImportMode.MERGE)

        assertTrue(screen.asksMode)
        assertEquals(listOf(onix.name, motorcycle.name), screen.vehicleNames)
        assertEquals(listOf(ConflictRow(conflict, ConflictChoice.KEEP_STORED)), screen.conflicts)
        assertNull(screen.erased)
        assertEquals(
            ConflictChoice.KEEP_BOTH,
            full(stored, ImportMode.MERGE, mapOf("moto" to ConflictChoice.KEEP_BOTH)).conflicts.single().choice
        )
    }

    @Test
    fun replacingSaysWhatIsErasedAndAsksNothingElse() {
        val screen = full(stored, ImportMode.REPLACE)

        assertEquals(stored, screen.erased)
        assertTrue(screen.conflicts.isEmpty())
    }

    /** Com o app vazio, o modo escolhido antes não importa, e não há aviso de perda a dar. */
    @Test
    fun emptyAppIsNotAskedAnything() {
        val screen = full(empty, ImportMode.MERGE)

        assertFalse(screen.asksMode)
        assertEquals(ImportMode.REPLACE, screen.mode)
        assertNull(screen.erased)
    }

    @Test
    fun writingKeepsTheReviewOnScreenAndBusy() {
        val review = ImportReview.Full(fullFile, stored, emptyList())

        assertTrue((importScreen(ImportStage.Applying(review), ImportMode.MERGE, emptyMap()) as ImportScreen.Full).busy)
        assertEquals(
            ImportNotice.NOT_SAVED,
            full(stored, ImportMode.MERGE, notice = ImportNotice.NOT_SAVED).notice
        )
    }

    @Test
    fun fileNameSortsByDate() {
        assertEquals("tanquecerto-2026-01-05.json", backupFileName(LocalDate.of(2026, 1, 5)))
    }
}
