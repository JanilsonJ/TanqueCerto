package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceLevel
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.noon
import com.tanquecerto.app.domain.history.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Esse preço está bom?" no cartão. */
class PriceLevelTest {
    private fun past(fuel: Fuel, vararg prices: Int) = prices.mapIndexed { index, value ->
        PriceReading("posto", fuel, price(value), noon("2026-12-0${index + 1}"))
    }

    private val history = past(Fuel.ETHANOL, 4_400, 4_400, 4_500, 4_600, 4_600) +
        past(Fuel.REGULAR, 6_000, 6_000, 6_000, 6_000, 6_000)

    private fun CardSession.stateWith(history: List<PriceReading>, car: Vehicle = ONIX) = widgetState(
        this, listOf(car), car, premiumWarningTolerance = null, ReadingRecord("posto", noon("2026-12-20"), history, zone)
    )

    @Test
    fun saysItOfTheWinner() {
        val winner = session(ethanol = 4_090, regular = 6_190).stateWith(history) as WidgetState.Winner

        assertEquals(PriceAssessment.Known(PriceLevel.BELOW, price(4_500), 5), winner.level)
    }

    @Test
    fun saysItOfTheFirstWhenTheEngineHasOneType() {
        val single = session(regular = 6_190).stateWith(history, BIZ) as WidgetState.SingleFuel

        assertEquals(PriceAssessment.Known(PriceLevel.ABOVE, price(6_000), 5), single.level)
    }

    @Test
    fun saysNothingWithoutEnoughReadings() {
        val session = session(ethanol = 4_090, regular = 6_190)

        assertNull((session.stateWith(history.drop(1)) as WidgetState.Winner).level)
        assertNull((session.state() as WidgetState.Winner).level)
    }

    @Test
    fun aTypedPriceIsNotJudged() {
        val typed = session(ethanol = 4_290, regular = 6_190).after(
            CardEvent.CorrectionStarted(), CardEvent.FieldChanged(Fuel.ETHANOL, "4,09"), CardEvent.PricesSubmitted
        )

        assertNull((typed.stateWith(history) as WidgetState.Winner).level)
    }
}
