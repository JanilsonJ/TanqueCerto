package com.tanquecerto.app.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert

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

    /** O que já existe fica como está, e no lugar dele a resposta traz [NOT_INSERTED]. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addMissing(refuels: List<RefuelEntity>): List<Long>

    @Query("DELETE FROM refuels WHERE id = :id")
    fun delete(id: String)

    @Query("DELETE FROM refuels WHERE vehicle_id = :vehicleId")
    fun deleteOfVehicle(vehicleId: String)

    @Query("DELETE FROM refuels")
    fun deleteAll()

    companion object {
        /** O número de linha que o SQLite informa quando a inclusão foi ignorada. */
        const val NOT_INSERTED = -1L
    }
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

    /** A repetição do dia é descartada pela chave da tabela: fica a primeira leitura. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addMissing(readings: List<PriceReadingEntity>)

    @Query("DELETE FROM price_readings WHERE at_millis < :millis")
    fun deleteBefore(millis: Long)

    @Query("DELETE FROM price_readings")
    fun deleteAll()
}
