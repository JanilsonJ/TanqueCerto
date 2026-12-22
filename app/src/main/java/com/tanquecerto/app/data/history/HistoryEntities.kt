package com.tanquecerto.app.data.history

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * As linhas do banco. Enum vai pelo nome, em texto: um valor que esta versão não conhece precisa
 * ser lido para poder ser ignorado sem ser apagado.
 */
@Entity(
    tableName = "refuels",
    indices = [Index("vehicle_id", "at_millis"), Index("at_millis")]
)
data class RefuelEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "at_millis") val atMillis: Long,
    val fuel: String,
    @ColumnInfo(name = "price_thousandths") val priceThousandths: Int,
    @ColumnInfo(name = "cashback_thousandths") val cashbackThousandths: Int?,
    val milliliters: Long,
    @ColumnInfo(name = "total_cents") val totalCents: Long,
    @ColumnInfo(name = "odometer_km") val odometerKm: Int?,
    @ColumnInfo(name = "full_tank") val fullTank: Boolean,
    @ColumnInfo(name = "missed_previous") val missedPrevious: Boolean,
    /** Este e os dois seguintes vêm juntos ou são todos nulos. */
    @ColumnInfo(name = "compared_fuel") val comparedFuel: String?,
    @ColumnInfo(name = "compared_price_thousandths") val comparedPriceThousandths: Int?,
    @ColumnInfo(name = "compared_relative_yield") val comparedRelativeYield: Double?
)

/**
 * A chave é a própria regra de repetição: o mesmo preço do mesmo combustível, no mesmo app e dia,
 * é uma linha só. Ela também serve de índice para a consulta por app.
 */
@Entity(tableName = "price_readings", primaryKeys = ["app_package", "fuel", "epoch_day", "price_thousandths"])
data class PriceReadingEntity(
    @ColumnInfo(name = "app_package") val appPackage: String,
    val fuel: String,
    /** O dia no fuso do aparelho quando a leitura foi feita. */
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "price_thousandths") val priceThousandths: Int,
    @ColumnInfo(name = "at_millis") val atMillis: Long
)
