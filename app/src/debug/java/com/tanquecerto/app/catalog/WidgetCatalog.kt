package com.tanquecerto.app.catalog

import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.overlay.CardEvent
import com.tanquecerto.app.overlay.CardSession
import com.tanquecerto.app.overlay.FuelWidgetView
import com.tanquecerto.app.overlay.widgetState
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.expenses.RefuelPrefill

internal val catalogCars = listOf(
    Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44),
    Vehicle("hb20", "HB20X 1.6", EngineType.FLEX, Consumption.of(ethanol = 7.7, gasoline = 11.0))
)

internal val gasolineOnly =
    Vehicle("biz", "Biz 125", EngineType.GASOLINE, Consumption.of(gasoline = 50.0), body = VehicleBody.SCOOTER)
internal val diesel = Vehicle(
    "hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.2), tankLiters = 80, body = VehicleBody.PICKUP
)

private fun quote(regular: Int, promo: Int? = null) =
    PriceQuote(PricePerLiter(regular), promo?.let(::PricePerLiter))

private fun prices(ethanol: PriceQuote?, regular: PriceQuote?, premium: PriceQuote? = null) = ScreenReading(
    listOfNotNull(
        ethanol?.let { Fuel.ETHANOL to listOf(it) },
        regular?.let { Fuel.REGULAR to listOf(it) },
        premium?.let { Fuel.PREMIUM to listOf(it) }
    ).toMap()
)

/** Um cartão do widget por situação, todos funcionando: tocar muda o próprio exemplo. */
internal fun addWidgetSamples(container: ViewGroup) {
    val samples = listOf(
        prices(quote(4_090), quote(6_190), quote(6_390)) to catalogCars,
        prices(quote(3_970, 3_670), quote(6_570, 5_770)) to catalogCars,
        prices(quote(4_300), quote(6_190)) to catalogCars.take(1),
        ScreenReading(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)),
                Fuel.REGULAR to listOf(quote(6_190), quote(5_990))
            )
        ) to catalogCars,
        prices(quote(4_090), null) to catalogCars,
        prices(quote(4_090), quote(6_190)) to emptyList<Vehicle>(),
        prices(null, null) to catalogCars,
        null to catalogCars,
        prices(quote(4_090), quote(6_190), quote(6_290)) to listOf(gasolineOnly, diesel),
        prices(quote(4_090), quote(6_190)) to listOf(diesel, gasolineOnly),
        ScreenReading(
            mapOf(Fuel.DIESEL to listOf(quote(5_990)), Fuel.DIESEL_S10 to listOf(quote(6_190)))
        ) to listOf(diesel)
    )
    samples.forEach { (reading, cars) -> addSample(container, reading, cars) }
}

private fun addSample(container: ViewGroup, reading: ScreenReading?, cars: List<Vehicle>) {
    val view = FuelWidgetView(container.context)
    var session = CardSession(reading)
    var carInUse = cars.firstOrNull()

    fun draw() = view.render(widgetState(session, cars, carInUse, FuelRules.DEFAULT_PREMIUM_TOLERANCE))

    fun tell(action: Int) {
        AppSnackbar.show(container.rootView, container.context.getString(action))
    }

    view.listener = object : FuelWidgetView.Listener {
        override fun onEvent(event: CardEvent) {
            session = session.reduce(event, carInUse.engineOrFlex)
            draw()
        }

        override fun onReadAgain() {
            session = CardSession(reading)
            draw()
        }

        override fun onClose() = tell(R.string.catalog_widget_close)

        override fun onCarChosen(vehicleId: String) {
            carInUse = cars.first { it.id == vehicleId }
        }

        override fun onRegisterCar() = tell(R.string.catalog_widget_register)

        override fun onEditCar(vehicleId: String) = tell(R.string.catalog_widget_edit)

        override fun onRefuel(prefill: RefuelPrefill) = tell(R.string.catalog_widget_refuel)

        override fun onTouchChanged(touching: Boolean) = Unit
    }
    draw()
    val params = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    params.topMargin = container.resources.getDimensionPixelSize(R.dimen.block_spacing)
    container.addView(view, params)
}
