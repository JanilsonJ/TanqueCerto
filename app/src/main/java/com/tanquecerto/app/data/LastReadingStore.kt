package com.tanquecerto.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter

/** De onde vieram os preços. O nome é gravado: não pode mudar. */
enum class ReadingSource { SCREEN, TYPED, SCREENSHOT }

/** A última comparação feita. Só preços e procedência: nunca o texto da tela. */
data class LastReading(
    val prices: FuelPrices,
    val readAtMillis: Long,
    val appPackage: String?,
    val source: ReadingSource
)

/**
 * Fica em arquivo próprio porque é dado, não ajuste: o serviço grava a cada leitura sem acordar
 * quem observa os ajustes. Um único valor mantém preços e horário sempre coerentes.
 */
class LastReadingStore(
    private val preferences: SharedPreferences,
    private val logFailure: (String) -> Unit = { Log.w(LOG_TAG, it) }
) {
    private val observers = PreferenceObservers(preferences, setOf(KEY_LAST_READING))

    fun get(): LastReading? {
        val stored = preferences.getString(KEY_LAST_READING, null) ?: return null
        val reading = decode(stored)
        if (reading == null) logFailure("Última leitura corrompida; ignorada")
        return reading
    }

    /** Leitura sem preço nenhum não substitui a anterior. */
    fun save(reading: LastReading) {
        if (reading.prices.isEmpty) return
        preferences.edit().putString(KEY_LAST_READING, encode(reading)).apply()
    }

    /** O ouvinte roda na thread principal. */
    fun observe(listener: () -> Unit): Subscription = observers.add(listener)

    private fun encode(reading: LastReading): String = listOf(
        reading.source.name,
        reading.readAtMillis.toString(),
        reading.appPackage.orEmpty(),
        reading.prices.byFuel.entries.joinToString(PRICE_SEPARATOR) { (fuel, price) ->
            "${fuel.name}$VALUE_SEPARATOR${price.thousandths}"
        }
    ).joinToString(FIELD_SEPARATOR)

    private fun decode(stored: String): LastReading? {
        val fields = stored.split(FIELD_SEPARATOR)
        if (fields.size != FIELD_COUNT) return null
        val (sourceName, time, appPackage, priceList) = fields
        val source = ReadingSource.entries.firstOrNull { it.name == sourceName } ?: return null
        val readAtMillis = time.toLongOrNull() ?: return null
        val prices = priceList.split(PRICE_SEPARATOR).map { entry -> decodePrice(entry) ?: return null }
        return LastReading(FuelPrices(prices.toMap()), readAtMillis, appPackage.ifEmpty { null }, source)
    }

    private fun decodePrice(entry: String): Pair<Fuel, PricePerLiter>? {
        val fuel = Fuel.entries.firstOrNull { it.name == entry.substringBefore(VALUE_SEPARATOR) } ?: return null
        val thousandths = entry.substringAfter(VALUE_SEPARATOR, "").toIntOrNull()?.takeIf { it > 0 } ?: return null
        return fuel to PricePerLiter(thousandths)
    }

    companion object {
        private const val PREFERENCES = "tanquecerto_last_reading"
        private const val KEY_LAST_READING = "last_reading"
        private const val FIELD_SEPARATOR = "|"
        private const val PRICE_SEPARATOR = ","
        private const val VALUE_SEPARATOR = "="
        private const val FIELD_COUNT = 4
        private const val LOG_TAG = "TanqueCerto"

        fun from(context: Context) = LastReadingStore(
            context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        )
    }
}
