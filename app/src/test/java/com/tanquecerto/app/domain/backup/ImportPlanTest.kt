package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportPlanTest {
    private var ids = 0
    private val newId = { "novo${++ids}" }
    private val now = origin.createdAtMillis

    private fun stored(
        vararg vehicles: Vehicle,
        refuelIds: Set<String> = emptySet(),
        comparisons: Int = 0,
        unreadable: Int = 0
    ) = StoredData(vehicles.toList(), refuelIds, priceReadings = 0, comparisons = comparisons, unreadable = unreadable)

    private fun review(
        stored: StoredData,
        file: BackupFile = fullFile,
        photoOf: (Vehicle) -> BackupPhoto? = { null }
    ) = reviewImport(file, stored, now, photoOf) as ImportReview.Full

    private fun ImportReview.Full.merge(vararg choices: Pair<String, ConflictChoice>) =
        plan(ImportMode.MERGE, choices.toMap(), newId)

    private fun ImportPlan.vehicleIds() = vehicles.map { it.vehicle.id }

    @Test
    fun appIsOnlyEmptyWithoutUnreadableRecordsToo() {
        assertTrue(stored().isEmpty)
        assertFalse(stored(onix).isEmpty)
        assertFalse(stored(refuelIds = setOf("r1")).isEmpty)
        assertFalse(stored(comparisons = 1).isEmpty)
        assertFalse(stored(unreadable = 1).isEmpty)
    }

    @Test
    fun finerDifferenceIsWhatTheSummaryDoesNotShow() {
        val drawn = BackupVehicle(onix)
        val photographed = BackupVehicle(onix, photo())
        val withPhoto = onix.copy(photoPath = "onix.jpg")
        fun finer(stored: Vehicle, incoming: BackupVehicle, samePhoto: Boolean) =
            VehicleConflict(stored, incoming, samePhoto).hasFinerDifference

        assertFalse(finer(onix.copy(tankLiters = 99), drawn, samePhoto = true))
        assertFalse(finer(withPhoto, drawn, samePhoto = false))
        assertTrue(finer(withPhoto.copy(tankLiters = 99), photographed, samePhoto = false))
        assertTrue(finer(withPhoto.copy(color = CarColor.entries.first { it != onix.color }), photographed, samePhoto = true))
        val otherUsage = UsageProfile.entries.first { it != onix.usage }
        assertTrue(finer(onix.copy(usage = otherUsage), drawn, samePhoto = true))
        assertTrue(finer(onix.copy(road = Consumption(mapOf(FuelType.ETHANOL to 9.9))), drawn, samePhoto = true))
    }

    @Test
    fun conflictIsTheSameIdWithOtherDataOrOtherPhoto() {
        val edited = motorcycle.copy(tankLiters = 12)

        assertEquals(
            listOf(VehicleConflict(edited, content.vehicles[1], samePhoto = true)),
            review(stored(edited)).conflicts
        )
        assertTrue(review(stored(motorcycle, onix.copy(id = "outro"))).conflicts.isEmpty())

        val current = onix.copy(photoPath = "/data/foto.jpg")
        assertTrue(review(stored(current)) { photo() }.conflicts.isEmpty())
        assertEquals(
            listOf(VehicleConflict(current, content.vehicles[0], samePhoto = false)),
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
                content.priceReadings,
                content.comparisons
            ),
            plan
        )
    }

    /** Um backup antigo traz preços que o app já teria apagado, e um editado, de datas que não chegaram. */
    @Test
    fun pricesOutOfTimeAreNeitherCountedNorEnter() {
        val oldest = now - PriceHistory.RETENTION.toMillis()
        val newest = now + PriceHistory.FUTURE_TOLERANCE.toMillis()
        fun comparisonAt(atMillis: Long) = fullComparison.copy(id = "$atMillis", atMillis = atMillis)
        fun readingAt(atMillis: Long) = reading.copy(atMillis = atMillis)
        val moments = listOf(oldest - 1, oldest, now, newest, newest + 1)
        val file = BackupFile.Full(
            origin,
            content.copy(comparisons = moments.map(::comparisonAt), priceReadings = moments.map(::readingAt))
        )
        val review = review(stored(onix), file)

        val inTime = listOf(oldest, now, newest)
        assertEquals(inTime.map(::comparisonAt), review.comparisons)
        assertEquals(inTime.map(::readingAt), review.priceReadings)
        ImportMode.entries.forEach { mode ->
            val plan = review.plan(mode, emptyMap(), newId)
            assertEquals(mode.name, review.comparisons, plan.comparisons)
            assertEquals(mode.name, review.priceReadings, plan.priceReadings)
        }
    }

    @Test
    fun mergingAddsWhatIsNewAndKeepsTheSettings() {
        val plan = review(stored(onix.copy(id = "outro"))).merge()

        assertEquals(content.vehicles, plan.vehicles)
        assertEquals(content.refuels, plan.refuels)
        assertEquals(content.comparisons, plan.comparisons)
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
    fun keepingBothGivesTheCopyItsOwnIdentifierAndTheRefuelsTheAppDoesNotHave() {
        val garage = arrayOf(onix.copy(tankLiters = 50), motorcycle.copy(tankLiters = 9))
        val plan = review(stored(*garage)).merge("moto" to ConflictChoice.KEEP_BOTH)

        val copy = plan.vehicles.single()
        assertEquals(motorcycle.copy(id = "novo1", name = "CG (2)"), copy.vehicle)
        assertEquals("novo1", plan.selectedVehicleId)
        // Com o id do arquivo, juntar de novo não repete o abastecimento.
        assertEquals(listOf(fullRefuel, simpleRefuel.copy(vehicleId = "novo1")), plan.refuels)

        val known = review(stored(*garage, refuelIds = setOf("r2"))).merge("moto" to ConflictChoice.KEEP_BOTH)
        assertEquals(listOf(fullRefuel), known.refuels)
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
                settings = null, monitoredApps = emptySet(), refuels = emptyList(), priceReadings = emptyList(),
                comparisons = emptyList()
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
        reviewImport(BackupFile.SharedVehicle(origin, shared), stored(*inApp), now) { null } as ImportReview.SharedVehicle
}
