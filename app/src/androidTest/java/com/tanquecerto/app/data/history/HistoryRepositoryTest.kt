package com.tanquecerto.app.data.history

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.time.Duration
import java.time.ZoneId
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** O banco de verdade, em memória. Tudo roda na própria thread do teste. */
@RunWith(AndroidJUnit4::class)
class HistoryRepositoryTest {
    private val unreadable = mutableListOf<String>()
    private lateinit var database: HistoryDatabase
    private lateinit var repository: HistoryRepository

    private val refuel = Refuel(
        id = "a",
        vehicleId = "carro",
        atMillis = NOW,
        fuel = Fuel.ETHANOL,
        price = PricePerLiter(4_000),
        cashback = PricePerLiter(200),
        milliliters = 40_000,
        totalCents = 16_000,
        odometerKm = 10_000,
        fullTank = true,
        missedPrevious = true,
        compared = ComparedFuel(Fuel.REGULAR, PricePerLiter(6_000), 1.43)
    )
    private val reading = PriceReading("posto", Fuel.ETHANOL, PricePerLiter(4_000), NOW)

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HistoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val direct = Executor { it.run() }
        repository = HistoryRepository(
            database,
            HistoryTasks(direct, direct) { _, error -> throw AssertionError(error) },
            zone = { ZoneId.of("America/Sao_Paulo") },
            now = { NOW },
            logUnreadable = unreadable::add
        )
    }

    @After
    fun close() = database.close()

    private fun <T> answer(request: ((HistoryResult<T>) -> Unit) -> Unit): T {
        var result: HistoryResult<T>? = null
        request { result = it }
        return (result as HistoryResult.Success<T>).value
    }

    private fun save(vararg refuels: Refuel) = refuels.forEach { item ->
        answer { repository.saveRefuel(item, it) }
    }

    private fun savePrices(vararg readings: PriceReading) = answer {
        repository.savePriceReadings(readings.toList(), it)
    }

    private fun refuels(vehicleId: String? = null) = answer { repository.loadRefuels(vehicleId, it) }

    private fun countOf(vehicleId: String): Int = answer { repository.countRefuelsOf(vehicleId, it) }

    private fun prices(app: String = "posto") = answer { repository.loadPriceReadings(app, it) }

    @Test
    fun savesUpdatesAndFindsByIdentifier() {
        val minimal = refuel.copy(id = "b", cashback = null, odometerKm = null, compared = null)
        save(refuel, minimal)

        assertEquals(refuel, answer { repository.findRefuel("a", it) })
        assertEquals(minimal, answer { repository.findRefuel("b", it) })
        assertNull(answer { repository.findRefuel("inexistente", it) })

        val edited = refuel.copy(odometerKm = 10_500)
        save(edited)
        assertEquals(edited, answer { repository.findRefuel("a", it) })
        assertEquals(2, refuels().size)
    }

    @Test
    fun listsFromNewestToOldestInTheDomainOrder() {
        val all = listOf(
            refuel.copy(id = "1", atMillis = NOW - 1),
            refuel.copy(id = "2", odometerKm = null),
            refuel.copy(id = "3", odometerKm = 10_000),
            refuel.copy(id = "4", odometerKm = 20_000, vehicleId = "moto"),
            refuel.copy(id = "5", odometerKm = 20_000),
            refuel.copy(id = "6", atMillis = NOW + 1)
        )
        save(*all.shuffled().toTypedArray())

        assertEquals(all.sortedWith(Refuel.chronological).reversed(), refuels())
        assertEquals(listOf("6", "5", "3", "2", "1"), refuels("carro").map { it.id })
    }

    @Test
    fun deletingAndSavingAgainUndoes() {
        save(refuel)

        answer { repository.deleteRefuel("a", it) }
        assertTrue(refuels().isEmpty())
        answer { repository.deleteRefuel("a", it) }

        save(refuel)
        assertEquals(listOf(refuel), refuels())
    }

    @Test
    fun countsAndDeletesOnlyOneVehicle() {
        val other = refuel.copy(id = "c", vehicleId = "moto")
        save(refuel, refuel.copy(id = "b"), other)
        assertEquals(2, countOf("carro"))

        answer { repository.deleteVehicleWithRefuels("carro", { true }, it) }

        assertEquals(0, countOf("carro"))
        assertEquals(listOf(other), refuels())
    }

    @Test
    fun aVehicleThatStaysKeepsItsRefuels() {
        save(refuel)
        val direct = Executor { it.run() }
        val tolerant = HistoryRepository(database, HistoryTasks(direct, direct) { _, _ -> })
        var result: HistoryResult<Unit>? = null

        tolerant.deleteVehicleWithRefuels("carro", { false }) { result = it }

        assertTrue(result is HistoryResult.Failure)
        assertEquals(listOf(refuel), refuels())
    }

    @Test
    fun unknownFuelIsIgnoredReportedAndKept() {
        save(refuel)
        database.refuels().save(refuel.toEntity().copy(id = "novo", fuel = "HIDROGENIO"))

        assertEquals(listOf(refuel), refuels())
        assertNull(answer { repository.findRefuel("novo", it) })
        assertEquals(2, unreadable.size)
        assertEquals(1, answer { repository.loadEverything(it) }.unreadable)
        assertEquals(2, database.refuels().all().size)
    }

    @Test
    fun samePriceOnTheSameDayIsStoredOnce() {
        val anHourLater = reading.copy(atMillis = NOW + Duration.ofHours(1).toMillis())
        val nextDay = reading.copy(atMillis = NOW + Duration.ofDays(1).toMillis())
        val otherPrice = anHourLater.copy(price = PricePerLiter(4_100))
        val otherFuel = reading.copy(fuel = Fuel.REGULAR)
        val otherApp = reading.copy(appPackage = "outro")

        savePrices(reading, otherFuel, otherApp)
        savePrices(anHourLater, otherPrice)
        savePrices(nextDay)

        assertEquals(listOf(reading, otherFuel, otherPrice, nextDay), prices())
        assertEquals(listOf(otherApp), prices("outro"))
    }

    @Test
    fun savingPricesDeletesTheExpiredOnes() {
        val limit = reading.copy(atMillis = NOW - Duration.ofDays(180).toMillis())
        val expired = reading.copy(appPackage = "outro", atMillis = limit.atMillis - 1)
        database.priceReadings().addMissing(listOf(limit, expired).map { it.toEntity(ZoneId.of("America/Sao_Paulo")) })

        savePrices(reading)

        assertEquals(listOf(limit, reading), prices())
        assertTrue(prices("outro").isEmpty())
    }

    @Test
    fun theDeadlineAlsoHoldsWithoutNewReadings() {
        savePrices(reading)
        val retention = Duration.ofDays(180).toMillis()

        repository.deleteExpiredPriceReadings(reading.atMillis + retention)
        assertEquals(listOf(reading), prices())

        repository.deleteExpiredPriceReadings(reading.atMillis + retention + 1)
        assertTrue(prices().isEmpty())
    }

    @Test
    fun savingNoPricesChangesNothing() {
        savePrices(reading)

        savePrices()

        assertEquals(listOf(reading), prices())
    }

    @Test
    fun deletingPricesKeepsTheRefuels() {
        save(refuel)
        savePrices(reading)

        answer { repository.deletePriceReadings(it) }

        assertTrue(prices().isEmpty())
        assertEquals(listOf(refuel), refuels())
    }

    @Test
    fun replacingLeavesOnlyWhatCameFromTheBackup() {
        save(refuel)
        savePrices(reading)
        val snapshot = HistorySnapshot(
            refuels = listOf(refuel.copy(id = "novo")),
            priceReadings = listOf(reading.copy(price = PricePerLiter(4_500))),
            unreadable = 0
        )

        answer { repository.restore(snapshot.refuels, snapshot.priceReadings, RestoreMode.REPLACE, it) }

        assertEquals(snapshot, answer { repository.loadEverything(it) })
    }

    @Test
    fun mergingAddsWhatIsMissingAndKeepsTheLocalVersion() {
        save(refuel)
        savePrices(reading)
        val new = refuel.copy(id = "novo", atMillis = NOW - 1)
        val newPrice = reading.copy(price = PricePerLiter(4_500), atMillis = NOW + 1)

        val added = answer {
            repository.restore(
                listOf(refuel.copy(odometerKm = 1), new),
                listOf(reading, newPrice),
                RestoreMode.MERGE,
                it
            )
        }

        assertEquals(setOf("novo"), added)
        assertEquals(
            HistorySnapshot(listOf(refuel, new), listOf(reading, newPrice), unreadable = 0),
            answer { repository.loadEverything(it) }
        )
    }

    /** Um backup antigo não traz de volta o que passou do prazo. */
    @Test
    fun restoringLeavesOutExpiredPrices() {
        val limit = reading.copy(atMillis = NOW - Duration.ofDays(180).toMillis())
        val expired = reading.copy(appPackage = "outro", atMillis = limit.atMillis - 1)

        answer { repository.restore(emptyList(), listOf(limit, expired), RestoreMode.MERGE, it) }

        assertEquals(listOf(limit), answer { repository.loadEverything(it) }.priceReadings)
    }

    /** Desfazer uma restauração não apaga o que já existia. */
    @Test
    fun deletesOnlyTheGivenRefuels() {
        save(refuel, refuel.copy(id = "b"), refuel.copy(id = "c"))

        answer { repository.deleteRefuels(setOf("b", "c", "inexistente"), it) }

        assertEquals(listOf(refuel), refuels())
    }

    @Test
    fun observersHearOnlyWhatConcernsThem() {
        var refuelChanges = 0
        var priceChanges = 0
        val subscription = repository.observeRefuels { refuelChanges++ }
        repository.observePriceReadings { priceChanges++ }

        save(refuel)
        savePrices(reading)
        refuels()
        assertEquals(1 to 1, refuelChanges to priceChanges)

        answer { repository.restore(emptyList(), emptyList(), RestoreMode.REPLACE, it) }
        assertEquals(2 to 2, refuelChanges to priceChanges)

        subscription.cancel()
        save(refuel)
        assertEquals(2, refuelChanges)
    }

    private companion object {
        /** 22/12/2025, às 8h em Brasília. */
        const val NOW = 1_766_401_200_000L
    }
}
