package com.tanquecerto.app.ui.backup

import com.tanquecerto.app.data.InMemoryPreferences
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.backup.BackupImporter
import com.tanquecerto.app.data.backup.FakeHistory
import com.tanquecerto.app.data.backup.OpenedBackup
import com.tanquecerto.app.data.backup.PendingHistory
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.ImportMode
import com.tanquecerto.app.domain.backup.ImportReview
import com.tanquecerto.app.domain.backup.content
import com.tanquecerto.app.domain.backup.fullComparison
import com.tanquecerto.app.domain.backup.fullFile
import com.tanquecerto.app.domain.backup.motorcycle
import com.tanquecerto.app.domain.backup.onix
import com.tanquecerto.app.domain.backup.origin
import com.tanquecerto.app.domain.backup.simpleComparison
import com.tanquecerto.app.domain.history.PriceHistory
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ImportSessionTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val garage = InMemoryPreferences()
    private val vehicles = VehicleStore(garage, { null }, {})
    private val history = FakeHistory()
    private val themes = mutableListOf<AppTheme>()
    private var reads = 0
    private var now = origin.createdAtMillis

    /** O que foi para o fundo só roda em [work]: dá para olhar o que a tela veria no meio. */
    private val waiting = ArrayDeque<Runnable>()
    private val direct = Executor { it.run() }

    private fun work() {
        while (waiting.isNotEmpty()) waiting.removeFirst().run()
    }

    private fun session(opened: OpenedBackup): ImportSession = ImportSession(
        open = { opened.also { reads++ } },
        importer = BackupImporter(
            history,
            vehicles,
            VehicleImages(folder.root, logFailure = {}) { null },
            SettingsStore(InMemoryPreferences()),
            MonitoredAppsStore(garage),
            PendingHistory(folder.root),
            { now },
            waiting::add,
            direct
        ),
        newId = { error("Nada a duplicar") },
        useTheme = themes::add,
        background = waiting::add,
        main = direct
    )

    private fun reviewing(file: BackupFile) = session(OpenedBackup.Ready(file)).also { work() }

    private fun names() = vehicles.getVehicles().map { it.name }

    @Test
    fun writesOnlyAfterTheConfirmationAndOnlyOnce() {
        val session = reviewing(fullFile)
        assertTrue(session.stage is ImportStage.Reviewing)
        assertTrue(names().isEmpty() && history.refuels.isEmpty())

        session.confirm(ImportMode.MERGE, emptyMap())
        assertTrue(session.stage is ImportStage.Applying)
        // Segundo toque, ou a tela recriada no meio.
        session.confirm(ImportMode.MERGE, emptyMap())
        work()

        assertEquals(ImportStage.Finished(ImportFinish.RESTORED), session.stage)
        assertEquals(listOf(onix.name, motorcycle.name), names())
        assertEquals(listOf(AppTheme.DARK), themes)
        assertEquals(1, reads)
    }

    /** O prazo conta de agora, não de quando o arquivo foi criado. */
    @Test
    fun comparisonsOutOfTimeAreNotWritten() {
        val expired = fullComparison.copy(
            id = "vencida",
            atMillis = origin.createdAtMillis - PriceHistory.RETENTION.toMillis() - 1
        )
        val session = reviewing(fullFile.copy(content = content.copy(comparisons = listOf(fullComparison, expired))))
        // O que ia ser gravado fica à parte quando o processo morre no fim.
        history.diesOn = RestoreMode.REPLACE

        session.confirm(ImportMode.REPLACE, emptyMap())
        work()

        val pending = PendingHistory(folder.root).read(requireNotNull(vehicles.pendingHistory()))
        assertEquals(listOf(fullComparison), requireNotNull(pending).comparisons)
    }

    /** O número que a pessoa confirmou deixou de ser verdade. */
    @Test
    fun comparisonThatExpiresDuringTheReviewIsShownAgain() {
        val session = reviewing(fullFile)
        now = simpleComparison.atMillis + PriceHistory.RETENTION.toMillis() + 1

        session.confirm(ImportMode.REPLACE, emptyMap())
        work()

        val review = (session.stage as ImportStage.Reviewing).review as ImportReview.Full
        assertEquals(listOf(fullComparison), review.comparisons)
        assertTrue(names().isEmpty())
    }

    @Test
    fun whatChangedInTheAppIsShownAgainBeforeWriting() {
        vehicles.add(motorcycle.copy(id = "outra", name = "Outra"))
        val session = reviewing(fullFile)
        vehicles.add(motorcycle.copy(name = "Nova", tankLiters = 9))

        session.confirm(ImportMode.REPLACE, emptyMap())
        work()

        val stage = session.stage as ImportStage.Reviewing
        assertEquals(ImportNotice.STORED_DATA_CHANGED, stage.notice)
        assertEquals(listOf("Outra", "Nova"), names())
        assertTrue(history.refuels.isEmpty())
    }

    @Test
    fun failureGoesBackToTheReviewAndCanBeTriedAgain() {
        val session = reviewing(fullFile)
        history.failsToRestore += RestoreMode.MERGE
        session.confirm(ImportMode.MERGE, emptyMap())
        work()
        assertEquals(ImportNotice.NOT_SAVED, (session.stage as ImportStage.Reviewing).notice)
        assertTrue(names().isEmpty())

        history.failsToRestore.clear()
        session.confirm(ImportMode.MERGE, emptyMap())
        work()

        assertEquals(ImportStage.Finished(ImportFinish.RESTORED), session.stage)
    }

    /** A chave da tela é o id: abrir de novo depois de o processo morrer não duplica o veículo. */
    @Test
    fun sharedVehicleOpenedTwiceWithTheSameKeyEntersOnce() {
        val file = BackupFile.SharedVehicle(origin, onix.copy(id = "chave"))
        repeat(2) {
            val session = reviewing(file)
            session.confirm(ImportMode.MERGE, emptyMap())
            work()
            assertEquals(ImportStage.Finished(ImportFinish.VEHICLE_ADDED), session.stage)
        }

        assertEquals(listOf("chave"), vehicles.getVehicles().map { it.id })
        assertTrue(themes.isEmpty())
    }

    @Test
    fun saysWhyTheFileCannotBeUsed() {
        fun refusal(opened: OpenedBackup) = (session(opened).also { work() }.stage as ImportStage.Refused).refusal

        assertEquals(ImportRefusal.FileUnavailable, refusal(OpenedBackup.Unavailable))
        assertEquals(
            ImportRefusal.InvalidFile(BackupProblem.Damaged),
            refusal(OpenedBackup.Refused(BackupProblem.Damaged))
        )
        history.failsToLoad = true
        assertEquals(ImportRefusal.StoredDataUnavailable, refusal(OpenedBackup.Ready(fullFile)))
    }
}
