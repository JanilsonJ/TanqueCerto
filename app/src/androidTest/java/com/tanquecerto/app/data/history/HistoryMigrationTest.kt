package com.tanquecerto.app.data.history

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.util.concurrent.Executor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Bancos de versões antigas, com dados, abertos pela atual. O arquivo é só do teste, nunca o do app. */
@RunWith(AndroidJUnit4::class)
class HistoryMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), HistoryDatabase::class.java)

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val complete = Refuel(
        id = "completo",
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
    private val minimal = complete.copy(
        id = "minimo", atMillis = NOW - 1, cashback = null, odometerKm = null,
        fullTank = false, missedPrevious = false, compared = null
    )
    private val readings = listOf(
        PriceReading("posto", Fuel.ETHANOL, PricePerLiter(4_000), NOW - 1),
        PriceReading("posto", Fuel.REGULAR, PricePerLiter(6_000), NOW)
    )

    @After
    fun delete() {
        context.deleteDatabase(FILE)
    }

    @Test
    fun version1KeepsItsDataAndStartsWithoutComparisons() {
        helper.createDatabase(FILE, 1).use(::insertVersion1Data)

        // Confere cada tabela com o esquema exportado da versão 2.
        helper.runMigrationsAndValidate(FILE, 2, true).close()

        val database = Room.databaseBuilder(context, HistoryDatabase::class.java, FILE)
            .allowMainThreadQueries()
            .build()
        try {
            val direct = Executor { it.run() }
            val repository = HistoryRepository(
                database,
                HistoryTasks(direct, direct) { _, error -> throw AssertionError(error) },
                now = { NOW }
            )
            val before = HistorySnapshot(listOf(complete, minimal), readings, comparisons = emptyList(), unreadable = 1)
            assertEquals(before, everythingIn(repository))

            val comparison = PriceComparison(
                "nova", NOW, ReadingSource.SCREEN, "posto",
                FuelPrices(mapOf(Fuel.ETHANOL to PricePerLiter(4_000), Fuel.REGULAR to PricePerLiter(6_000))),
                Fuel.ETHANOL
            )
            repository.saveComparison(comparison)
            assertEquals(before.copy(comparisons = listOf(comparison)), everythingIn(repository))
        } finally {
            database.close()
        }
    }

    private fun everythingIn(repository: HistoryRepository): HistorySnapshot {
        var result: HistoryResult<HistorySnapshot>? = null
        repository.loadEverything { result = it }
        return (result as HistoryResult.Success).value
    }

    /** Em SQL, como a versão 1 deixou: as entidades de hoje podem mudar, estas linhas não. */
    private fun insertVersion1Data(database: SupportSQLiteDatabase) {
        listOf(
            "'completo', 'carro', $NOW, 'ETHANOL', 4000, 200, 40000, 16000, 10000, 1, 1, 'REGULAR', 6000, 1.43",
            "'minimo', 'carro', $NOW - 1, 'ETHANOL', 4000, NULL, 40000, 16000, NULL, 0, 0, NULL, NULL, NULL",
            // De um combustível que esta versão não conhece: ilegível, mas preservado.
            "'novo', 'carro', $NOW - 2, 'HIDROGENIO', 4000, NULL, 40000, 16000, NULL, 0, 0, NULL, NULL, NULL"
        ).forEach { database.execSQL("INSERT INTO refuels ($REFUEL_COLUMNS) VALUES ($it)") }
        listOf(
            "'posto', 'ETHANOL', $EPOCH_DAY, 4000, $NOW - 1",
            "'posto', 'REGULAR', $EPOCH_DAY, 6000, $NOW"
        ).forEach { database.execSQL("INSERT INTO price_readings ($READING_COLUMNS) VALUES ($it)") }
    }

    private companion object {
        const val FILE = "teste_migracao_historico"

        /** 22/12/2025, às 8h em Brasília. */
        const val NOW = 1_766_401_200_000L
        const val EPOCH_DAY = 20_444L
        const val REFUEL_COLUMNS = "id, vehicle_id, at_millis, fuel, price_thousandths, cashback_thousandths, " +
            "milliliters, total_cents, odometer_km, full_tank, missed_previous, compared_fuel, " +
            "compared_price_thousandths, compared_relative_yield"
        const val READING_COLUMNS = "app_package, fuel, epoch_day, price_thousandths, at_millis"
    }
}
