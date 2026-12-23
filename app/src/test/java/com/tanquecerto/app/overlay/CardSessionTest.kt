package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.ReadingSource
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
        assertEquals(ReadingSource.TYPED, corrected.pricesToRemember(EngineType.FLEX)?.source)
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
        assertEquals(ReadingSource.SCREEN, same.pricesToRemember(EngineType.FLEX)?.source)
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
        assertNull(cleared.pricesToRemember(EngineType.FLEX))
    }

    @Test
    fun missingPriceIsAddedToTheReadingAndKeepsThePromo() {
        val promo = CardSession(reading(Fuel.ETHANOL to listOf(quote(3_970, 3_670))))
        val filled = promo.after(typed(Fuel.REGULAR, "5,77"), CardEvent.PricesSubmitted)
        assertEquals(prices(Fuel.ETHANOL to 3_670, Fuel.REGULAR to 5_770), filled.prices)
        assertEquals(ReadingSource.TYPED, filled.pricesToRemember(EngineType.FLEX)?.source)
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
        assertFalse(both.hasPromo(EngineType.FLEX))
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
        assertTrue((cleared.state() as WidgetState.MissingPrice).known!!.typed)
        val filled = cleared.after(typed(Fuel.REGULAR, "6,49"), CardEvent.PricesSubmitted)
        assertEquals(price(6_490), filled.prices[Fuel.REGULAR])
    }

    @Test
    fun nothingIsRememberedBeforeChoosingBetweenRepeatedPrices() {
        val several = CardSession(
            reading(Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)), Fuel.REGULAR to listOf(quote(6_190)))
        )
        assertNull(several.pricesToRemember(EngineType.FLEX))
        assertEquals(
            RememberedPrices(prices(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190), ReadingSource.SCREEN),
            several.after(CardEvent.PriceOptionsConfirmed).pricesToRemember(EngineType.FLEX)
        )
    }

    @Test
    fun correctionOnlyShowsAndChangesTheFuelsOfTheEngine() {
        val all = session(ethanol = 4_090, regular = 6_190, diesel = 5_990)
        val opened = all.after(CardEvent.CorrectionStarted(), engine = EngineType.GASOLINE)
        assertEquals(mapOf(Fuel.REGULAR to "6,19"), opened.correction!!.texts)

        val corrected = opened.after(
            typed(Fuel.REGULAR, ""), typed(Fuel.PREMIUM, "6,49"), CardEvent.PricesSubmitted,
            engine = EngineType.GASOLINE
        )
        assertEquals(
            prices(Fuel.ETHANOL to 4_090, Fuel.PREMIUM to 6_490, Fuel.DIESEL to 5_990), corrected.prices
        )
    }

    @Test
    fun theMissingFieldDependsOnTheEngine() {
        val onlyDiesel = session(diesel = 5_990)
        assertEquals(Fuel.ETHANOL, onlyDiesel.missingField(EngineType.FLEX))
        assertEquals(Fuel.REGULAR, onlyDiesel.missingField(EngineType.GASOLINE))
        assertNull(onlyDiesel.missingField(EngineType.DIESEL))
        assertEquals(Fuel.DIESEL, read.missingField(EngineType.DIESEL))
        assertNull(session(premium = 6_390).missingField(EngineType.GASOLINE))
    }

    @Test
    fun bothMissingPricesAreFilledOneAtATime() {
        val withEthanol = session(diesel = 5_990).after(typed(Fuel.ETHANOL, "4,09"), CardEvent.PricesSubmitted)
        assertEquals(Fuel.REGULAR, withEthanol.missingField(EngineType.FLEX))
        val complete = withEthanol.after(typed(Fuel.REGULAR, "6,19"), CardEvent.PricesSubmitted)
        assertEquals(
            prices(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190, Fuel.DIESEL to 5_990), complete.prices
        )
    }

    @Test
    fun onlyWhatWasOnTheScreenGoesToTheAverage() {
        fun CardSession.saved() = pricesFromScreen(EngineType.FLEX)
        assertEquals(read.prices.byFuel, read.saved())

        val corrected = read.after(
            CardEvent.CorrectionStarted(), typed(Fuel.ETHANOL, "4,19"), CardEvent.PricesSubmitted
        )
        assertEquals(mapOf(Fuel.REGULAR to price(6_190)), corrected.saved())
        val filled = session(ethanol = 4_090).after(typed(Fuel.REGULAR, "6,19"), CardEvent.PricesSubmitted)
        assertEquals(mapOf(Fuel.ETHANOL to price(4_090)), filled.saved())

        val doubtful = CardSession(
            reading(Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)), Fuel.REGULAR to listOf(quote(6_190)))
        )
        assertEquals(emptyMap<Fuel, Any>(), doubtful.saved())
        assertEquals(
            price(4_490),
            doubtful.after(CardEvent.PriceOptionChosen(Fuel.ETHANOL, 1), CardEvent.PriceOptionsConfirmed)
                .saved()[Fuel.ETHANOL]
        )
        assertEquals(emptyMap<Fuel, Any>(), CardSession(reading = null).saved())
    }

    /** Os de outro motor ficam para o próximo carro, menos o que ninguém escolheu. */
    @Test
    fun remembersOtherEnginesPricesButNeverGuessesBetweenTwo() {
        val clear = session(ethanol = 4_090, regular = 6_190, dieselS10 = 6_090)
        assertEquals(clear.prices, clear.pricesToRemember(EngineType.FLEX)?.prices)

        val doubtful = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(4_090)),
                Fuel.REGULAR to listOf(quote(6_190)),
                Fuel.DIESEL to listOf(quote(5_990), quote(5_790))
            )
        )
        assertEquals(
            prices(Fuel.ETHANOL to 4_090, Fuel.REGULAR to 6_190),
            doubtful.pricesToRemember(EngineType.FLEX)?.prices
        )
        assertFalse(doubtful.asksWhichPrice(EngineType.FLEX))
        // Confirmar os do flex não responde pelos do diesel, se o carro for trocado.
        val confirmed = doubtful.after(CardEvent.PriceOptionsConfirmed)
        assertTrue(confirmed.asksWhichPrice(EngineType.DIESEL))
        assertNull(confirmed.pricesToRemember(EngineType.DIESEL))
    }

    @Test
    fun aResultCannotGoBack() {
        assertFalse(read.canGoBack)
        assertFalse(session(ethanol = 4_090).canGoBack)
        assertTrue(read.after(CardEvent.CorrectionStarted()).canGoBack)
    }
}
