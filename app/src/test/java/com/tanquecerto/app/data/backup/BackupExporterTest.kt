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
import com.tanquecerto.app.domain.backup.fullComparison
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
    /** [content] é o que a pessoa encontraria no lugar escolhido; `null`, nada. */
    private class FakeDestination(
        var content: String? = "",
        private val outcome: WriteOutcome = WriteOutcome.WRITTEN
    ) : BackupDestination {
        override fun isEmpty(): Boolean = content == ""

        override fun write(bytes: ByteArray): WriteOutcome = outcome.also {
            when (outcome) {
                WriteOutcome.WRITTEN -> content = String(bytes)
                WriteOutcome.NOT_STARTED -> Unit
                WriteOutcome.BROKEN -> content = "{"
            }
        }

        override fun discard() {
            content = null
        }
    }

    private val garage = InMemoryPreferences()
    private val vehicles = VehicleStore(garage, { null }, {}).apply { add(motorcycle) }
    private val history = FakeHistory(listOf(simpleRefuel), listOf(reading), listOf(fullComparison))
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

        val written = requireNotNull(destination.content).toByteArray()
        val file = (BackupDecoder.decode(written, "") as BackupDecoding.Success).file as BackupFile.Full
        assertEquals(listOf(simpleRefuel), file.content.refuels)
        assertEquals(listOf(fullComparison), file.content.comparisons)
    }

    /** O seletor já criou o arquivo do segundo pedido: ignorado, ele ficaria vazio. */
    @Test
    fun secondRequestWhileRunningIsAlsoWrittenAndTheResultWaitsToBeSeen() {
        val first = FakeDestination()
        val second = FakeDestination()
        exporter.export(first)
        assertEquals(ExportState.Running, exporter.state)
        exporter.acknowledge()
        assertEquals(ExportState.Running, exporter.state)

        assertEquals(ExportResult.Success(LeftOut()), export(second))

        listOf(first, second).forEach {
            val written = requireNotNull(it.content).toByteArray()
            assertTrue(BackupDecoder.decode(written, "") is BackupDecoding.Success)
        }
        exporter.acknowledge()
        assertEquals(ExportState.Idle, exporter.state)
    }

    @Test
    fun aFileThatWorkedDoesNotHideTheOneThatDidNot() {
        val failure = ExportResult.NotWritten(overOldFile = false)

        exporter.export(FakeDestination(outcome = WriteOutcome.BROKEN))
        assertEquals(failure, export(FakeDestination()))
        exporter.acknowledge()

        exporter.export(FakeDestination())
        assertEquals(failure, export(FakeDestination(outcome = WriteOutcome.BROKEN)))
        exporter.acknowledge()

        assertEquals(ExportResult.Success(LeftOut()), export(FakeDestination()))
    }

    private val unrestorable = ExportResult.NotRestorable(
        BackupProblem.InvalidValue(BackupPlace(BackupSection.PRICE_READING, 1, "priceThousandths"))
    )

    /** O seletor do Android cria o arquivo vazio, e vazio ele passaria por backup. */
    @Test
    fun newFileIsErasedWhateverFails() {
        val broken = FakeDestination(outcome = WriteOutcome.BROKEN)
        assertEquals(ExportResult.NotWritten(overOldFile = false), export(broken))

        val closed = FakeDestination(outcome = WriteOutcome.NOT_STARTED)
        assertEquals(ExportResult.NotOpened, export(closed))

        val refused = FakeDestination()
        history.priceReadings = listOf(reading.copy(price = PricePerLiter(Int.MAX_VALUE)))
        assertEquals(unrestorable, export(refused))

        val unread = FakeDestination()
        history.failsToLoad = true
        assertEquals(ExportResult.HistoryUnavailable, export(unread))

        listOf(broken, closed, refused, unread).forEach { assertNull(it.content) }
    }

    @Test
    fun oldBackupSurvivesEveryFailureBeforeWriting() {
        val closed = FakeDestination("backup antigo", WriteOutcome.NOT_STARTED)
        assertEquals(ExportResult.NotOpened, export(closed))

        val refused = FakeDestination("backup antigo")
        history.priceReadings = listOf(reading.copy(price = PricePerLiter(Int.MAX_VALUE)))
        assertEquals(unrestorable, export(refused))

        val unread = FakeDestination("backup antigo")
        history.failsToLoad = true
        assertEquals(ExportResult.HistoryUnavailable, export(unread))

        listOf(closed, refused, unread).forEach { assertEquals("backup antigo", it.content) }
    }

    /** O antigo já se perdeu ao começar: resta dizer isso e não deixar um pedaço no lugar dele. */
    @Test
    fun oldBackupLostInTheMiddleOfTheWritingIsReported() {
        val old = FakeDestination("backup antigo", WriteOutcome.BROKEN)

        assertEquals(ExportResult.NotWritten(overOldFile = true), export(old))

        assertNull(old.content)
    }
}
