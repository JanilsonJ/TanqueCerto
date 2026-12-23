package com.tanquecerto.app.ui.home

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompareFormTest {
    private fun form(ethanol: String = "", regular: String = "", premium: String = "") =
        CompareForm(
            mapOf(Fuel.ETHANOL to ethanol, Fuel.REGULAR to regular, Fuel.PREMIUM to premium), EngineType.FLEX
        )

    @Test
    fun needsEthanolAndAtLeastOneGasoline() {
        assertEquals(
            mapOf(Fuel.ETHANOL to PriceError.Missing(FuelType.ETHANOL), Fuel.REGULAR to PriceError.Missing(FuelType.GASOLINE)),
            form().errors()
        )
        assertEquals(mapOf(Fuel.REGULAR to PriceError.Missing(FuelType.GASOLINE)), form(ethanol = "4,09").errors())
        assertEquals(mapOf(Fuel.ETHANOL to PriceError.Missing(FuelType.ETHANOL)), form(regular = "6,19").errors())
        assertNull(form(ethanol = "4,09").prices())
    }

    @Test
    fun premiumAloneIsEnough() {
        val prices = form(ethanol = "4.09", premium = "6,399").prices()!!

        assertEquals(mapOf(Fuel.ETHANOL to PricePerLiter(4090), Fuel.PREMIUM to PricePerLiter(6399)), prices.byFuel)
    }

    @Test
    fun aFilledFieldMustBeInRange() {
        val form = form(ethanol = "0,50", regular = "6,19", premium = "20")

        assertEquals(
            mapOf(Fuel.ETHANOL to PriceError.OutOfRange, Fuel.PREMIUM to PriceError.OutOfRange),
            form.errors()
        )
        assertNull(form.formatError(Fuel.REGULAR))
        assertNull(form(ethanol = "").formatError(Fuel.ETHANOL))
    }

    @Test
    fun anInvalidPremiumDoesNotAlsoAskForGasoline() {
        assertEquals(
            mapOf(Fuel.PREMIUM to PriceError.OutOfRange),
            form(ethanol = "4,09", premium = "99").errors()
        )
    }

    private fun withCashback(vararg cashback: Pair<Fuel, String>, premium: String = "") = CompareForm(
        mapOf(Fuel.ETHANOL to "4,09", Fuel.REGULAR to "6,19", Fuel.PREMIUM to premium),
        EngineType.FLEX,
        mapOf(*cashback)
    )

    @Test
    fun cashbackIsOptionalAndStaysApartFromThePrice() {
        val prices = withCashback(Fuel.ETHANOL to "0,20", Fuel.REGULAR to " ", Fuel.PREMIUM to "0").prices()!!

        assertEquals(PricePerLiter(4090), prices[Fuel.ETHANOL])
        assertEquals(mapOf(Fuel.ETHANOL to PricePerLiter(200)), prices.cashback)
    }

    @Test
    fun eachCashbackErrorHasItsOwnReason() {
        val form = withCashback(Fuel.ETHANOL to "4,09", Fuel.REGULAR to "0,2,0", Fuel.PREMIUM to "0,10")

        assertEquals(
            mapOf(
                Fuel.ETHANOL to CashbackError.NOT_BELOW_PRICE,
                Fuel.REGULAR to CashbackError.FORMAT,
                Fuel.PREMIUM to CashbackError.NO_PRICE
            ),
            form.cashbackErrors()
        )
        assertNull(form.prices())
        // O preço fora da faixa já tem a própria mensagem.
        assertNull(withCashback(Fuel.PREMIUM to "0,10", premium = "99").cashbackError(Fuel.PREMIUM))
    }

    @Test
    fun addingOnlyTheCashbackKeepsWhereThePricesCameFrom() {
        val read = LastReading(
            FuelPrices(
                mapOf(
                    Fuel.ETHANOL to PricePerLiter(4090),
                    Fuel.REGULAR to PricePerLiter(6190),
                    Fuel.DIESEL to PricePerLiter(5990)
                )
            ),
            readAtMillis = 1L,
            appPackage = "br.rede",
            source = ReadingSource.SCREEN
        )
        fun after(form: CompareForm, last: LastReading?) =
            readingWith(form.prices()!!, last, EngineType.FLEX, nowMillis = 9L)

        val added = after(withCashback(Fuel.ETHANOL to "0,20"), read)
        assertEquals(
            read.copy(prices = read.prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200)))), added
        )
        assertEquals(read, after(withCashback(), added))

        val typed = after(withCashback(Fuel.ETHANOL to "0,20", premium = "6,39"), read)
        assertEquals(ReadingSource.TYPED to 9L, typed.source to typed.readAtMillis)
        assertNull(typed.appPackage)
        // Mandar os mesmos preços de novo é confirmá-los agora.
        assertEquals(ReadingSource.TYPED, after(withCashback(), read).source)
        assertEquals(ReadingSource.TYPED, after(withCashback(), null).source)
    }

    @Test
    fun oneFuelTypeNeedsJustOnePrice() {
        fun diesel(common: String = "", s10: String = "") =
            CompareForm(mapOf(Fuel.DIESEL to common, Fuel.DIESEL_S10 to s10), EngineType.DIESEL)

        assertEquals(mapOf(Fuel.DIESEL to PriceError.Missing(FuelType.DIESEL)), diesel().errors())
        assertEquals(mapOf(Fuel.DIESEL_S10 to PricePerLiter(6190)), diesel(s10 = "6,19").prices()!!.byFuel)
        assertEquals(mapOf(Fuel.DIESEL_S10 to PriceError.OutOfRange), diesel(s10 = "99").errors())
    }
}
