package com.tanquecerto.app.data.backup

import com.tanquecerto.app.data.InMemoryPreferences
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupPlace
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.BackupSection
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.origin
import com.tanquecerto.app.domain.backup.reading
import com.tanquecerto.app.domain.backup.simpleRefuel
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupExporterTest {
    private class FakeDestination(private val accepts: Boolean = true) : BackupDestination {
        var written: ByteArray? = null
        var discarded = false

        override fun write(bytes: ByteArray): Boolean = accepts.also { written = bytes }

        override fun discard() {
            discarded = true
        }
    }

    private val garage = InMemoryPreferences()
    private val vehicles = VehicleStore(garage, { null }, {}).apply { add(motorcycle) }
    private val history = FakeHistory(listOf(simpleRefuel), listOf(reading))
    private val waiting = ArrayDeque<Runnable>()
    private val exporter = BackupExporter(
        history,
        BackupCollector(vehicles, SettingsStore(InMemoryPreferences()), MonitoredAppsStore(garage)) { null },
        { origin },
        background = waiting::add,
        main = Executor { it.run() }
    )

    private fun export(destination: FakeDestination): ExportResult {
        exporter.export(destination)
        while (waiting.isNotEmpty()) waiting.removeFirst().run()
        return (exporter.state as ExportState.Finished).result
    }

    @Test
    fun writesAFileThatOpens() {
        val destination = FakeDestination()

        assertEquals(ExportResult.Success(LeftOut()), export(destination))

        val file = (BackupDecoder.decode(requireNotNull(destination.written), "") as BackupDecoding.Success).file
        assertEquals(listOf(simpleRefuel), (file as BackupFile.Full).content.refuels)
        assertEquals(false, destination.discarded)
    }

    /** Dois toques, ou a tela recriada no meio, não gravam dois arquivos. */
    @Test
    fun secondRequestWhileRunningIsIgnoredAndTheResultWaitsToBeSeen() {
        val second = FakeDestination()
        exporter.export(FakeDestination())
        assertEquals(ExportState.Running, exporter.state)
        exporter.acknowledge()
        assertEquals(ExportState.Running, exporter.state)

        assertEquals(ExportResult.Success(LeftOut()), export(second))

        assertNull(second.written)
        exporter.acknowledge()
        assertEquals(ExportState.Idle, exporter.state)
    }

    @Test
    fun whateverFailsLeavesNoFileBehind() {
        val refused = FakeDestination(accepts = false)
        assertEquals(ExportResult.NotWritten, export(refused))

        val unrestorable = FakeDestination()
        history.priceReadings = listOf(reading.copy(price = PricePerLiter(Int.MAX_VALUE)))
        assertEquals(
            ExportResult.NotRestorable(
                BackupProblem.InvalidValue(BackupPlace(BackupSection.PRICE_READING, 1, "priceThousandths"))
            ),
            export(unrestorable)
        )
        assertNull(unrestorable.written)

        val unread = FakeDestination()
        history.failsToLoad = true
        assertEquals(ExportResult.HistoryUnavailable, export(unread))

        assertTrue(listOf(refused, unrestorable, unread).all { it.discarded })
    }
}
