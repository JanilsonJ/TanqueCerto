package com.tanquecerto.app.data.backup

import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.onix
import com.tanquecerto.app.domain.backup.origin
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SharedVehicleFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var now = System.currentTimeMillis()

    private fun files(directory: File = folder.root) = SharedVehicleFiles(directory, { origin }, { now }, logFailure = {})

    @Test
    fun fileOpensAsTheSameVehicle() {
        val file = requireNotNull(files().create(onix))

        assertEquals(
            BackupDecoding.Success(BackupFile.SharedVehicle(origin, onix.copy(id = "novo"))),
            BackupDecoder.decode(file.readBytes(), sharedVehicleId = "novo")
        )
    }

    /** O outro app pode ainda não ter lido o anterior. */
    @Test
    fun sharingAgainKeepsTheRecentFileAndErasesTheOldOne() {
        val first = requireNotNull(files().create(onix))
        now += TimeUnit.HOURS.toMillis(1)
        val second = requireNotNull(files().create(onix))
        assertTrue(first.exists() && second.exists() && first != second)

        now += TimeUnit.DAYS.toMillis(2)
        val third = requireNotNull(files().create(onix))

        assertFalse(first.exists() || second.exists())
        assertEquals(listOf(third.parentFile), folder.root.listFiles()?.toList())
    }

    @Test
    fun failsWithoutAFileWhenItCannotWrite() {
        val blocked = folder.newFile()

        assertNull(files(blocked).create(onix))
    }

    @Test
    fun nameIsSafeForAnyFileSystem() {
        assertEquals("tanquecerto-onix-da-bia-1-0.json", sharedFileName("Onix da Bía / 1.0"))
        assertEquals("tanquecerto-databases-x.json", sharedFileName("../../databases/x"))
        assertEquals("tanquecerto-veiculo.json", sharedFileName("🚗 "))
        assertEquals("tanquecerto-${"a".repeat(40)}.json", sharedFileName("A".repeat(500)))
    }
}
