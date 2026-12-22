package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody

internal val ONIX =
    Vehicle("onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44)
internal val HB20 = Vehicle("hb20", "HB20X 1.6", EngineType.FLEX, Consumption.of(ethanol = 7.7, gasoline = 11.0))
internal val NO_ETHANOL = Vehicle("flex", "Sem etanol", EngineType.FLEX, Consumption.of(gasoline = 12.0))
internal val BIZ =
    Vehicle("biz", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0), body = VehicleBody.SCOOTER)
internal val HILUX = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0), tankLiters = 80)

internal fun price(thousandths: Int) = PricePerLiter(thousandths)

internal fun quote(regular: Int, promo: Int? = null) = PriceQuote(price(regular), promo?.let(::price))

internal fun reading(vararg quotes: Pair<Fuel, List<PriceQuote>>) = ScreenReading(mapOf(*quotes))

/** Um preço por combustível, sem promocional. `null` não põe o combustível. */
internal fun session(
    ethanol: Int? = null,
    regular: Int? = null,
    premium: Int? = null,
    diesel: Int? = null,
    dieselS10: Int? = null
) = CardSession(
    ScreenReading(
        listOfNotNull(
            ethanol?.let { Fuel.ETHANOL to listOf(quote(it)) },
            regular?.let { Fuel.REGULAR to listOf(quote(it)) },
            premium?.let { Fuel.PREMIUM to listOf(quote(it)) },
            diesel?.let { Fuel.DIESEL to listOf(quote(it)) },
            dieselS10?.let { Fuel.DIESEL_S10 to listOf(quote(it)) }
        ).toMap()
    )
)

internal fun CardSession.after(vararg events: CardEvent, engine: EngineType = EngineType.FLEX) =
    events.fold(this) { session, event -> session.reduce(event, engine) }

internal fun CardSession.state(car: Vehicle? = ONIX, tolerance: Double? = 0.15, cars: List<Vehicle> = listOfNotNull(car)) =
    widgetState(this, cars, car, tolerance)
