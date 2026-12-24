package com.tanquecerto.app.ui.home

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.carCutoff
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.ReminderDismissal

/** O miolo da tela. Nenhum preço entra aqui: eles só aparecem em Resultado. */
sealed interface HomeBody {
    /** Sem veículo. O histórico só é oferecido a quem já comparou ou tem preço guardado. */
    data class FirstUse(val offersHistory: Boolean) : HomeBody

    data class WithCar(
        val vehicle: Vehicle,
        val cutoff: CarCutoff,
        /** Falso quando o motor usa um tipo só: aí não há melhor opção, há um custo. */
        val comparesTypes: Boolean,
        /** Nulo quando não há o que lembrar. */
        val reminder: GasolineNotice?
    ) : HomeBody
}

sealed interface WidgetCard {
    /** [appNames] é nulo enquanto os nomes são carregados. */
    data class On(val appNames: List<String>?) : WidgetCard

    data object Off : WidgetCard

    /** Esta versão não tem o serviço: em vez de ligar, a linha explica. */
    data object Blocked : WidgetCard

    /** Com o serviço parado, o aviso do alto faz o papel. */
    data object Hidden : WidgetCard
}

data class HomeState(val stalled: Boolean, val body: HomeBody, val widget: WidgetCard)

/** Tudo que o Início mostra, já lido do aparelho. */
data class HomeInput(
    val car: Vehicle?,
    val hasReading: Boolean,
    /** Se há preço no histórico, que um backup restaurado traz sem a última leitura. */
    val hasStoredPrices: Boolean,
    val widget: WidgetStatus,
    val widgetAppNames: List<String>?,
    /** Os do carro em uso; nulo enquanto não chegam ou sem lembrete ligado. */
    val refuels: List<Refuel>?,
    val dismissedReminder: ReminderDismissal?
)

fun homeState(input: HomeInput) = HomeState(
    stalled = input.widget == WidgetStatus.STALLED,
    body = if (input.car == null) {
        HomeBody.FirstUse(offersHistory = input.hasReading || input.hasStoredPrices)
    } else {
        HomeBody.WithCar(
            vehicle = input.car,
            cutoff = carCutoff(input.car),
            comparesTypes = input.car.engine.fuelTypes.size > 1,
            reminder = input.refuels?.let { gasolineNotice(input.car, it, input.dismissedReminder) }
        )
    },
    widget = when (input.widget) {
        WidgetStatus.ON -> WidgetCard.On(input.widgetAppNames)
        WidgetStatus.OFF -> WidgetCard.Off
        WidgetStatus.STALLED -> WidgetCard.Hidden
        WidgetStatus.BLOCKED -> WidgetCard.Blocked
    }
)
