package com.tanquecerto.app.overlay

import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardSessionTest {

    private val read = session(ethanol = 4_090, regular = 6_190)

    private fun typed(fuel: Fuel, text: String) = CardEvent.FieldChanged(fuel, text)

    private fun prices(vararg values: Pair<Fuel, Int>) =
        FuelPrices(values.associate { it.first to price(it.second) })

    @Test
    fun correctionOpensWithTheCurrentPricesAndFocusOnTheTouchedOne() {
        val form = read.after(CardEvent.CorrectionStarted(Fuel.REGULAR)).correction!!
        assertEquals(mapOf(Fuel.ETHANOL to "4,09", Fuel.REGULAR to "6,19"), form.texts)
        assertEquals(Fuel.REGULAR, form.focus)
    }

    @Test
    fun appliedCorrectionReplacesTheReading() {
        val corrected = read.after(
            CardEvent.CorrectionStarted(),
            typed(Fuel.ETHANOL, "4.199"),
            typed(Fuel.PREMIUM, "6,39"),
            CardEvent.PricesSubmitted
        )
        assertNull(corrected.correction)
        assertEquals(prices(Fuel.ETHANOL to 4_199, Fuel.REGULAR to 6_190, Fuel.PREMIUM to 6_390), corrected.prices)
        assertEquals(ReadingSource.TYPED, corrected.pricesToRemember?.source)
    }

    @Test
    fun emptyFieldRemovesTheFuel() {
        val corrected = read.after(
            CardEvent.CorrectionStarted(), typed(Fuel.REGULAR, ""), CardEvent.PricesSubmitted
        )
        assertEquals(prices(Fuel.ETHANOL to 4_090), corrected.prices)
        assertTrue(corrected.state() is WidgetState.MissingPrice)
    }

    @Test
    fun comparingWithoutChangesKeepsTheReading() {
        val same = read.after(CardEvent.CorrectionStarted(), CardEvent.PricesSubmitted)
        assertEquals(read, same)
        assertEquals(ReadingSource.SCREEN, same.pricesToRemember?.source)
    }

    @Test
    fun backClosesTheCorrectionWithoutApplying() {
        val closed = read.after(CardEvent.CorrectionStarted(), typed(Fuel.ETHANOL, "3,00"), CardEvent.Back)
        assertEquals(read, closed)
    }

    @Test
    fun invalidPriceStaysInTheFormUntilFixed() {
        val refused = read.after(
            CardEvent.CorrectionStarted(), typed(Fuel.REGULAR, "99"), CardEvent.PricesSubmitted
        )
        val form = refused.correction!!
        assertEquals(setOf(Fuel.REGULAR), form.invalid)
        assertEquals(Fuel.REGULAR, form.focus)
        assertEquals(1, form.attempt)
        assertEquals(read.prices, refused.prices)
        assertEquals(2, refused.after(CardEvent.PricesSubmitted).correction!!.attempt)

        assertEquals(emptySet<Fuel>(), refused.after(typed(Fuel.REGULAR, "6,49")).correction!!.invalid)
        assertEquals(emptySet<Fuel>(), refused.after(typed(Fuel.REGULAR, "")).correction!!.invalid)
    }

    @Test
    fun errorAppearsOnLeavingTheFieldAndNotWhileTyping() {
        val typing = read.after(CardEvent.CorrectionStarted(), typed(Fuel.ETHANOL, "4"), typed(Fuel.ETHANOL, "0,5"))
        assertEquals(emptySet<Fuel>(), typing.correction!!.invalid)
        assertEquals(setOf(Fuel.ETHANOL), typing.after(CardEvent.FieldLeft(Fuel.ETHANOL)).correction!!.invalid)
        assertEquals(Fuel.PREMIUM, typing.after(CardEvent.FieldFocused(Fuel.PREMIUM)).correction!!.focus)
    }

    @Test
    fun typingFromNoPricesComparesTheTypedOnes() {
        val typedSession = CardSession(reading = null).after(
            CardEvent.CorrectionStarted(),
            typed(Fuel.ETHANOL, "4,09"),
            typed(Fuel.REGULAR, "6,19"),
            CardEvent.PricesSubmitted
        )
        assertTrue(typedSession.state() is WidgetState.Winner)
    }

    @Test
    fun clearingEverythingIsNotAReadingFailure() {
        val cleared = read.after(
            CardEvent.CorrectionStarted(), typed(Fuel.ETHANOL, ""), typed(Fuel.REGULAR, ""),
            CardEvent.PricesSubmitted
        )
        assertEquals(WidgetState.NoPrices(readFailed = false), cleared.state())
        assertNull(cleared.pricesToRemember)
    }

    @Test
    fun missingPriceIsAddedToTheReadingAndKeepsThePromo() {
        val promo = CardSession(reading(Fuel.ETHANOL to listOf(quote(3_970, 3_670))))
        val filled = promo.after(typed(Fuel.REGULAR, "5,77"), CardEvent.PricesSubmitted)
        assertEquals(prices(Fuel.ETHANOL to 3_670, Fuel.REGULAR to 5_770), filled.prices)
        assertEquals(ReadingSource.TYPED, filled.pricesToRemember?.source)
        assertEquals(Complement.Promo(false), (filled.state() as WidgetState.Winner).complement)
    }

    @Test
    fun correctingOnePriceKeepsThePromoOfTheOther() {
        val promo = CardSession(
            reading(Fuel.ETHANOL to listOf(quote(3_970, 3_670)), Fuel.REGULAR to listOf(quote(6_570, 5_770)))
        )
        val corrected = promo.after(
            CardEvent.CorrectionStarted(), typed(Fuel.REGULAR, "5,99"), CardEvent.PricesSubmitted
        )
        assertEquals(Complement.Promo(false), (corrected.state() as WidgetState.Winner).complement)
        assertEquals(
            prices(Fuel.ETHANOL to 3_970, Fuel.REGULAR to 5_990),
            corrected.after(CardEvent.PromoToggled).prices
        )
        // Corrigido o único que ainda tinha promocional, o aviso sai.
        val both = corrected.after(
            CardEvent.CorrectionStarted(), typed(Fuel.ETHANOL, "3,80"), CardEvent.PricesSubmitted
        )
        assertFalse(both.hasPromo)
    }

    @Test
    fun missingPriceRefusesBlankAndOutOfRange() {
        val onlyEthanol = session(ethanol = 4_090)
        val blank = onlyEthanol.after(CardEvent.PricesSubmitted)
        assertEquals(setOf(Fuel.REGULAR), blank.missingForm.invalid)
        assertEquals(1, blank.missingForm.attempt)
        assertEquals(setOf(Fuel.REGULAR), blank.after(typed(Fuel.REGULAR, "")).missingForm.invalid)
        assertEquals(emptySet<Fuel>(), blank.after(typed(Fuel.REGULAR, "6,19")).missingForm.invalid)
        assertEquals(
            setOf(Fuel.REGULAR),
            onlyEthanol.after(typed(Fuel.REGULAR, "20"), CardEvent.PricesSubmitted).missingForm.invalid
        )
    }

    @Test
    fun missingPriceAfterACorrectionIsReportedAsTyped() {
        val cleared = read.after(
            CardEvent.CorrectionStarted(), typed(Fuel.REGULAR, ""), CardEvent.PricesSubmitted
        )
        assertTrue((cleared.state() as WidgetState.MissingPrice).knownWasTyped)
        val filled = cleared.after(typed(Fuel.REGULAR, "6,49"), CardEvent.PricesSubmitted)
        assertEquals(price(6_490), filled.prices[Fuel.REGULAR])
    }

    @Test
    fun nothingIsRememberedBeforeChoosingBetweenRepeatedPrices() {
        val several = CardSession(
            reading(Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)), Fuel.REGULAR to listOf(quote(6_190)))
        )
        assertNull(several.pricesToRemember)
        assertEquals(
            RememberedPrices(prices(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190), ReadingSource.SCREEN),
            several.after(CardEvent.PriceOptionsConfirmed).pricesToRemember
        )
    }

    @Test
    fun aResultCannotGoBack() {
        assertFalse(read.canGoBack)
        assertFalse(session(ethanol = 4_090).canGoBack)
        assertTrue(read.after(CardEvent.CorrectionStarted()).canGoBack)
    }
}
