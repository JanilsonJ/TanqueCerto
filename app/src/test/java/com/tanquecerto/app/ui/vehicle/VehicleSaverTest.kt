package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.InMemoryPreferences
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VehicleSaverTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = InMemoryPreferences()
    private val store = VehicleStore(preferences, { null }, {})
    private var canMoveBack = true
    private val images by lazy {
        VehicleImages(
            folder.root,
            rename = { from, to -> (canMoveBack || to.parentFile?.name != "pending") && from.renameTo(to) },
            logFailure = {}
        ) { null }
    }

    private fun photo(path: String) = File(folder.root, "vehicle_images/$path").apply {
        requireNotNull(parentFile).mkdirs()
        writeText(path)
    }

    private fun saved(name: String) = File(folder.root, "vehicle_images/$name")

    private fun car(photo: String? = null) = Vehicle("a", "Meu", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), photoPath = photo)

    private fun newCar(photo: File) = newDraft("n", FormStep.CONSUMPTION).typing("9", "13").copy(
        name = "Novo", photoSelected = true, photoPath = photo.absolutePath
    )

    private fun save(draft: VehicleDraft, opened: Vehicle? = null) = saveVehicle(draft, opened, store, images)

    @Test
    fun savingMovesThePhotoAndWritesTheCar() {
        val chosen = photo("pending/foto.jpg")

        val result = save(newCar(chosen)) as SaveResult.Saved

        assertEquals(saved("foto.jpg").absolutePath, result.car.photoPath)
        assertEquals(listOf(result.car), store.getVehicles())
        assertTrue(saved("foto.jpg").exists())
        assertFalse(chosen.exists())
    }

    @Test
    fun aFailedWriteGivesThePhotoBackAndTryingAgainWorks() {
        val chosen = photo("pending/foto.jpg")
        preferences.commitSucceeds = false

        val result = save(newCar(chosen))

        assertEquals(SaveResult.Failed(chosen.absolutePath), result)
        assertTrue(chosen.exists())
        preferences.commitSucceeds = true
        assertTrue(save(newCar(chosen)) is SaveResult.Saved)
        assertEquals(1, store.getVehicles().size)
    }

    @Test
    fun aPhotoThatCannotGoBackIsFollowedToWhereItStayed() {
        val chosen = photo("pending/foto.jpg")
        preferences.commitSucceeds = false
        canMoveBack = false

        val result = save(newCar(chosen)) as SaveResult.Failed

        assertEquals(saved("foto.jpg").absolutePath, result.photoPath)
        preferences.commitSucceeds = true
        assertTrue(save(newCar(chosen).copy(photoPath = result.photoPath)) is SaveResult.Saved)
        assertTrue(saved("foto.jpg").exists())
    }

    @Test
    fun aPhotoMovedBeforeTheProcessDiedIsStillFound() {
        val moved = photo("foto.jpg")
        val result = save(newCar(saved("pending/foto.jpg"))) as SaveResult.Saved

        assertEquals(moved.absolutePath, result.car.photoPath)
    }

    @Test
    fun aVanishedPhotoIsNotSavedNorReportedAsAFailedWrite() {
        assertEquals(SaveResult.PhotoLost, save(newCar(saved("pending/sumiu.jpg"))))
        assertEquals(emptyList<Vehicle>(), store.getVehicles())
    }

    @Test
    fun choosingTheDrawingThrowsThePendingPhotoAway() {
        val chosen = photo("pending/foto.jpg")

        val result = save(newCar(chosen).copy(photoSelected = false)) as SaveResult.Saved

        assertEquals(null, result.car.photoPath)
        assertFalse(chosen.exists())
    }

    @Test
    fun anOlderScreenDoesNotUndoWhatANewerOneSaved() {
        val opened = car(photo("antiga.jpg").absolutePath)
        store.add(opened)
        val appearance = editDraft(opened, FormStep.APPEARANCE).copy(
            name = "Outro", color = CarColor.BLUE, photoPath = photo("pending/nova.jpg").absolutePath
        )
        val newer = (save(appearance, opened) as SaveResult.Saved).car

        val result = save(editDraft(opened, FormStep.CONSUMPTION).copy(tank = "44"), opened) as SaveResult.Saved

        assertEquals(newer.copy(tankLiters = 44), result.car)
        assertTrue(File(requireNotNull(result.car.photoPath)).exists())
    }

    @Test
    fun aReminderChangedElsewhereIsKept() {
        val opened = car().copy(gasolineReminderKm = 5_000)
        store.add(opened)
        // Outra tela mudou o lembrete com o cadastro aberto.
        store.update(opened.copy(gasolineReminderKm = 10_000))

        val result = save(editDraft(opened, null).typing(gasoline = "12"), opened) as SaveResult.Saved

        assertEquals(10_000, result.car.gasolineReminderKm)
    }

    @Test
    fun turningTheReminderOffIsSaved() {
        val opened = car().copy(gasolineReminderKm = 5_000)
        store.add(opened)

        val result = save(editDraft(opened, FormStep.CONSUMPTION).copy(remindsGasoline = false), opened) as SaveResult.Saved

        assertEquals(null, result.car.gasolineReminderKm)
        assertEquals(listOf(result.car), store.getVehicles())
    }

    @Test
    fun theSameWhenTheOlderScreenHadEverythingOpen() {
        val opened = car(photo("antiga.jpg").absolutePath)
        store.add(opened)
        store.update(opened.copy(name = "Outro", photoPath = photo("nova.jpg").absolutePath))

        val result = save(editDraft(opened, null).typing(gasoline = "12"), opened) as SaveResult.Saved

        assertEquals("Outro", result.car.name)
        assertEquals(12.0, result.car.kmPerLiter(FuelType.GASOLINE))
        assertEquals(saved("nova.jpg").absolutePath, result.car.photoPath)
        assertTrue(saved("nova.jpg").exists())
    }

    @Test
    fun aDeletedCarIsNotBroughtBack() {
        assertEquals(SaveResult.Gone, save(editDraft(car(), null), car()))
        assertEquals(emptyList<Vehicle>(), store.getVehicles())
    }
}
