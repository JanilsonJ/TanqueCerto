package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.engineOrFlex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tabela de estados de `docs/overlay-maintenance.md`, linha a linha, e a ordem entre elas. */
class WidgetStateTest {

    private val severalEthanol = CardSession(
        reading(Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)))
    )

    @Test
    fun failedReadingHasItsOwnText() {
        assertEquals(WidgetState.NoPrices(readFailed = true), CardSession(reading = null).state())
    }

    @Test
    fun readingWithoutEthanolOrGasolineHasNoPrices() {
        assertEquals(WidgetState.NoPrices(readFailed = false), session().state())
        assertEquals(
            WidgetState.NoPrices(readFailed = false),
            CardSession(reading(Fuel.ETHANOL to emptyList())).state()
        )
    }

    @Test
    fun noPricesComesBeforeEverythingElse() {
        assertEquals(WidgetState.NoPrices(readFailed = true), CardSession(reading = null).state(car = null))
        assertEquals(WidgetState.NoPrices(readFailed = false), session().state(car = NO_ETHANOL))
    }

    @Test
    fun repeatedFuelAsksWhichPrice() {
        val both = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)),
                Fuel.REGULAR to listOf(quote(6_190), quote(5_990))
            )
        )
        assertEquals(
            WidgetState.SeveralPrices(
                listOf(
                    PriceChoice(Fuel.ETHANOL, listOf(quote(4_090), quote(4_490)), selected = 0),
                    PriceChoice(Fuel.REGULAR, listOf(quote(6_190), quote(5_990)), selected = 0)
                )
            ),
            both.state()
        )
    }

    @Test
    fun severalPricesComesBeforeMissingPriceNoCarAndMissingConsumption() {
        assertTrue(severalEthanol.state() is WidgetState.SeveralPrices)
        assertTrue(severalEthanol.state(car = null) is WidgetState.SeveralPrices)
        assertTrue(severalEthanol.state(car = NO_ETHANOL) is WidgetState.SeveralPrices)
    }

    @Test
    fun onlyQuotesEqualInBothPricesCountAsOne() {
        val repeated = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(3_970, 3_670), quote(3_970, 3_670)),
                Fuel.REGULAR to listOf(quote(5_770))
            )
        )
        assertFalse(repeated.asksWhichPrice(EngineType.FLEX))
        assertTrue(repeated.state() is WidgetState.Winner)
    }

    @Test
    fun samePromoWithAnotherNormalPriceIsAnotherStation() {
        val two = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(3_970, 3_670), quote(4_900, 3_670)),
                Fuel.REGULAR to listOf(quote(6_190))
            )
        )
        assertTrue(two.state() is WidgetState.SeveralPrices)
        val second = two.after(
            CardEvent.PriceOptionChosen(Fuel.ETHANOL, 1), CardEvent.PriceOptionsConfirmed, CardEvent.PromoToggled
        )
        assertEquals(price(4_900), second.prices[Fuel.ETHANOL])
        // Com o normal do posto escolhido, a gasolina passa a compensar.
        assertEquals(Fuel.REGULAR, (second.state() as WidgetState.Winner).ranking.first().fuel)
    }

    @Test
    fun missingEthanol() {
        assertEquals(
            WidgetState.MissingPrice(Fuel.ETHANOL, KnownPrice(Fuel.REGULAR, price(6_190), typed = false), ONIX, PriceForm()),
            session(regular = 6_190, premium = 6_390).state()
        )
    }

    @Test
    fun missingBothGasolines() {
        assertEquals(
            WidgetState.MissingPrice(Fuel.REGULAR, KnownPrice(Fuel.ETHANOL, price(4_090), typed = false), ONIX, PriceForm()),
            session(ethanol = 4_090).state()
        )
    }

    @Test
    fun pricesOfOtherEnginesLeaveTheUsefulOneMissing() {
        val onlyDiesel = session(diesel = 5_990)
        val flex = onlyDiesel.state() as WidgetState.MissingPrice
        assertEquals(WidgetState.MissingPrice(Fuel.ETHANOL, known = null, car = ONIX, form = PriceForm()), flex)
        assertTrue(flex.offersCarSwitch)
        assertFalse((onlyDiesel.state(car = null) as WidgetState.MissingPrice).offersCarSwitch)
        assertFalse((session(ethanol = 4_090).state() as WidgetState.MissingPrice).offersCarSwitch)

        val diesel = session(ethanol = 4_090, regular = 6_190).state(car = HILUX) as WidgetState.MissingPrice
        assertEquals(Fuel.DIESEL to null, diesel.field to diesel.known)
    }

    @Test
    fun correctionHasOneFieldPerFuelOfTheEngine() {
        fun fields(car: Vehicle?) = (session(4_090, 6_190)
            .after(CardEvent.CorrectionStarted(), engine = car.engineOrFlex).state(car) as WidgetState.Correcting).fuels

        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), fields(null))
        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), fields(BIZ))
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), fields(HILUX))
    }

    @Test
    fun missingPriceComesBeforeNoCarAndMissingConsumption() {
        val onlyEthanol = session(ethanol = 4_090)
        assertTrue(onlyEthanol.state(car = null) is WidgetState.MissingPrice)
        assertTrue(onlyEthanol.state(car = NO_ETHANOL) is WidgetState.MissingPrice)
    }

    @Test
    fun withoutCarShowsTheEstimate() {
        val state = session(ethanol = 4_090, regular = 6_190).state(car = null) as WidgetState.NoCar
        assertEquals(FuelType.ETHANOL, state.likely)
        assertEquals(0.66, state.ratio, 0.005)
    }

    @Test
    fun noCarComesBeforeTie() {
        // Com 70% exatos a gasolina "tende a compensar"; sem carro não existe empate.
        assertTrue(session(ethanol = 4_200, regular = 6_000).state(car = null) is WidgetState.NoCar)
    }

    @Test
    fun carWithoutConsumptionNeverReachesTheResult() {
        assertEquals(
            WidgetState.MissingConsumption(NO_ETHANOL, FuelType.ETHANOL),
            session(ethanol = 4_090, regular = 6_190).state(car = NO_ETHANOL)
        )
    }

    @Test
    fun differenceUnderOnePercentIsATie() {
        val state = session(ethanol = 4_300, regular = 6_190).state() as WidgetState.Tie
        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR), state.ranking.map { it.fuel })
        assertEquals(ONIX, state.car)
    }

    @Test
    fun winnerRanksByCostPerKm() {
        val state = session(ethanol = 4_090, regular = 6_190, premium = 6_390).state() as WidgetState.Winner
        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), state.ranking.map { it.fuel })
        assertEquals(10.49, state.savingsPerTank, 0.005)
        assertEquals(null, state.complement)
    }

    private val promoWithoutRegular = CardSession(
        reading(
            Fuel.ETHANOL to listOf(quote(4_440, 3_670)),
            Fuel.PREMIUM to listOf(quote(6_840, 5_770))
        )
    )

    @Test
    fun promoComplementWinsOverTheOthersAndCanBeToggled() {
        val promo = promoWithoutRegular.state() as WidgetState.Winner
        assertEquals(Complement.Promo(usingNormalPrice = false), promo.complement)
        assertEquals(price(3_670), promo.ranking.first().price)

        val normal = promoWithoutRegular.after(CardEvent.PromoToggled).state() as WidgetState.Winner
        assertEquals(Complement.Promo(usingNormalPrice = true), normal.complement)
        assertEquals(price(4_440), normal.ranking.first().price)
    }

    @Test
    fun withoutCarThePromoIsAnnouncedAndCanBeToggled() {
        val promo = promoWithoutRegular.state(car = null) as WidgetState.NoCar
        assertEquals(Complement.Promo(usingNormalPrice = false), promo.promo)

        val normal = promoWithoutRegular.after(CardEvent.PromoToggled).state(car = null) as WidgetState.NoCar
        assertEquals(Complement.Promo(usingNormalPrice = true), normal.promo)
        assertEquals(4_440.0 / 6_840, normal.ratio, 0.0001)
    }

    @Test
    fun promoComplementAlsoAppearsOnATie() {
        val tie = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(4_500, 4_300)),
                Fuel.REGULAR to listOf(quote(6_190))
            )
        )
        assertEquals(Complement.Promo(false), (tie.state() as WidgetState.Tie).complement)
    }

    @Test
    fun missingRegularIsSaidWhenThereIsNoPromo() {
        val state = session(ethanol = 4_090, premium = 6_390).state() as WidgetState.Winner
        assertEquals(Complement.NoRegular, state.complement)
    }

    @Test
    fun premiumSurchargeOnlyWhenRegularWinsWithinTolerance() {
        val near = session(ethanol = 4_790, regular = 6_190, premium = 6_290)
        assertEquals(Complement.PremiumSurcharge(0.1), (near.state() as WidgetState.Winner).complement)
        assertEquals(null, (near.state(tolerance = 0.05) as WidgetState.Winner).complement)
        assertEquals(null, (near.state(tolerance = null) as WidgetState.Winner).complement)
        val ethanolWins = session(ethanol = 4_090, regular = 6_190, premium = 6_290)
        assertEquals(null, (ethanolWins.state() as WidgetState.Winner).complement)
    }

    @Test
    fun oneFuelTypeShowsTheCostWithoutAWinner() {
        val all = session(ethanol = 4_090, regular = 6_190, premium = 6_290, diesel = 5_990, dieselS10 = 6_190)

        val biz = all.state(car = BIZ) as WidgetState.SingleFuel
        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), biz.ranking.map { it.fuel })
        assertEquals(Complement.PremiumSurcharge(0.1), biz.complement)
        assertFalse(biz.hasTextField)

        val hilux = all.state(car = HILUX) as WidgetState.SingleFuel
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), hilux.ranking.map { it.fuel })
        assertEquals(null, hilux.complement)

        // Sem etanol na conta, faltar a comum não é um aviso.
        assertEquals(null, (session(premium = 6_290).state(car = BIZ) as WidgetState.SingleFuel).complement)
    }

    @Test
    fun aPromoOfAnotherEngineIsNotAnnounced() {
        val reading = CardSession(
            reading(Fuel.ETHANOL to listOf(quote(4_440, 3_670)), Fuel.REGULAR to listOf(quote(6_190)))
        )
        assertEquals(null, (reading.state(car = BIZ) as WidgetState.SingleFuel).complement)
    }

    @Test
    fun choosingPricesComparesTheChosenOnes() {
        val several = CardSession(
            reading(
                Fuel.ETHANOL to listOf(quote(4_090), quote(4_490)),
                Fuel.REGULAR to listOf(quote(6_190), quote(5_990))
            )
        )
        val picked = several.after(CardEvent.PriceOptionChosen(Fuel.ETHANOL, 1))
        assertEquals(1, (picked.state() as WidgetState.SeveralPrices).choices.first().selected)

        val confirmed = picked.after(CardEvent.PriceOptionsConfirmed)
        assertEquals(price(4_490), confirmed.prices[Fuel.ETHANOL])
        assertEquals(price(6_190), confirmed.prices[Fuel.REGULAR])
        assertTrue(confirmed.state() is WidgetState.Winner)
    }

    @Test
    fun onlyFieldStatesNeedFocus() {
        assertTrue(session(ethanol = 4_090).state().hasTextField)
        assertTrue(session(4_090, 6_190).after(CardEvent.CorrectionStarted()).state().hasTextField)
        assertFalse(session(4_090, 6_190).state().hasTextField)
        assertFalse(severalEthanol.state().hasTextField)
        assertFalse(session().state().hasTextField)
    }

    @Test
    fun carPickerListsTheCarsAndGoesBack() {
        val picking = session(4_090, 6_190).after(CardEvent.CarPickerOpened)
        assertEquals(
            WidgetState.ChoosingCar(listOf(ONIX, HB20), selectedId = "hb20"),
            picking.state(car = HB20, cars = listOf(ONIX, HB20))
        )
        assertTrue(picking.canGoBack)
        assertTrue(picking.after(CardEvent.Back).state() is WidgetState.Winner)
    }

    @Test
    fun carPickerWithoutCarsFallsBackToTheTable() {
        val picking = session(4_090, 6_190).after(CardEvent.CarPickerOpened)
        assertTrue(picking.state(car = null) is WidgetState.NoCar)
    }
}
