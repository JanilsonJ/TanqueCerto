package com.tanquecerto.app.ui.screenshot

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.overlay.CardEvent
import com.tanquecerto.app.overlay.RememberedPrices
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotCheckTest {
    private val nothing = ScreenReading(emptyMap())

    private fun price(thousandths: Int) = PriceQuote(PricePerLiter(thousandths))

    private fun reading(vararg quotes: Pair<Fuel, List<PriceQuote>>) = ScreenReading(quotes.toMap())

    private fun prices(vararg prices: Pair<Fuel, Int>) =
        FuelPrices(prices.associate { it.first to PricePerLiter(it.second) })

    private val both = reading(Fuel.ETHANOL to listOf(price(4090)), Fuel.REGULAR to listOf(price(5990)))
    private val twoStations =
        reading(Fuel.ETHANOL to listOf(price(4090), price(4190)), Fuel.REGULAR to listOf(price(5990)))

    private val ScreenshotCheck.checking get() = state as ScreenshotState.Checking

    @Test
    fun nothingIsApprovedBeforeTheCheck() {
        val check = ScreenshotCheck(both, EngineType.FLEX)

        assertNull(check.approved)
        assertEquals(mapOf(Fuel.ETHANOL to "4,09", Fuel.REGULAR to "5,99"), check.checking.form.texts)
        assertEquals(Finding.PRICES, check.checking.finding)
    }

    @Test
    fun pricesConfirmedAsReadComeFromTheScreenshot() {
        val check = ScreenshotCheck(both, EngineType.FLEX).reduce(CardEvent.PricesSubmitted)

        assertEquals(
            RememberedPrices(prices(Fuel.ETHANOL to 4090, Fuel.REGULAR to 5990), ReadingSource.SCREENSHOT),
            check.approved
        )
    }

    @Test
    fun correctedPriceIsTyped() {
        val check = ScreenshotCheck(both, EngineType.FLEX)
            .reduce(CardEvent.FieldChanged(Fuel.ETHANOL, "4,19"))
            .reduce(CardEvent.PricesSubmitted)

        assertEquals(
            RememberedPrices(prices(Fuel.ETHANOL to 4190, Fuel.REGULAR to 5990), ReadingSource.TYPED),
            check.approved
        )
    }

    @Test
    fun wrongPriceIsRefusedAndMarked() {
        val check = ScreenshotCheck(both, EngineType.FLEX)
            .reduce(CardEvent.FieldChanged(Fuel.ETHANOL, "40,9"))
            .reduce(CardEvent.PricesSubmitted)

        assertNull(check.approved)
        assertEquals(setOf(Fuel.ETHANOL), check.checking.form.invalid)
    }

    @Test
    fun severalStationsAskFirstAndTheChoiceStillGoesThroughTheCheck() {
        val asking = ScreenshotCheck(twoStations, EngineType.FLEX)

        val choices = (asking.state as ScreenshotState.SeveralPrices).choices
        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR), choices.map { it.fuel })
        assertNull(asking.approved)

        val chosen = asking.reduce(CardEvent.PriceOptionChosen(Fuel.ETHANOL, 1))
            .reduce(CardEvent.PriceOptionsConfirmed)
        assertNull(chosen.approved)
        assertEquals("4,19", chosen.checking.form.text(Fuel.ETHANOL))
        assertEquals(
            prices(Fuel.ETHANOL to 4190, Fuel.REGULAR to 5990),
            chosen.reduce(CardEvent.PricesSubmitted).approved?.prices
        )
    }

    @Test
    fun screenshotWithoutPricesOffersTheFieldsButNotAnEmptyComparison() {
        val refused = ScreenshotCheck(nothing, EngineType.FLEX).reduce(CardEvent.PricesSubmitted)

        assertEquals(Finding.NOTHING, refused.checking.finding)
        assertTrue(refused.checking.missingPrice)
        assertNull(refused.approved)

        val typing = refused.reduce(CardEvent.FieldChanged(Fuel.REGULAR, "5,99"))
        assertEquals(false, typing.checking.missingPrice)
        assertEquals(
            RememberedPrices(prices(Fuel.REGULAR to 5990), ReadingSource.TYPED),
            typing.reduce(CardEvent.PricesSubmitted).approved
        )
    }

    @Test
    fun pricesOfOtherEnginesAreExplainedAndNeverKeptUnseen() {
        val check = ScreenshotCheck(reading(Fuel.DIESEL to listOf(price(6190))), EngineType.FLEX)

        assertEquals(Finding.OTHER_FUELS, check.checking.finding)
        assertEquals(EngineType.FLEX.fuels, check.checking.fuels)
        assertEquals(
            prices(Fuel.ETHANOL to 3990),
            check.reduce(CardEvent.FieldChanged(Fuel.ETHANOL, "3,99")).reduce(CardEvent.PricesSubmitted).approved?.prices
        )
    }

    @Test
    fun promotionalPriceIsAnnounced() {
        val promo = PriceQuote(PricePerLiter(4290), PricePerLiter(4090))
        val check = ScreenshotCheck(reading(Fuel.ETHANOL to listOf(promo)), EngineType.FLEX)

        assertEquals(Finding.PROMO_PRICES, check.checking.finding)
        assertEquals("4,09", check.checking.form.text(Fuel.ETHANOL))
    }

    @Test
    fun checkSurvivesTheEndOfTheProcess() {
        val check = ScreenshotCheck(twoStations, EngineType.FLEX)
            .reduce(CardEvent.PriceOptionChosen(Fuel.ETHANOL, 1))
            .reduce(CardEvent.PriceOptionsConfirmed)
            .reduce(CardEvent.FieldChanged(Fuel.REGULAR, "6,0"))

        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(check) }.toByteArray()
        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).readObject() as ScreenshotCheck

        assertEquals(check.state, restored.state)
    }
}
