package com.tanquecerto.app.data.backup

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryDatabase
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.data.history.HistoryTasks
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupEncoder
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupOrigin
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.plan
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.io.File
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Um app inteiro vira arquivo e volta em outro, com preferências, fotos, banco e `org.json` do Android.
 * Os dois são de teste: preferências com nome próprio, fotos no cache e banco em memória.
 */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val direct = Executor { it.run() }

    private inner class TestApp(private val name: String) {
        private val garage = preferences("garagem")
        private val database =
            Room.inMemoryDatabaseBuilder(context, HistoryDatabase::class.java).allowMainThreadQueries().build()
        val folder = File(context.cacheDir, "teste-backup-$name").apply { mkdirs() }
        val images = VehicleImages(folder) { null }
        val vehicles = VehicleStore(garage, { null })
        val apps = MonitoredAppsStore(garage)
        val settings = SettingsStore(preferences("ajustes"))
        val history = HistoryRepository(
            database, HistoryTasks(direct, direct) { _, error -> throw AssertionError(error) }, now = { NOW }
        )
        val importer = BackupImporter(
            history, vehicles, images, settings, apps, PendingHistory(folder),
            now = { NOW }, background = direct, main = direct
        )

        private fun preferences(kind: String) = context.getSharedPreferences(fileName(kind), Context.MODE_PRIVATE)

        private fun fileName(kind: String) = "teste_backup_${name}_$kind"

        fun snapshot(): HistorySnapshot {
            var result: HistoryResult<HistorySnapshot>? = null
            history.loadEverything { result = it }
            return (result as HistoryResult.Success).value
        }

        fun delete() {
            database.close()
            folder.deleteRecursively()
            listOf("garagem", "ajustes").forEach { context.deleteSharedPreferences(fileName(it)) }
        }
    }

    private val source = TestApp("origem")
    private val target = TestApp("destino")

    @After
    fun clean() = listOf(source, target).forEach { it.delete() }

    private fun fill(app: TestApp, id: String): File {
        val photo = File(app.folder, "vehicle_images/$id.jpg").apply { requireNotNull(parentFile).mkdirs() }
        photo.outputStream().use {
            Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 85, it)
        }
        app.vehicles.add(
            Vehicle(id, "Carro \"$id\" / ção", EngineType.FLEX, Consumption.of(9.35, 13.0), photoPath = photo.absolutePath)
        )
        app.apps.setMonitored("app.$id", true)
        val refuel = Refuel(
            id = "abastecimento-$id", vehicleId = id, atMillis = NOW, fuel = Fuel.REGULAR,
            price = PricePerLiter(6_000), milliliters = 10_000, totalCents = 6_000, fullTank = true
        )
        val reading = PriceReading("app.$id", Fuel.ETHANOL, PricePerLiter(4_000), NOW)
        val comparison = PriceComparison(
            id = "comparacao-$id", atMillis = NOW, source = ReadingSource.SCREEN, appPackage = "app.$id",
            prices = FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4_000))), best = null
        )
        app.history.restore(listOf(refuel), listOf(reading), listOf(comparison), RestoreMode.MERGE) {}
        return photo
    }

    @Test
    fun everythingComesBackInAnotherInstallation() {
        val sourcePhoto = fill(source, "a")
        val oldPhoto = fill(target, "b")
        source.settings.theme = AppTheme.DARK
        source.settings.autoCollapse = false

        val collected = BackupCollector(source.vehicles, source.settings, source.apps, source.images::read)
            .collect(source.snapshot())
        val text = BackupEncoder.encode(BackupFile.Full(BackupOrigin(NOW, "teste"), collected.content))
        val file = (BackupDecoder.decode(text.toByteArray(), "") as BackupDecoding.Success).file

        var review: ImportReview? = null
        target.importer.review(file) { review = it }
        var outcome: ImportOutcome? = null
        val plan = (review as ImportReview.Full).plan(ImportMode.REPLACE, emptyMap()) { error("Nada a duplicar") }
        target.importer.apply(plan) { outcome = it }

        assertEquals(LeftOut(), collected.leftOut)
        assertEquals(ImportOutcome.DONE, outcome)
        val original = source.vehicles.getVehicles().single()
        val restored = target.vehicles.getVehicles().single()
        assertEquals(original.copy(photoPath = null), restored.copy(photoPath = null))
        assertArrayEquals(sourcePhoto.readBytes(), File(requireNotNull(restored.photoPath)).readBytes())
        assertEquals(source.settings.userSettings(), target.settings.userSettings())
        assertEquals(source.apps.selected(), target.apps.selected())
        assertEquals(source.snapshot(), target.snapshot())
        assertEquals(false, oldPhoto.exists())
    }

    private companion object {
        /** 22/12/2025, às 8h em Brasília. */
        const val NOW = 1_766_401_200_000L
    }
}
