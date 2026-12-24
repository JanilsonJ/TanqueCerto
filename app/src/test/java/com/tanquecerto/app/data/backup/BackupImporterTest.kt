package com.tanquecerto.app.data.backup

import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.data.InMemoryPreferences
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.backup.BackupVehicle
import com.tanquecerto.app.domain.backup.ConflictChoice
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportPlan
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.StoredData
import com.tanquecerto.app.domain.backup.content
import com.tanquecerto.app.domain.backup.fullComparison
import com.tanquecerto.app.domain.backup.fullFile
import com.tanquecerto.app.domain.backup.fullRefuel
import com.tanquecerto.app.domain.backup.jpeg
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.onix
import com.tanquecerto.app.domain.backup.origin
import com.tanquecerto.app.domain.backup.photo
import com.tanquecerto.app.domain.backup.plan
import com.tanquecerto.app.domain.backup.reading
import com.tanquecerto.app.domain.backup.simpleRefuel
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Falha em cada passo da gravação e confere que o que existia continua inteiro. */
class BackupImporterTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val garage = InMemoryPreferences()
    private val adjustments = InMemoryPreferences()
    private val vehicles = VehicleStore(garage, { null }, {})
    private val monitoredApps = MonitoredAppsStore(garage)
    private val settings = SettingsStore(adjustments)
    private val oldReading = reading.copy(atMillis = 1)
    private val oldRefuel = fullRefuel.copy(id = "antigo", vehicleId = "velho")
    private val oldComparison = PriceComparison(
        id = "comparacao-antiga", atMillis = 1, source = ReadingSource.TYPED, appPackage = null,
        prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(3_900))), best = null
    )
    private val history = FakeHistory(listOf(oldRefuel), listOf(oldReading)).also { it.comparisons = listOf(oldComparison) }
    private var movesPhotos = true
    private val directory by lazy { File(folder.root, "vehicle_images") }
    private val oldPhoto by lazy { File(directory, "velha.jpg") }
    private val images by lazy {
        VehicleImages(folder.root, rename = { from, to -> movesPhotos && from.renameTo(to) }, logFailure = {}) { null }
    }
    private val old by lazy { motorcycle.copy(id = "velho", name = "Velho", photoPath = oldPhoto.absolutePath) }

    private val direct = Executor { it.run() }
    private val pendingFiles by lazy { File(folder.root, "pending_history") }
    private val importer by lazy { newImporter() }

    private fun newImporter() = BackupImporter(
        history, vehicles, images, settings, monitoredApps, PendingHistory(folder.root) {},
        now = { origin.createdAtMillis }, background = direct, main = direct
    )

    /** O app abre de novo, com só o que estava gravado. */
    private fun reopen() {
        history.diesOn = null
        newImporter().resume()
    }

    private fun assertNothingIsPending() {
        assertNull(vehicles.pendingHistory())
        assertTrue(pendingFiles.listFiles().orEmpty().isEmpty())
    }

    @Before
    fun fillTheApp() {
        directory.mkdirs()
        oldPhoto.writeBytes(jpeg(filler = 1))
        vehicles.add(old)
        monitoredApps.replaceAll(setOf("app.antigo"))
    }

    private fun plan(mode: ImportMode) = ImportPlan(
        mode = mode,
        vehicles = content.vehicles,
        selectedVehicleId = "moto",
        settings = if (mode == ImportMode.REPLACE) content.settings else null,
        monitoredApps = content.monitoredApps,
        refuels = content.refuels,
        priceReadings = content.priceReadings,
        comparisons = content.comparisons
    )

    private fun apply(plan: ImportPlan): ImportOutcome {
        val answers = mutableListOf<ImportOutcome>()
        importer.apply(plan, answers::add)
        return answers.single()
    }

    /** Os nomes dos arquivos de foto, onde quer que estejam. */
    private fun photos() = directory.walk().filter { it.isFile }.map { it.name }.toSet()

    private fun assertNothingWasLost() {
        assertNothingIsPending()
        assertEquals(listOf(old), vehicles.getVehicles())
        assertEquals("velho", vehicles.getSelectedVehicle()?.id)
        assertArrayEquals(jpeg(filler = 1), oldPhoto.readBytes())
        assertEquals(setOf("velha.jpg"), photos())
        assertEquals(setOf("app.antigo"), monitoredApps.selected())
        assertEquals(AppTheme.SYSTEM, settings.theme)
        assertEquals(listOf(oldRefuel), history.refuels)
        assertTrue(oldReading in history.priceReadings)
        assertEquals(listOf(oldComparison), history.comparisons)
    }

    @Test
    fun replacingLeavesExactlyWhatIsInTheFile() {
        assertEquals(ImportOutcome.DONE, apply(plan(ImportMode.REPLACE)))

        val restored = vehicles.getVehicles()
        assertEquals(content.vehicles.map { it.vehicle }, restored.map { it.copy(photoPath = null) })
        assertArrayEquals(photo().bytes(), File(requireNotNull(restored.first().photoPath)).readBytes())
        assertNull(restored.last().photoPath)
        assertEquals("moto", vehicles.getSelectedVehicle()?.id)
        assertEquals(content.settings, settings.userSettings())
        assertEquals(content.monitoredApps, monitoredApps.selected())
        assertEquals(content.refuels, history.refuels)
        assertEquals(content.priceReadings, history.priceReadings)
        assertEquals(content.comparisons, history.comparisons)
        assertEquals(1, photos().size)
    }

    @Test
    fun mergingKeepsWhatWasThere() {
        assertEquals(ImportOutcome.DONE, apply(plan(ImportMode.MERGE)))

        assertEquals(listOf("velho", "onix", "moto"), vehicles.getVehicles().map { it.id })
        assertEquals("velho", vehicles.getSelectedVehicle()?.id)
        assertEquals(setOf("app.antigo") + content.monitoredApps, monitoredApps.selected())
        assertEquals(AppTheme.SYSTEM, settings.theme)
        assertEquals(listOf(oldRefuel) + content.refuels, history.refuels)
        assertEquals(listOf(oldComparison) + content.comparisons, history.comparisons)
        assertTrue(oldPhoto.exists())
    }

    @Test
    fun replacingAVehicleErasesOnlyItsOldPhoto() {
        val incoming = BackupVehicle(old.copy(photoPath = null, name = "Do arquivo"), photo())

        assertEquals(ImportOutcome.DONE, apply(plan(ImportMode.MERGE).copy(vehicles = listOf(incoming))))

        val stored = vehicles.getVehicles().single()
        assertEquals("Do arquivo", stored.name)
        assertEquals(setOf(File(requireNotNull(stored.photoPath)).name), photos())
    }

    @Test
    fun photoThatCannotBeWrittenChangesNothing() {
        // Um arquivo no lugar da pasta impede a gravação, como um disco cheio.
        File(directory, "staged").writeText("")

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        File(directory, "staged").delete()
        assertNothingWasLost()
        assertEquals(listOf(oldReading), history.priceReadings)
    }

    @Test
    fun historyThatCannotBeWrittenChangesNothing() {
        history.failsToRestore += RestoreMode.MERGE

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        assertNothingWasLost()
    }

    @Test
    fun photoThatCannotBeMovedUndoesTheHistory() {
        movesPhotos = false

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        assertNothingWasLost()
    }

    @Test
    fun settingsThatCannotBeWrittenUndoEverything() {
        adjustments.commitSucceeds = false

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        assertNothingWasLost()
    }

    @Test
    fun appsThatCannotBeWrittenUndoEverything() {
        garage.commitSucceeds = false

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        assertNothingWasLost()
    }

    /** A última gravação antes de virar a chave: ajustes e apps já mudaram e têm de voltar. */
    @Test
    fun vehiclesThatCannotBeWrittenUndoEverything() {
        ImportMode.entries.forEach { mode ->
            var commits = 0
            garage.beforeCommit = { garage.commitSucceeds = ++commits != 2 }

            assertEquals(ImportOutcome.FAILED, apply(plan(mode)))

            assertNothingWasLost()
        }
    }

    @Test
    fun replacementInterruptedBeforeErasingEndsWhenTheAppOpensAgain() {
        history.diesOn = RestoreMode.REPLACE
        importer.apply(plan(ImportMode.REPLACE)) { error("O processo morreu") }
        assertEquals(listOf(oldRefuel) + content.refuels, history.refuels)

        reopen()

        assertEquals(content.refuels, history.refuels)
        assertEquals(content.priceReadings, history.priceReadings)
        assertEquals(content.comparisons, history.comparisons)
        assertNothingIsPending()
    }

    @Test
    fun interruptedReplacementKeepsTheComparisonsToRestore() {
        history.diesOn = RestoreMode.REPLACE
        importer.apply(plan(ImportMode.REPLACE)) { error("O processo morreu") }

        val pending = PendingHistory(folder.root) {}.read(requireNotNull(vehicles.pendingHistory()))

        assertEquals(content.comparisons, requireNotNull(pending).comparisons)
    }

    @Test
    fun replacementInterruptedBeforeTheVehiclesErasesNothing() {
        history.diesOn = RestoreMode.MERGE
        importer.apply(plan(ImportMode.REPLACE)) { error("O processo morreu") }

        reopen()

        assertEquals(listOf(old), vehicles.getVehicles())
        assertEquals(listOf(oldRefuel), history.refuels)
    }

    /** Terminada de qualquer jeito, uma nova abertura não pode apagar o que a pessoa registrou depois. */
    @Test
    fun nothingIsErasedAgainAfterTheAnswer() {
        val later = simpleRefuel.copy(id = "depois")
        listOf(emptySet(), setOf(RestoreMode.REPLACE)).forEach { failures ->
            history.failsToRestore.clear()
            history.failsToRestore += failures
            apply(plan(ImportMode.REPLACE))
            assertNothingIsPending()
            history.refuels += later

            history.failsToRestore.clear()
            reopen()

            assertTrue(later in history.refuels)
        }
    }

    /** Sem saber o que deve ficar, mistura é melhor que perda. */
    @Test
    fun interruptedReplacementWithoutItsFileKeepsEverything() {
        history.diesOn = RestoreMode.REPLACE
        importer.apply(plan(ImportMode.REPLACE)) { error("O processo morreu") }
        pendingFiles.listFiles().orEmpty().single().writeText("{")

        reopen()

        assertEquals(listOf(oldRefuel) + content.refuels, history.refuels)
        assertNothingIsPending()
    }

    @Test
    fun pendingHistoryThatCannotBeWrittenChangesNothing() {
        // Um arquivo no lugar da pasta impede a gravação, como um disco cheio.
        pendingFiles.writeText("")

        assertEquals(ImportOutcome.FAILED, apply(plan(ImportMode.REPLACE)))

        assertNothingWasLost()
        assertEquals(listOf(oldReading), history.priceReadings)
    }

    @Test
    fun undoingKeepsWhatWasAlreadyThereWithTheSameId() {
        val stored = fullComparison.copy(best = null)
        history.refuels = listOf(simpleRefuel.copy(odometerKm = 7))
        history.comparisons = listOf(stored)
        garage.commitSucceeds = false

        apply(plan(ImportMode.MERGE))

        assertEquals(listOf(simpleRefuel.copy(odometerKm = 7)), history.refuels)
        assertEquals(listOf(stored), history.comparisons)
    }

    @Test
    fun oldHistoryThatCannotBeErasedStaysAndIsReported() {
        history.failsToRestore += RestoreMode.REPLACE

        assertEquals(ImportOutcome.DONE_WITH_OLD_HISTORY, apply(plan(ImportMode.REPLACE)))

        assertEquals(listOf("onix", "moto"), vehicles.getVehicles().map { it.id })
        assertEquals(listOf(oldRefuel) + content.refuels, history.refuels)
    }

    /** Se o processo morresse nestes instantes, o que existia ainda estaria lá. */
    @Test
    fun nothingIsErasedBeforeTheVehiclesAreWritten() {
        val modes = mutableListOf<RestoreMode>()
        history.beforeRestore = { mode ->
            modes += mode
            when (mode) {
                RestoreMode.MERGE -> assertEquals(listOf(old), vehicles.getVehicles())
                RestoreMode.REPLACE -> assertEquals(listOf("onix", "moto"), vehicles.getVehicles().map { it.id })
            }
        }
        garage.beforeCommit = {
            assertTrue(oldPhoto.exists())
            assertTrue(history.refuels.containsAll(listOf(oldRefuel) + content.refuels))
        }

        assertEquals(ImportOutcome.DONE, apply(plan(ImportMode.REPLACE)))
        assertEquals(listOf(RestoreMode.MERGE, RestoreMode.REPLACE), modes)
    }

    /** O mesmo gasto nos dois veículos seria somado duas vezes em "Todos os veículos". */
    @Test
    fun keepingBothDoesNotRepeatTheRefuelsOfTheApp() {
        vehicles.add(motorcycle.copy(tankLiters = 9))
        history.refuels = listOf(simpleRefuel)
        var review: ImportReview? = null
        importer.review(fullFile) { review = it }

        val plan = (review as ImportReview.Full)
            .plan(ImportMode.MERGE, mapOf("moto" to ConflictChoice.KEEP_BOTH)) { UUID.randomUUID().toString() }
        assertEquals(ImportOutcome.DONE, apply(plan))

        assertEquals(content.refuels.sumOf { it.totalCents }, history.refuels.sumOf { it.totalCents })
    }

    @Test
    fun reviewCountsWhatTheAppHas() {
        garage.edit().putString("vehicles", garage.getString("vehicles", "") + "\nilegivel").apply()
        history.comparisons = listOf(fullComparison)
        val answers = mutableListOf<ImportReview?>()

        importer.review(fullFile, answers::add)
        history.failsToLoad = true
        importer.review(fullFile, answers::add)

        val stored =
            StoredData(listOf(old), refuelIds = setOf("antigo"), priceReadings = 1, comparisons = 1, unreadable = 1)
        val review = ImportReview.Full(fullFile, stored, emptyList(), content.priceReadings, content.comparisons)
        assertEquals(listOf(review, null), answers)
    }
}
