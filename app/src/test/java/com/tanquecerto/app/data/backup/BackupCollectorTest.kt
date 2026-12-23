package com.tanquecerto.app.data.backup

import com.tanquecerto.app.data.InMemoryPreferences
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.domain.backup.BackupLimits
import com.tanquecerto.app.domain.backup.content
import com.tanquecerto.app.domain.backup.fullRefuel
import com.tanquecerto.app.domain.backup.jpeg
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.onix
import com.tanquecerto.app.domain.backup.photo
import com.tanquecerto.app.domain.backup.reading
import com.tanquecerto.app.domain.backup.settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCollectorTest {
    private val garage = InMemoryPreferences()
    private val vehicles = VehicleStore(garage, { null }, {})
    private val adjustments = SettingsStore(InMemoryPreferences())
    private val apps = MonitoredAppsStore(garage)
    private val photos = mutableMapOf<String, ByteArray>()
    private val collector = BackupCollector(vehicles, adjustments, apps, photos::get)

    private fun history(unreadable: Int = 0) =
        HistorySnapshot(content.refuels, listOf(reading), content.comparisons, unreadable)

    @Test
    fun gathersEverythingTheAppHas() {
        photos["foto"] = jpeg()
        vehicles.add(onix.copy(photoPath = "foto"))
        vehicles.add(motorcycle)
        adjustments.restore(settings)
        apps.replaceAll(content.monitoredApps)

        assertEquals(CollectedBackup(content, LeftOut()), collector.collect(history()))
    }

    @Test
    fun countsWhatCannotGo() {
        vehicles.add(onix.copy(photoPath = "sumiu"))
        garage.edit().putString("vehicles", garage.getString("vehicles", "") + "\nilegivel").apply()

        val collected = collector.collect(history(unreadable = 2))

        assertEquals(LeftOut(photos = 1, unreadable = 3, refuelsWithoutVehicle = 1), collected.leftOut)
        assertEquals(listOf(fullRefuel), collected.content.refuels)
        assertNull(collected.content.vehicles.single().photo)
    }

    /** Uma foto que não cabe não tira o lugar das seguintes. */
    @Test
    fun photosStopAtTheBudget() {
        val large = jpeg(BackupLimits.MAX_PHOTO_BYTES)
        val fitting = BackupLimits.MAX_PHOTOS_BYTES / BackupLimits.MAX_PHOTO_BYTES
        val names = List(fitting + 1) { "f$it" }
        // A primeira é pequena: ocupa o espaço que faria a última grande caber.
        names.forEach { photos[it] = if (it == "f0") jpeg() else large }
        photos["fim"] = jpeg()
        (names + "fim").forEach { vehicles.add(motorcycle.copy(id = it, photoPath = it)) }

        val collected = collector.collect(HistorySnapshot(emptyList(), emptyList(), emptyList(), unreadable = 0))

        assertEquals(LeftOut(photos = 1), collected.leftOut)
        assertEquals(listOf("f$fitting"), collected.content.vehicles.filter { it.photo == null }.map { it.vehicle.id })
        assertEquals(photo(), collected.content.vehicles.last().photo)
    }
}
