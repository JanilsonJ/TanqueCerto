package com.tanquecerto.app.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** O número de linha que o SQLite informa quando a inclusão foi ignorada. */
private const val NOT_INSERTED = -1L

/** Só os que entraram, sendo [rows] a resposta da inclusão desta lista. */
internal fun <T> List<T>.insertedIn(rows: List<Long>): List<T> =
    zip(rows).filter { (_, row) -> row != NOT_INSERTED }.map { (item, _) -> item }

/** As listas vêm do mais novo ao mais antigo, na ordem inversa de `Refuel.chronological`. */
@Dao
interface RefuelDao {
    @Query("SELECT * FROM refuels WHERE id = :id")
    fun find(id: String): RefuelEntity?

    @Query("SELECT * FROM refuels ORDER BY at_millis DESC, odometer_km DESC, id DESC")
    fun all(): List<RefuelEntity>

    @Query("SELECT * FROM refuels WHERE vehicle_id = :vehicleId ORDER BY at_millis DESC, odometer_km DESC, id DESC")
    fun ofVehicle(vehicleId: String): List<RefuelEntity>

    @Query("SELECT COUNT(*) FROM refuels WHERE vehicle_id = :vehicleId")
    fun countOfVehicle(vehicleId: String): Int

    @Upsert
    fun save(refuel: RefuelEntity)

    /** O que já existe fica como está. A resposta é lida com [insertedIn]. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addMissing(refuels: List<RefuelEntity>): List<Long>

    @Query("DELETE FROM refuels WHERE id = :id")
    fun delete(id: String)

    @Query("DELETE FROM refuels WHERE vehicle_id = :vehicleId")
    fun deleteOfVehicle(vehicleId: String)

    @Query("DELETE FROM refuels")
    fun deleteAll()
}

@Dao
interface PriceReadingDao {
    @Query("SELECT * FROM price_readings ORDER BY at_millis, app_package, fuel, price_thousandths")
    fun all(): List<PriceReadingEntity>

    @Query(
        "SELECT * FROM price_readings WHERE app_package = :appPackage " +
            "ORDER BY at_millis, fuel, price_thousandths"
    )
    fun ofApp(appPackage: String): List<PriceReadingEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM price_readings)")
    fun hasAny(): Boolean

    /** A repetição do dia é descartada pela chave da tabela: fica a primeira leitura. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addMissing(readings: List<PriceReadingEntity>)

    @Query("DELETE FROM price_readings WHERE at_millis < :millis")
    fun deleteBefore(millis: Long)

    @Query("DELETE FROM price_readings")
    fun deleteAll()
}

/** As listas vêm da mais nova à mais antiga, na ordem inversa de `PriceComparison.chronological`. */
@Dao
interface ComparisonDao {
    @Transaction
    @Query("SELECT * FROM comparisons ORDER BY at_millis DESC, id DESC")
    fun all(): List<ComparisonWithPrices>

    /** A mais recente até [untilMillis], inclusive. */
    @Transaction
    @Query("SELECT * FROM comparisons WHERE at_millis <= :untilMillis ORDER BY at_millis DESC, id DESC LIMIT 1")
    fun latest(untilMillis: Long): ComparisonWithPrices?

    @Transaction
    @Query("SELECT * FROM comparisons WHERE at_millis = :atMillis ORDER BY id DESC")
    fun at(atMillis: Long): List<ComparisonWithPrices>

    @Query("SELECT EXISTS(SELECT 1 FROM comparisons)")
    fun hasAny(): Boolean

    /** Inclui ou atualiza, pelo id. Os preços passam a ser só os de agora. */
    @Transaction
    fun save(item: ComparisonWithPrices) {
        upsert(item.comparison)
        deletePricesOf(item.comparison.id)
        insertPrices(item.prices)
    }

    /** O que já existe fica como está, com os preços que tinha. A resposta é lida com [insertedIn]. */
    @Transaction
    fun addMissing(items: List<ComparisonWithPrices>): List<Long> {
        val rows = insertMissing(items.map { it.comparison })
        insertPrices(items.insertedIn(rows).flatMap { it.prices })
        return rows
    }

    @Upsert
    fun upsert(comparison: ComparisonEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertMissing(comparisons: List<ComparisonEntity>): List<Long>

    @Insert
    fun insertPrices(prices: List<ComparisonPriceEntity>)

    @Query("DELETE FROM comparison_prices WHERE comparison_id = :comparisonId")
    fun deletePricesOf(comparisonId: String)

    /** Os preços vão junto, em cascata. */
    @Query("DELETE FROM comparisons WHERE id = :id")
    fun delete(id: String)

    @Query("DELETE FROM comparisons WHERE at_millis < :millis")
    fun deleteBefore(millis: Long)

    @Query("DELETE FROM comparisons")
    fun deleteAll()
}
