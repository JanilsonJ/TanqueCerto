package com.tanquecerto.app.launcherwidget

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.common.missingPriceTitle
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.home.dateText
import com.tanquecerto.app.ui.settings.MonitoredApps

/** As palavras do widget. Cada tamanho usa as que cabem; quem ouve recebe todas. */
internal data class LauncherWidgetText(
    val car: String?,
    /** Vem antes do [main] e em letra menor: "Etanol vale até". */
    val label: String?,
    val main: String,
    /** O preço usado na conta ou, sem resposta, o que o toque faz. */
    val support: String,
    /** O [support] que cabe numa linha com a data. */
    val datedSupport: String,
    /** Só a data, para a largura de duas células: preço antigo tem de parecer antigo. */
    val briefSupport: String,
    val origin: String?
) {
    val spoken: String
        get() = listOfNotNull(car, listOfNotNull(label, main).joinToString(" "), support, origin)
            .joinToString(". ")
}

internal fun Context.launcherWidgetText(state: LauncherWidgetState): LauncherWidgetText = when (state) {
    LauncherWidgetState.NoVehicle ->
        invitation(null, getString(R.string.launcher_widget_no_vehicle), R.string.launcher_widget_tap_to_register)
    is LauncherWidgetState.MissingConsumption ->
        invitation(state.vehicle.name, getString(missingConsumptionTitle(state.types)), R.string.launcher_widget_tap_to_fill)
    is LauncherWidgetState.MissingPrice ->
        invitation(state.vehicle.name, getString(state.type.missingPriceTitle), R.string.launcher_widget_tap_to_type)
    is LauncherWidgetState.EthanolLimit -> answer(
        car = state.vehicle.name,
        label = getString(R.string.launcher_widget_ethanol_limit),
        main = Formatters.price(state.limit),
        price = getString(
            R.string.launcher_widget_gasoline_price,
            getString(state.gasoline.fullName),
            Formatters.price(state.gasolinePrice)
        ),
        origin = state.origin
    )
    is LauncherWidgetState.RunningCost -> answer(
        car = state.vehicle.name,
        label = getString(state.ranking.singleOrNull()?.fuel?.fullName ?: state.ranking.first().fuel.type.fullName),
        main = costText(state.ranking),
        price = literText(state.ranking),
        origin = state.origin
    )
}

private fun Context.invitation(car: String?, main: String, tapHint: Int): LauncherWidgetText {
    val hint = getString(tapHint)
    return LauncherWidgetText(car, null, main, hint, hint, hint, null)
}

private fun Context.answer(
    car: String,
    label: String,
    main: String,
    price: String,
    origin: PriceOrigin
): LauncherWidgetText {
    val date = dateText(ReadingMoment.OnDate(origin.readAt.toLocalDate(), showYear = true))
    return LauncherWidgetText(
        car = car,
        label = label,
        main = main,
        support = price,
        datedSupport = getString(R.string.launcher_widget_price_on, price, date),
        briefSupport = getString(R.string.launcher_widget_price_date, date),
        origin = originText(origin, date)
    )
}

private fun Context.originText(origin: PriceOrigin, date: String): String {
    val time = clockText(origin.readAt.toLocalTime())
    return when (origin.source) {
        ReadingSource.TYPED -> getString(R.string.launcher_widget_origin_typed, date, time)
        ReadingSource.SCREENSHOT -> getString(R.string.launcher_widget_origin_screenshot, date, time)
        ReadingSource.SCREEN -> origin.appPackage?.let { MonitoredApps.label(this, it) }
            ?.let { getString(R.string.launcher_widget_origin_read_app, date, time, it) }
            ?: getString(R.string.launcher_widget_origin_read, date, time)
    }
}

/** "R$ 0,45 por km" ou, com dois preços diferentes, a faixa: informa sem apontar um vencedor. */
private fun Context.costText(ranking: List<FuelCost>): String {
    val costs = Formatters.costsPerKm(ranking.map { it.costPerKm })
    return if (costs.first() == costs.last()) {
        getString(R.string.launcher_widget_cost, costs.first())
    } else {
        getString(R.string.launcher_widget_cost_range, costs.first(), costs.last())
    }
}

private fun Context.literText(ranking: List<FuelCost>): String {
    val prices = ranking.map { it.price }
    val lowest = Formatters.price(prices.min())
    val highest = Formatters.price(prices.max())
    return if (lowest == highest) {
        getString(R.string.launcher_widget_liter, lowest)
    } else {
        getString(R.string.launcher_widget_liter_range, lowest, highest)
    }
}
