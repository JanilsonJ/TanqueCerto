package com.tanquecerto.app.data.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Abastecimentos e leituras de preço. Mudou uma tabela: subir a versão, escrever a migração e
 * versionar o esquema novo em `app/schemas`. Sem migração o banco se recusa a abrir, em vez de
 * apagar o histórico.
 */
@Database(entities = [RefuelEntity::class, PriceReadingEntity::class], version = 1)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun refuels(): RefuelDao

    abstract fun priceReadings(): PriceReadingDao

    companion object {
        private const val FILE = "tanquecerto_history"

        /** Não toca no disco: o arquivo só é aberto na primeira consulta. */
        fun open(context: Context): HistoryDatabase =
            Room.databaseBuilder(context.applicationContext, HistoryDatabase::class.java, FILE).build()
    }
}
