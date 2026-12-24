package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Um preço lido da tela de um app. O app não identifica o posto: a média é por app. */
data class PriceReading(
    val appPackage: String,
    val fuel: Fuel,
    val price: PricePerLiter,
    val atMillis: Long
) {
    init {
        require(appPackage.isNotBlank()) { "Leitura sem app" }
        require(price.thousandths > 0) { "Preço precisa ser positivo" }
        require(atMillis > 0) { "Leitura sem data" }
    }

    fun day(zone: ZoneId): LocalDate = localDay(atMillis, zone)
}

internal fun localDay(atMillis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(atMillis).atZone(zone).toLocalDate()

enum class PriceLevel { BELOW, AVERAGE, ABOVE }

/** "Esse preço está bom?" [readings] nunca conta a leitura avaliada. */
sealed interface PriceAssessment {
    val readings: Int

    data class Known(val level: PriceLevel, val average: PricePerLiter, override val readings: Int) : PriceAssessment

    data class NotEnoughData(override val readings: Int, val days: Int) : PriceAssessment
}

object PriceHistory {
    /** Até onde as leituras entram na média. */
    val WINDOW: Duration = Duration.ofDays(90)

    /** Leituras e comparações mais antigas que isto são apagadas. */
    val RETENTION: Duration = Duration.ofDays(180)

    /** Quanto a data de um preço pode passar de agora: cobre um acerto de relógio ou de fuso. */
    val FUTURE_TOLERANCE: Duration = Duration.ofDays(1)
    const val MIN_READINGS = 5
    const val MIN_DAYS = 3

    /**
     * A última data em que se acredita. Além dela, o relógio estava adiantado ou o arquivo foi editado:
     * o preço nunca venceria e ficaria como o último.
     */
    fun latestCredible(nowMillis: Long): Long = nowMillis + FUTURE_TOLERANCE.toMillis()

    /**
     * Compara [current] com as leituras anteriores do mesmo app e combustível em [history], que
     * pode já trazer a própria leitura. O mesmo preço no mesmo dia conta uma vez, e o de hoje igual
     * ao atual é o atual: ficam os dois fora da média.
     */
    fun assess(current: PriceReading, history: List<PriceReading>, zone: ZoneId): PriceAssessment {
        val since = current.atMillis - WINDOW.toMillis()
        val currentKey = current.day(zone) to current.price
        val previous = history
            .filter { it.appPackage == current.appPackage && it.fuel == current.fuel }
            .filter { it.atMillis >= since && it.atMillis < current.atMillis }
            .map { it.day(zone) to it.price }
            .distinct()
            .filter { it != currentKey }
        val days = previous.distinctBy { (day, _) -> day }.size
        if (previous.size < MIN_READINGS || days < MIN_DAYS) {
            return PriceAssessment.NotEnoughData(previous.size, days)
        }
        val average = ExactAverage(previous.map { (_, price) -> price })
        return PriceAssessment.Known(average.levelOf(current.price), average.rounded, previous.size)
    }
}
