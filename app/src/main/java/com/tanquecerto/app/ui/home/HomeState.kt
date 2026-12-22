package com.tanquecerto.app.ui.home

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Quando os preços foram obtidos, em relação a hoje. */
sealed interface ReadingMoment {
    data class Today(val time: LocalTime) : ReadingMoment

    data class Yesterday(val time: LocalTime) : ReadingMoment

    /** [showYear] só quando é de outro ano: "em 20/12" não pode parecer recente. */
    data class OnDate(val date: LocalDate, val showYear: Boolean) : ReadingMoment
}

data class ReadingOrigin(val source: ReadingSource, val moment: ReadingMoment, val appName: String?)

/** O miolo da tela, entre o seletor de carro e a origem dos preços. */
sealed interface HomeBody {
    /** Sem carro e sem leitura. */
    data class FirstUse(val widgetOn: Boolean) : HomeBody

    /** Com carro e sem leitura. Sem os dois consumos não há corte: [missing] diz qual falta. */
    data class NoReading(val vehicle: Vehicle, val cutoff: Double?, val missing: FuelType?) : HomeBody

    data class Comparing(val comparison: Comparison, val prices: FuelPrices) : HomeBody
}

sealed interface WidgetCard {
    /** [appNames] é nulo enquanto os nomes são carregados. */
    data class On(val appNames: List<String>?) : WidgetCard

    data object Off : WidgetCard

    /** No primeiro uso o passo 2 faz o papel; com o serviço parado, o aviso. */
    data object Hidden : WidgetCard
}

data class HomeState(
    val stalled: Boolean,
    val car: Vehicle?,
    val body: HomeBody,
    val origin: ReadingOrigin?,
    val widget: WidgetCard
)

/** Tudo que o Início mostra, já lido do aparelho. */
data class HomeInput(
    val car: Vehicle?,
    val reading: LastReading?,
    val widget: WidgetStatus,
    val widgetAppNames: List<String>?,
    /** Nome do app de onde veio a leitura; nulo se digitada, desinstalado ou ainda carregando. */
    val readingAppName: String?,
    val nowMillis: Long,
    val zone: ZoneId
)

fun homeState(input: HomeInput): HomeState {
    val reading = input.reading?.takeUnless { it.prices.isEmpty }
    val body = when {
        reading != null -> HomeBody.Comparing(FuelComparator.compare(reading.prices, input.car), reading.prices)
        input.car != null -> noReading(input.car)
        else -> HomeBody.FirstUse(widgetOn = input.widget == WidgetStatus.ON)
    }
    val widget = when {
        body is HomeBody.FirstUse -> WidgetCard.Hidden
        input.widget == WidgetStatus.ON -> WidgetCard.On(input.widgetAppNames)
        input.widget == WidgetStatus.OFF -> WidgetCard.Off
        else -> WidgetCard.Hidden
    }
    return HomeState(
        stalled = input.widget == WidgetStatus.STALLED,
        car = input.car,
        body = body,
        origin = reading?.let {
            ReadingOrigin(
                source = it.source,
                moment = readingMoment(it.readAtMillis, input.nowMillis, input.zone),
                appName = input.readingAppName.takeIf { _ -> it.source == ReadingSource.SCREEN }
            )
        },
        widget = widget
    )
}

private fun noReading(car: Vehicle): HomeBody.NoReading = HomeBody.NoReading(
    vehicle = car,
    cutoff = FuelComparator.ethanolCutoff(car),
    missing = car.engine.fuelTypes.firstOrNull { car.kmPerLiter(it) == null }
)

fun readingMoment(readAtMillis: Long, nowMillis: Long, zone: ZoneId): ReadingMoment {
    val read = Instant.ofEpochMilli(readAtMillis).atZone(zone)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when (read.toLocalDate()) {
        today -> ReadingMoment.Today(read.toLocalTime())
        today.minusDays(1) -> ReadingMoment.Yesterday(read.toLocalTime())
        else -> ReadingMoment.OnDate(read.toLocalDate(), showYear = read.year != today.year)
    }
}

/** "8h42". */
fun clockText(time: LocalTime): String = "${time.hour}h${time.minute.toString().padStart(2, '0')}"

/** "20/12", ou "20/12/2025" quando é de outro ano. */
fun dateText(moment: ReadingMoment.OnDate): String {
    val day = moment.date.dayOfMonth.toString().padStart(2, '0')
    val month = moment.date.monthValue.toString().padStart(2, '0')
    return if (moment.showYear) "$day/$month/${moment.date.year}" else "$day/$month"
}
