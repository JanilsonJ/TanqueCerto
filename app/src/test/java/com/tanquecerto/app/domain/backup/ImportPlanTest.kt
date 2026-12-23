package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.Refuel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportPlanTest {
    private var ids = 0
    private val newId = { "novo${++ids}" }

    private fun stored(vararg vehicles: Vehicle, refuels: Int = 0, unreadable: Int = 0) =
        StoredData(vehicles.toList(), refuels, priceReadings = 0, unreadable = unreadable)

    private fun review(stored: StoredData, photoOf: (Vehicle) -> BackupPhoto? = { null }) =
        reviewImport(fullFile, stored, photoOf) as ImportReview.Full

    private fun ImportReview.Full.merge(vararg choices: Pair<String, ConflictChoice>) =
        plan(ImportMode.MERGE, choices.toMap(), newId)

    private fun ImportPlan.vehicleIds() = vehicles.map { it.vehicle.id }

    private fun refuelIds(refuels: List<Refuel>) = refuels.map { it.id to it.vehicleId }

    @Test
    fun appIsOnlyEmptyWithoutUnreadableRecordsToo() {
        assertTrue(stored().isEmpty)
        assertFalse(stored(onix).isEmpty)
        assertFalse(stored(refuels = 1).isEmpty)
        assertFalse(stored(unreadable = 1).isEmpty)
    }

    @Test
    fun conflictIsTheSameIdWithOtherDataOrOtherPhoto() {
        val edited = motorcycle.copy(tankLiters = 12)

        assertEquals(
            listOf(VehicleConflict(edited, content.vehicles[1])),
            review(stored(edited)).conflicts
        )
        assertTrue(review(stored(motorcycle, onix.copy(id = "outro"))).conflicts.isEmpty())

        val current = onix.copy(photoPath = "/data/foto.jpg")
        assertTrue(review(stored(current)) { photo() }.conflicts.isEmpty())
        assertEquals(
            listOf(VehicleConflict(current, content.vehicles[0])),
            review(stored(current)) { photo(filler = 9) }.conflicts
        )
    }

    @Test
    fun onlyAnEmptyAppIsReplacedWithoutAsking() {
        assertEquals(ImportMode.REPLACE, review(stored()).modeFor(ImportMode.MERGE))
        ImportMode.entries.forEach { assertEquals(it, review(stored(onix)).modeFor(it)) }
    }

    @Test
    fun replacingTakesTheWholeFile() {
        val plan = review(stored(onix.copy(name = "Outro"))).plan(ImportMode.REPLACE, emptyMap(), newId)

        assertEquals(
            ImportPlan(
                ImportMode.REPLACE,
                content.vehicles,
                content.selectedVehicleId,
                content.settings,
                content.monitoredApps,
                content.refuels,
                content.priceReadings
            ),
            plan
        )
    }

    @Test
    fun mergingAddsWhatIsNewAndKeepsTheSettings() {
        val plan = review(stored(onix.copy(id = "outro"))).merge()

        assertEquals(content.vehicles, plan.vehicles)
        assertEquals(content.refuels, plan.refuels)
        assertEquals("moto", plan.selectedVehicleId)
        assertNull(plan.settings)
    }

    @Test
    fun vehicleEqualToTheStoredOneIsNotWrittenAgainButItsRefuelsCome() {
        val plan = review(stored(onix, motorcycle)) { if (it.id == "onix") photo() else null }.merge()

        assertTrue(plan.vehicles.isEmpty())
        assertEquals(content.refuels, plan.refuels)
    }

    @Test
    fun withoutAChoiceNothingIsOverwritten() {
        val review = review(stored(onix.copy(name = "Meu Onix")))

        assertEquals(listOf("moto"), review.merge().vehicleIds())
        assertEquals(listOf("moto"), review.merge("onix" to ConflictChoice.KEEP_STORED).vehicleIds())
        assertEquals(content.refuels, review.merge().refuels)
    }

    @Test
    fun usingTheFileKeepsTheIdentifier() {
        val plan = review(stored(onix.copy(name = "Meu Onix"))).merge("onix" to ConflictChoice.USE_FILE)

        assertEquals(content.vehicles, plan.vehicles)
        assertEquals(content.refuels, plan.refuels)
    }

    @Test
    fun keepingBothGivesTheCopyItsOwnIdentifiersAndRefuels() {
        val plan = review(stored(onix.copy(tankLiters = 50), motorcycle.copy(tankLiters = 9)))
            .merge("moto" to ConflictChoice.KEEP_BOTH)

        val copy = plan.vehicles.single()
        assertEquals(motorcycle.copy(id = "novo1", name = "CG (2)"), copy.vehicle)
        assertEquals("novo1", plan.selectedVehicleId)
        assertEquals(listOf("r1" to "onix", "novo2" to "novo1"), refuelIds(plan.refuels))
        assertEquals(simpleRefuel.copy(id = "novo2", vehicleId = "novo1"), plan.refuels.last())
    }

    @Test
    fun copyOnlyChangesNameWhenItRepeats() {
        fun nameWith(vararg names: String): String {
            val others = names.drop(1).mapIndexed { index, name -> motorcycle.copy(id = "o$index", name = name) }
            val stored = stored(motorcycle.copy(name = names.first(), tankLiters = 9), *others.toTypedArray())
            return review(stored).merge("moto" to ConflictChoice.KEEP_BOTH)
                .vehicles.first { it.vehicle.id.startsWith("novo") }.vehicle.name
        }

        assertEquals("CG", nameWith("CG 160"))
        assertEquals("CG (3)", nameWith("CG", "CG (2)"))
    }

    @Test
    fun sharedVehicleOnlyAddsItself() {
        val shared = onix.copy(id = "novo", name = "Recebido")

        assertEquals(
            ImportPlan(
                ImportMode.MERGE, listOf(BackupVehicle(shared)), "novo",
                settings = null, monitoredApps = emptySet(), refuels = emptyList(), priceReadings = emptyList()
            ),
            sharedReview(shared, onix).plan()
        )
    }

    @Test
    fun sharedVehicleGetsANameOfItsOwn() {
        val shared = onix.copy(id = "novo")

        assertEquals("${onix.name} (2)", sharedReview(shared, onix).vehicle.name)
        // O mesmo arquivo aberto de novo, depois de já ter entrado.
        assertEquals(onix.name, sharedReview(shared, shared).vehicle.name)
    }

    private fun sharedReview(shared: Vehicle, vararg inApp: Vehicle) =
        reviewImport(BackupFile.SharedVehicle(origin, shared), stored(*inApp)) { null } as ImportReview.SharedVehicle
}
