package com.tanquecerto.app.ui.backup

import com.tanquecerto.app.domain.backup.BackupVehicle
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.VehicleConflict
import com.tanquecerto.app.domain.backup.content
import com.tanquecerto.app.domain.backup.fullComparison
import com.tanquecerto.app.domain.backup.fullFile
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.onix
import com.tanquecerto.app.domain.backup.reading
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportScreenTest {
    private val conflict = VehicleConflict(motorcycle.copy(name = "Outra"), BackupVehicle(motorcycle), samePhoto = true)
    private val empty = StoredData(emptyList(), refuelIds = emptySet(), priceReadings = 0, comparisons = 0, unreadable = 0)
    private val stored = empty.copy(vehicles = listOf(conflict.stored), refuelIds = setOf("1", "2", "3"))

    /** Uma das duas comparações e uma das duas leituras do arquivo já passaram do prazo. */
    private val file =
        fullFile.copy(content = content.copy(priceReadings = listOf(reading, reading.copy(atMillis = 1))))
    private val inTime = listOf(fullComparison)

    private fun full(
        stored: StoredData,
        mode: ImportMode,
        choices: Map<String, ConflictChoice> = emptyMap(),
        notice: ImportNotice? = null
    ) = importScreen(
        ImportStage.Reviewing(ImportReview.Full(file, stored, listOf(conflict), listOf(reading), inTime), notice), mode, choices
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
    fun countsWhatIsInTheFileAndOnlyThePricesThatEnter() {
        val screen = full(stored, ImportMode.MERGE)

        assertEquals(listOf(2, 1, 1), listOf(screen.refuels, screen.priceReadings, screen.comparisons))
    }

    /** Apagar só comparações também é perda: a pessoa tem de ser avisada. */
    @Test
    fun appWithOnlyComparisonsIsAskedAndWarned() {
        val screen = full(empty.copy(comparisons = 4), ImportMode.REPLACE)

        assertTrue(screen.asksMode)
        assertEquals(4, screen.erased?.comparisons)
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
        val review = ImportReview.Full(file, stored, emptyList(), listOf(reading), inTime)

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
