package com.tanquecerto.app.data.history

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Abastecimentos, leituras de preço e comparações. Mudou uma tabela: subir a versão, declarar a
 * migração e versionar o esquema novo em `app/schemas`. Sem migração o banco se recusa a abrir, em
 * vez de apagar o histórico.
 */
@Database(
    entities = [
        RefuelEntity::class,
        PriceReadingEntity::class,
        ComparisonEntity::class,
        ComparisonPriceEntity::class
    ],
    version = 2,
    autoMigrations = [
        // Só cria as duas tabelas das comparações; o Room a escreve a partir dos dois esquemas.
        AutoMigration(from = 1, to = 2)
    ]
)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun refuels(): RefuelDao

    abstract fun priceReadings(): PriceReadingDao

    abstract fun comparisons(): ComparisonDao

    companion object {
        private const val FILE = "tanquecerto_history"

        /** Não toca no disco: o arquivo só é aberto na primeira consulta. */
        fun open(context: Context): HistoryDatabase =
            Room.databaseBuilder(context.applicationContext, HistoryDatabase::class.java, FILE).build()
    }
}
