package com.tanquecerto.app.data.history

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.time.Duration
import java.time.ZoneId
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val comparison = PriceComparison(
        id = "a",
        atMillis = NOW - Duration.ofHours(1).toMillis(),
        source = ReadingSource.SCREEN,
        appPackage = "posto",
        prices = pricesOf(ethanol = 4_000, regular = 6_000),
        best = Fuel.ETHANOL
    )

    private fun pricesOf(ethanol: Int, regular: Int, cashback: Map<Fuel, Int> = emptyMap()) = FuelPrices(
        mapOf(Fuel.ETHANOL to PricePerLiter(ethanol), Fuel.REGULAR to PricePerLiter(regular)),
        cashback.mapValues { PricePerLiter(it.value) }
    )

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

    private fun saveComparisons(vararg comparisons: PriceComparison) = comparisons.forEach { item ->
        answer { repository.saveComparison(item, it) }
    }

    private fun comparisons() = answer { repository.loadComparisons(it) }

    private fun restore(comparisons: List<PriceComparison>, mode: RestoreMode): AddedRecords = answer {
        repository.restore(emptyList(), emptyList(), comparisons, mode, it)
    }

    /** Preço que ficou sem a comparação, ou de uma comparação diferente. */
    private fun storedPriceRows(): Int =
        database.query("SELECT COUNT(*) FROM comparison_prices", null).use {
            it.moveToFirst()
            it.getInt(0)
        }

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
    fun comparisonsComeFromNewestToOldestWithTheirPrices() {
        val typed = comparison.copy(
            id = "b", atMillis = NOW, source = ReadingSource.TYPED, appPackage = null,
            prices = pricesOf(4_100, 6_100, mapOf(Fuel.REGULAR to 150)), best = null
        )
        val sameTime = typed.copy(id = "c", source = ReadingSource.SCREENSHOT)

        saveComparisons(typed, comparison, sameTime)

        assertEquals(listOf(sameTime, typed, comparison), comparisons())
    }

    @Test
    fun repeatingTheComparisonOnTheSameDayKeepsOneRow() {
        val again = comparison.copy(id = "b", atMillis = NOW, best = null)

        saveComparisons(comparison, again)

        assertEquals(listOf(again.copy(id = "a")), comparisons())
        assertEquals(2, storedPriceRows())
    }

    /** Apagado o histórico, reenviar a última leitura a põe de volta; reenviar de novo não a repete. */
    @Test
    fun resendingTheLastReadingStoresItOnce() {
        val last = LastReading(comparison.prices, comparison.atMillis, "posto", ReadingSource.SCREEN)
        repository.saveComparison(last, vehicle = null)
        answer { repository.deletePriceReadings(it) }

        repository.saveComparison(last, vehicle = null)
        val stored = comparisons().single()
        repository.saveComparison(last, vehicle = null)

        assertEquals(comparison.copy(id = stored.id, best = null), stored)
        assertEquals(listOf(stored), comparisons())
    }

    /** Uma data que ainda não chegou não pode ser a mais recente para sempre. */
    @Test
    fun aComparisonFromTheFutureDoesNotHideTheRepetition() {
        val future = comparison.copy(id = "futura", atMillis = NOW + Duration.ofDays(1).toMillis() + 1)
        val again = comparison.copy(id = "b", atMillis = NOW)
        database.comparisons().addMissing(listOf(future.toEntity()))

        saveComparisons(comparison, again)

        assertEquals(listOf(future, again.copy(id = "a")), comparisons())
    }

    /** Mesmo sem ser a mais recente: a restauração de um backup pode ter trazido outras. */
    @Test
    fun changingTheCashbackUpdatesTheReadingAlreadySaved() {
        val newer = comparison.copy(id = "b", atMillis = NOW, appPackage = "outro")
        val withCashback = comparison.copy(
            id = "c", prices = pricesOf(4_000, 6_000, mapOf(Fuel.REGULAR to 900)), best = Fuel.REGULAR
        )

        saveComparisons(comparison, newer, withCashback)
        assertEquals(listOf(newer, withCashback.copy(id = "a")), comparisons())

        saveComparisons(comparison.copy(id = "d"))
        assertEquals(listOf(newer, comparison), comparisons())
        assertEquals(4, storedPriceRows())
    }

    @Test
    fun aReadingIsSavedWithTheWinnerForTheCar() {
        val flex = Vehicle("carro", "Carro", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
        val last = LastReading(comparison.prices, comparison.atMillis, "posto", ReadingSource.SCREEN)

        repository.saveComparison(last, flex)

        val saved = comparisons().single()
        assertEquals(comparison.copy(id = saved.id), saved)

        repository.saveComparison(last.copy(prices = FuelPrices(mapOf(Fuel.DIESEL to PricePerLiter(5_990)))), flex)
        assertEquals(listOf(saved), comparisons())
    }

    @Test
    fun unknownValuesHideTheWholeComparisonAndKeepIt() {
        val row = comparison.toEntity()
        val unknownPrice = ComparisonPriceEntity("novo", "HIDROGENIO", 9_000, null)
        database.comparisons().save(
            row.copy(row.comparison.copy(id = "novo", atMillis = NOW), row.prices.map { it.copy(comparisonId = "novo") } + unknownPrice)
        )
        database.comparisons().save(
            row.copy(row.comparison.copy(id = "origem", source = "RADIO"), row.prices.map { it.copy(comparisonId = "origem") })
        )

        saveComparisons(comparison)

        assertEquals(listOf(comparison), comparisons())
        assertEquals(1, unreadable.size)
        val everything = answer { repository.loadEverything(it) }
        assertEquals(listOf(comparison), everything.comparisons)
        assertEquals(2, everything.unreadable)
        assertEquals(listOf("novo", "origem", "a"), database.comparisons().all().map { it.comparison.id })
        assertEquals(7, storedPriceRows())
    }

    @Test
    fun savingAComparisonDeletesTheExpiredOnes() {
        val limit = comparison.copy(id = "limite", atMillis = NOW - Duration.ofDays(180).toMillis())
        val expired = limit.copy(id = "vencida", atMillis = limit.atMillis - 1)
        database.comparisons().addMissing(listOf(limit, expired).map { it.toEntity() })

        saveComparisons(comparison)

        assertEquals(listOf(comparison, limit), comparisons())
        assertEquals(4, storedPriceRows())
    }

    @Test
    fun theDeadlineOfComparisonsAlsoHoldsWithoutNewOnes() {
        saveComparisons(comparison)
        val retention = Duration.ofDays(180).toMillis()

        repository.deleteExpiredPriceReadings(comparison.atMillis + retention)
        assertEquals(listOf(comparison), comparisons())

        repository.deleteExpiredPriceReadings(comparison.atMillis + retention + 1)
        assertTrue(comparisons().isEmpty())
    }

    @Test
    fun deletingPricesAlsoDeletesTheComparisons() {
        saveComparisons(comparison)

        answer { repository.deletePriceReadings(it) }

        assertTrue(comparisons().isEmpty())
        assertEquals(0, storedPriceRows())
    }

    @Test
    fun thereArePricesWithAReadingOrAComparisonAlone() {
        fun hasPrices() = answer { repository.hasPrices(it) }
        save(refuel)
        assertFalse(hasPrices())

        savePrices(reading)
        assertTrue(hasPrices())
        answer { repository.deletePriceReadings(it) }
        assertFalse(hasPrices())

        saveComparisons(comparison)
        assertTrue(hasPrices())
        answer { repository.deletePriceReadings(it) }
        assertFalse(hasPrices())
    }

    @Test
    fun replacingLeavesOnlyTheComparisonsOfTheBackup() {
        saveComparisons(comparison)
        val fromBackup = comparison.copy(prices = pricesOf(4_500, 6_500))

        restore(listOf(fromBackup), RestoreMode.REPLACE)

        assertEquals(listOf(fromBackup), answer { repository.loadEverything(it) }.comparisons)
        assertEquals(2, storedPriceRows())
    }

    /** Um id que já existe não pode ganhar os preços da outra versão. */
    @Test
    fun mergingAddsOnlyTheComparisonsWithANewIdentifier() {
        saveComparisons(comparison)
        val otherVersion = comparison.copy(
            prices = FuelPrices(comparison.prices.byFuel + (Fuel.PREMIUM to PricePerLiter(6_300)))
        )
        val new = comparison.copy(id = "novo", atMillis = NOW)

        val added = restore(listOf(otherVersion, new), RestoreMode.MERGE)

        assertEquals(AddedRecords(refuels = emptySet(), comparisons = setOf("novo")), added)
        assertEquals(listOf(new, comparison), comparisons())
        assertEquals(4, storedPriceRows())
    }

    @Test
    fun restoringLeavesOutExpiredComparisons() {
        val limit = comparison.copy(atMillis = NOW - Duration.ofDays(180).toMillis())
        val expired = limit.copy(id = "vencida", atMillis = limit.atMillis - 1)

        for (mode in RestoreMode.entries) {
            restore(listOf(limit, expired), mode)
            assertEquals("$mode", listOf(limit), comparisons())
        }
    }

    @Test
    fun replacingLeavesOnlyWhatCameFromTheBackup() {
        save(refuel)
        savePrices(reading)
        val snapshot = HistorySnapshot(
            refuels = listOf(refuel.copy(id = "novo")),
            priceReadings = listOf(reading.copy(price = PricePerLiter(4_500))),
            comparisons = emptyList(),
            unreadable = 0
        )

        answer { repository.restore(snapshot.refuels, snapshot.priceReadings, snapshot.comparisons, RestoreMode.REPLACE, it) }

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
                emptyList(),
                RestoreMode.MERGE,
                it
            )
        }

        assertEquals(AddedRecords(refuels = setOf("novo"), comparisons = emptySet()), added)
        assertEquals(
            HistorySnapshot(listOf(refuel, new), listOf(reading, newPrice), comparisons = emptyList(), unreadable = 0),
            answer { repository.loadEverything(it) }
        )
    }

    /** Um backup antigo não traz de volta o que passou do prazo. */
    @Test
    fun restoringLeavesOutExpiredPrices() {
        val limit = reading.copy(atMillis = NOW - Duration.ofDays(180).toMillis())
        val expired = reading.copy(appPackage = "outro", atMillis = limit.atMillis - 1)

        answer { repository.restore(emptyList(), listOf(limit, expired), emptyList(), RestoreMode.MERGE, it) }

        assertEquals(listOf(limit), answer { repository.loadEverything(it) }.priceReadings)
    }

    /** Desfazer uma restauração não apaga o que já existia. */
    @Test
    fun undoingDeletesOnlyWhatWasAdded() {
        save(refuel, refuel.copy(id = "b"), refuel.copy(id = "c"))
        saveComparisons(comparison)
        val added = restore(listOf(comparison, comparison.copy(id = "novo", atMillis = NOW)), RestoreMode.MERGE)

        answer { repository.deleteAdded(added.copy(refuels = setOf("b", "c", "inexistente")), it) }

        assertEquals(listOf(refuel), refuels())
        assertEquals(listOf(comparison), comparisons())
        assertEquals(2, storedPriceRows())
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

        saveComparisons(comparison)
        comparisons()
        assertEquals(1 to 2, refuelChanges to priceChanges)

        answer { repository.restore(emptyList(), emptyList(), emptyList(), RestoreMode.REPLACE, it) }
        assertEquals(2 to 3, refuelChanges to priceChanges)

        subscription.cancel()
        save(refuel)
        assertEquals(2, refuelChanges)
    }

    private companion object {
        /** 22/12/2025, às 8h em Brasília. */
        const val NOW = 1_766_401_200_000L
    }
}
