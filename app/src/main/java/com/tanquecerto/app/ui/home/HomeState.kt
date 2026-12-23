package com.tanquecerto.app.ui.home

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.carCutoff
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.ReminderDismissal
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

    /** Com carro e sem leitura. */
    data class NoReading(val vehicle: Vehicle, val cutoff: CarCutoff) : HomeBody

    data class Comparing(
        val comparison: Comparison,
        /** Só os que servem ao motor; a leitura pode não ter nenhum. */
        val prices: FuelPrices,
        /** Como está o preço do primeiro da lista; nulo quando não cabe dizer. */
        val level: PriceAssessment?
    ) : HomeBody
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
    /** Nulo quando não há o que lembrar. */
    val reminder: GasolineNotice?,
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
    /** Os preços já lidos no app da leitura; nulo enquanto não chegam. */
    val pastPrices: List<PriceReading>?,
    /** Os do carro em uso; nulo enquanto não chegam ou sem lembrete ligado. */
    val refuels: List<Refuel>?,
    val dismissedReminder: ReminderDismissal?,
    val nowMillis: Long,
    val zone: ZoneId
)

fun homeState(input: HomeInput): HomeState {
    val reading = input.reading?.takeUnless { it.prices.isEmpty }
    val body = when {
        reading != null -> {
            val comparison = FuelComparator.compare(reading.prices, input.car)
            HomeBody.Comparing(
                comparison,
                reading.prices.acceptedBy(input.car.engineOrFlex),
                priceLevel(comparison, reading, input)
            )
        }
        input.car != null -> HomeBody.NoReading(input.car, carCutoff(input.car))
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
        reminder = if (input.car == null || input.refuels == null) {
            null
        } else {
            gasolineNotice(input.car, input.refuels, input.dismissedReminder)
        },
        widget = widget
    )
}

/** No empate não há um recomendado para avaliar, e preço digitado ou de um print não diz de que app é. */
private fun priceLevel(comparison: Comparison, reading: LastReading, input: HomeInput): PriceAssessment? {
    val best = when (comparison) {
        is Comparison.Winner -> comparison.ranking.first()
        is Comparison.SingleFuel -> comparison.ranking.first()
        is Comparison.Tie, is Comparison.Estimate, is Comparison.MissingPrice, is Comparison.MissingConsumption,
        Comparison.NoPrices -> return null
    }
    val appPackage = when (reading.source) {
        ReadingSource.SCREEN -> reading.appPackage ?: return null
        ReadingSource.TYPED, ReadingSource.SCREENSHOT -> return null
    }
    val past = input.pastPrices ?: return null
    return PriceHistory.assess(
        PriceReading(appPackage, best.fuel, best.price, reading.readAtMillis), past, input.zone
    )
}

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
