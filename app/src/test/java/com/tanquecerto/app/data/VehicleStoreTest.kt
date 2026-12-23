package com.tanquecerto.app.data

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Vehicle
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VehicleStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = InMemoryPreferences()
    private val failures = mutableListOf<String>()
    private var legacyTank: Int? = null
    private val store = VehicleStore(preferences, { legacyTank }, failures::add)

    private val broken = "quebrada|%zz|13|9||true\r"

    private fun car(id: String, photo: File? = null) = Vehicle(
        id = id,
        name = "Carro $id",
        engine = EngineType.FLEX,
        consumption = Consumption.of(ethanol = 9.0, gasoline = 13.0),
        photoPath = photo?.absolutePath
    )

    private fun stored(): String = preferences.getString("vehicles", "").orEmpty()

    private fun storedSelection(): String? = preferences.getString("selected_vehicle", null)

    private fun seed(vararg lines: String, selected: String? = null) {
        preferences.edit()
            .putString("vehicles", lines.joinToString("\n"))
            .putString("selected_vehicle", selected)
            .apply()
    }

    private fun ids() = store.getVehicles().map { it.id }

    @Test
    fun emptyGarageHasNoSelection() {
        assertEquals(emptyList<Vehicle>(), store.getVehicles())
        assertNull(store.getSelectedVehicle())
    }

    @Test
    fun readsCarsSavedByTheCurrentVersionWithLegacyTank() {
        legacyTank = 44
        seed(LegacyLines.sixFields(id = "a"), LegacyLines.twelveFields(id = "b"), selected = "b")

        assertEquals(listOf("a", "b"), ids())
        assertEquals(listOf<Int?>(44, 44), store.getVehicles().map { it.tankLiters })
        assertEquals("b", store.getSelectedVehicle()?.id)
    }

    @Test
    fun addAppendsAndSelects() {
        store.add(car("a"))
        store.add(car("b"))

        assertEquals(listOf("a", "b"), ids())
        assertEquals("b", store.getSelectedVehicle()?.id)
        assertEquals("b", storedSelection())
    }

    @Test
    fun addingTheSameCarAgainDoesNotDuplicateIt() {
        store.add(car("a"))
        store.add(car("a"))

        assertEquals(listOf("a"), ids())
    }

    @Test
    fun updateKeepsPositionAndSelection() {
        store.add(car("a"))
        store.add(car("b"))
        store.add(car("c"))
        store.select("c")

        store.update(car("a").copy(name = "Outro nome", tankLiters = 55))

        assertEquals(listOf("a", "b", "c"), ids())
        assertEquals("Outro nome", store.getVehicles().first().name)
        assertEquals(55, store.getVehicles().first().tankLiters)
        assertEquals("c", store.getSelectedVehicle()?.id)
    }

    @Test
    fun updateRejectsUnknownCar() {
        store.add(car("a"))
        val before = stored()

        assertThrows(IllegalArgumentException::class.java) { store.update(car("x")) }
        assertEquals(before, stored())
    }

    @Test
    fun untouchedLinesStayExactlyAsTheyWere() {
        val old = LegacyLines.sixFields(id = "a", diesel = 11.5)
        seed(old, LegacyLines.twelveFields(id = "b"))

        store.update(car("b"))

        assertEquals(old, stored().split('\n').first())
    }

    @Test
    fun gettingTheSelectionNeverWrites() {
        seed(LegacyLines.sixFields(id = "a"), LegacyLines.sixFields(id = "b"), selected = "sumiu")
        val writes = preferences.writes

        assertEquals("a", store.getSelectedVehicle()?.id)
        assertEquals(writes, preferences.writes)
        assertEquals("sumiu", storedSelection())
    }

    @Test
    fun deletingTheSelectedCarStoresTheSubstitute() {
        store.add(car("a"))
        store.add(car("b"))
        store.add(car("c"))
        store.select("b")

        store.delete("b")

        assertEquals(listOf("a", "c"), ids())
        assertEquals("a", storedSelection())
    }

    @Test
    fun deletingAnotherCarKeepsTheSelection() {
        store.add(car("a"))
        store.add(car("b"))

        store.delete("a")

        assertEquals("b", storedSelection())
    }

    @Test
    fun deletingTheLastCarClearsTheSelection() {
        store.add(car("a"))

        store.delete("a")

        assertEquals(emptyList<String>(), ids())
        assertNull(storedSelection())
    }

    @Test
    fun deleteRemovesThePhotoAfterSaving() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))
        var existedWhileSaving = false
        preferences.beforeCommit = { existedWhileSaving = photo.exists() }

        store.delete("a")

        assertTrue(existedWhileSaving)
        assertFalse(photo.exists())
    }

    @Test
    fun updateRemovesTheReplacedPhotoOnlyAfterSaving() {
        val old = folder.newFile("old.jpg")
        val new = folder.newFile("new.jpg")
        store.add(car("a", old))
        var existedWhileSaving = false
        preferences.beforeCommit = { existedWhileSaving = old.exists() }

        store.update(car("a", new))

        assertTrue(existedWhileSaving)
        assertFalse(old.exists())
        assertTrue(new.exists())
    }

    @Test
    fun updateRemovesThePhotoWhenTheCarGoesBackToTheDrawing() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))

        store.update(car("a"))

        assertFalse(photo.exists())
    }

    @Test
    fun updateKeepsAnUnchangedPhoto() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))

        store.update(car("a", photo).copy(name = "Outro"))

        assertTrue(photo.exists())
    }

    @Test
    fun photoSharedWithAnotherCarIsKept() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))
        store.add(car("b", photo))

        store.delete("a")

        assertTrue(photo.exists())
    }

    @Test
    fun failedSaveKeepsThePhotos() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))
        preferences.commitSucceeds = false

        assertFalse(store.update(car("a")))
        assertFalse(store.delete("a"))

        assertTrue(photo.exists())
        // A lista volta ao que está em disco, para a pessoa poder tentar de novo.
        assertEquals(listOf(car("a", photo)), store.getVehicles())
        assertEquals(2, failures.size)
    }

    @Test
    fun writesReportWhetherTheyReachedTheDisk() {
        assertTrue(store.add(car("a")))
        assertTrue(store.update(car("a").copy(name = "Outro")))
        assertTrue(store.delete("a"))
        assertTrue(store.delete("inexistente"))

        preferences.commitSucceeds = false

        assertFalse(store.add(car("b")))
    }

    @Test
    fun unreadableLineIsReportedAndSkipped() {
        seed(LegacyLines.sixFields(id = "a"), broken)

        assertEquals(listOf("a"), ids())
        assertEquals(1, failures.size)
        assertTrue(failures.single().contains("linha 2"))
    }

    @Test
    fun unreadableLineSurvivesAddUpdateAndDelete() {
        seed(LegacyLines.sixFields(id = "a"), broken, LegacyLines.sixFields(id = "c"), selected = "a")

        store.add(car("d"))
        assertEquals(broken, stored().split('\n')[1])
        assertEquals(4, stored().split('\n').size)

        store.update(car("c"))
        assertEquals(broken, stored().split('\n')[1])

        store.delete("a")
        assertEquals(broken, stored().split('\n')[0])

        store.delete("c")
        store.delete("d")
        assertEquals(broken, stored())
    }

    @Test
    fun restoringMergesInPlaceAndKeepsTheRest() {
        val old = folder.newFile("old.jpg")
        val other = folder.newFile("other.jpg")
        store.add(car("a", old))
        store.add(car("b", other))
        seed(*stored().split('\n').toTypedArray(), broken, selected = "b")
        var existedWhileSaving = false
        preferences.beforeCommit = { existedWhileSaving = old.exists() }

        assertTrue(store.restore(listOf(car("c"), car("a").copy(name = "Outro")), "c", replaceAll = false))

        assertEquals(listOf("Outro", "Carro b", "Carro c"), store.getVehicles().map { it.name })
        assertEquals("b", store.getSelectedVehicle()?.id)
        assertEquals(broken, stored().split('\n')[2])
        assertEquals(1, store.countUnreadable())
        assertTrue(existedWhileSaving)
        assertFalse(old.exists())
        assertTrue(other.exists())
    }

    /** Duas linhas com o mesmo id seriam dois carros iguais para a versão que entendesse as duas. */
    @Test
    fun restoredVehicleTakesThePlaceOfItsUnreadableLine() {
        seed(broken, LegacyLines.sixFields(id = "a"))

        assertTrue(store.restore(listOf(car("quebrada")), "quebrada", replaceAll = false))

        assertEquals(listOf("quebrada", "a"), stored().split('\n').map { it.substringBefore('|') })
        assertEquals(0, store.countUnreadable())
    }

    @Test
    fun restoringIntoAnEmptyGarageBringsTheSelection() {
        seed(broken)

        store.restore(listOf(car("a"), car("b")), "b", replaceAll = false)

        assertEquals("b", storedSelection())
    }

    @Test
    fun restoringEverythingErasesWhatWasThere() {
        val old = folder.newFile("old.jpg")
        store.add(car("a", old))
        seed(*stored().split('\n').toTypedArray(), broken, selected = "a")

        assertTrue(store.restore(listOf(car("b"), car("c")), "c", replaceAll = true))

        assertEquals(listOf("b", "c"), ids())
        assertEquals("c", storedSelection())
        assertEquals(0, store.countUnreadable())
        assertFalse(old.exists())
    }

    @Test
    fun failedRestoreChangesNothing() {
        val photo = folder.newFile("a.jpg")
        store.add(car("a", photo))
        preferences.commitSucceeds = false

        assertFalse(store.restore(listOf(car("b")), "b", replaceAll = true, pendingHistory = "historico"))
        assertNull(store.pendingHistory())

        assertEquals(listOf(car("a", photo)), store.getVehicles())
        assertEquals("a", storedSelection())
        assertTrue(photo.exists())
    }

    @Test
    fun observerHearsVehiclesAndSelectionUntilCancelled() {
        var calls = 0
        val subscription = store.observe { calls++ }

        store.add(car("a"))
        assertTrue(calls > 0)

        calls = 0
        preferences.edit().putStringSet("target_package_names", setOf("x")).apply()
        assertEquals(0, calls)

        store.add(car("b"))
        calls = 0
        store.select("a")
        assertEquals(1, calls)

        subscription.cancel()
        calls = 0
        store.add(car("c"))
        assertEquals(0, calls)
    }

    @Test
    fun observerStaysAliveWithoutTheCallerKeepingIt() {
        var calls = 0
        store.observe { calls++ }
        System.gc()

        store.select("a")

        assertEquals(1, calls)
    }
}
