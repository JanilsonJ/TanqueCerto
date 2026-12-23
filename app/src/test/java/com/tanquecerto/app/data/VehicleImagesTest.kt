package com.tanquecerto.app.data

import android.media.ExifInterface
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VehicleImagesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val images by lazy { VehicleImages(folder.root, logFailure = {}) { null } }

    private fun file(path: String) = File(folder.root, path).apply {
        requireNotNull(parentFile).mkdirs()
        writeText("foto")
    }

    @Test
    fun discardNeverTouchesASavedPhoto() {
        val saved = file("vehicle_images/salva.jpg")
        val chosen = file("vehicle_images/pending/nova.jpg")

        images.discard(saved.absolutePath)
        images.discard(chosen.absolutePath)

        assertTrue(saved.exists())
        assertFalse(chosen.exists())
    }

    @Test
    fun keepingMovesOutOfPendingAndReleasingUndoesIt() {
        val chosen = file("vehicle_images/pending/nova.jpg")

        val kept = requireNotNull(images.keep(chosen.absolutePath))
        images.sweep(null)

        assertEquals(File(folder.root, "vehicle_images/nova.jpg").absolutePath, kept)
        assertTrue(File(kept).exists())
        assertEquals(chosen.absolutePath, images.release(kept))
        assertTrue(chosen.exists())
    }

    /** Abrir um cadastro no meio de uma restauração limpa as sobras: a foto do backup não é uma delas. */
    @Test
    fun stagedPhotoSurvivesTheSweepUntilItIsPublished() {
        val staged = requireNotNull(images.stage(byteArrayOf(1, 2)))
        images.sweep("")

        val published = requireNotNull(images.publish(staged))

        assertEquals(File(folder.root, "vehicle_images"), File(published).parentFile)
        assertEquals(listOf<Byte>(1, 2), File(published).readBytes().toList())
        assertFalse(File(staged).exists())
    }

    @Test
    fun interruptedRestoreIsCleanedWithoutTouchingSavedPhotos() {
        val saved = file("vehicle_images/salva.jpg")
        val staged = requireNotNull(images.stage(byteArrayOf(1)))

        images.discardStaged()

        assertFalse(File(staged).exists())
        assertTrue(saved.exists())
    }

    @Test
    fun keepingAnAlreadySavedPhotoLeavesItWhereItIs() {
        val saved = file("vehicle_images/salva.jpg")

        assertEquals(saved.absolutePath, images.keep(saved.absolutePath))
        assertTrue(saved.exists())
    }

    @Test
    fun sweepingLeftoversKeepsEveryPhotoNamedInTheStoredCars() {
        val used = file("vehicle_images/usada.jpg")
        val unreadableLine = file("vehicle_images/de linha ilegivel.jpg")
        val raw = file("vehicle_images/sem codificar.jpg")
        val orphan = file("vehicle_images/orfa.jpg")
        val leftovers = listOf(file("vehicle_images/pending/a.jpg"), file("vehicle_images/pending/b.tmp"))

        images.sweep(
            "a|Carro|13|9||true||||hatch|%2Fdata%2Fvehicle_images%2Fusada.jpg\n" +
                "lixo|%|de+linha+ilegivel.jpg\n" +
                "velha|/data/vehicle_images/sem codificar.jpg"
        )

        assertTrue(listOf(used, unreadableLine, raw).all { it.exists() })
        assertFalse(orphan.exists())
        assertFalse(leftovers.any { it.exists() })
    }

    @Test
    fun aStoreThatCouldNotBeReadCostsNoSavedPhoto() {
        val saved = file("vehicle_images/salva.jpg")

        images.sweep(null)

        assertTrue(saved.exists())
    }

    @Test
    fun withNoCarsLeftEveryPhotoIsAnOrphan() {
        val orphan = file("vehicle_images/orfa.jpg")

        images.sweep("")

        assertFalse(orphan.exists())
    }

    @Test
    fun aPhotoTakenUprightStaysUpright() {
        assertEquals(PhotoTurn(90, false), photoTurn(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(PhotoTurn(180, false), photoTurn(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(PhotoTurn(270, false), photoTurn(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(PhotoTurn.NONE, photoTurn(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(PhotoTurn(90, true), photoTurn(ExifInterface.ORIENTATION_TRANSVERSE))
    }

    @Test
    fun samplingNeverGoesBelowTheLimit() {
        assertEquals(1, photoSampleSize(2000, 1500, 1280))
        assertEquals(2, photoSampleSize(4000, 3000, 1280))
        assertEquals(4, photoSampleSize(3000, 8000, 1280))
    }
}
