package com.tanquecerto.app.ui.home

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.history.toComparison
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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

    private val read = LastReading(
        FuelPrices(
            mapOf(
                Fuel.ETHANOL to PricePerLiter(4090),
                Fuel.REGULAR to PricePerLiter(6190),
                Fuel.DIESEL to PricePerLiter(5990)
            )
        ),
        readAtMillis = millis("2026-12-20T15:00:00Z"),
        appPackage = "br.rede",
        source = ReadingSource.SCREEN
    )
    private val sameDay = read.readAtMillis + 1
    private val nextDay = millis("2026-12-21T15:00:00Z")

    private fun millis(instant: String) = Instant.parse(instant).toEpochMilli()

    private fun after(
        form: CompareForm,
        last: LastReading?,
        nowMillis: Long = sameDay,
        zone: ZoneId = ZoneOffset.UTC
    ) = readingWith(form.prices()!!, last, EngineType.FLEX, nowMillis, zone)

    @Test
    fun addingOnlyTheCashbackKeepsWhereThePricesCameFrom() {
        val added = after(withCashback(Fuel.ETHANOL to "0,20"), read)
        assertEquals(
            read.copy(prices = read.prices.copy(cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200)))), added
        )
        assertEquals(read, after(withCashback(), added))

        assertEquals(added, after(withCashback(Fuel.ETHANOL to "0,20"), read, nextDay))
    }

    @Test
    fun anyOtherPriceIsTypedNow() {
        val form = withCashback(Fuel.ETHANOL to "0,20", premium = "6,39")

        val typed = LastReading(form.prices()!!, sameDay, appPackage = null, source = ReadingSource.TYPED)
        assertEquals(typed, after(form, read))
        assertEquals(typed, after(form, null))
    }

    @Test
    fun sendingWithoutChangesOnTheSameDayKeepsTheLastReading() {
        assertSame(read, after(withCashback(), read))

        val withCashback = after(withCashback(Fuel.ETHANOL to "0,20"), read)
        assertSame(withCashback, after(withCashback(Fuel.ETHANOL to "0,20"), withCashback))
    }

    /** Depois de apagar o histórico, ou se a gravação falhou, reenviar é o que a põe de volta. */
    @Test
    fun sendingWithoutChangesStoresTheComparisonOnlyIfItIsMissing() {
        fun sent(id: String) = requireNotNull(after(withCashback(), read).toComparison(id, vehicle = null))
        val stored = requireNotNull(read.toComparison("a", vehicle = null))

        assertEquals(stored, sent("b").toSaveAfter(stored, ZoneOffset.UTC))
        assertEquals(stored.copy(id = "b"), sent("b").toSaveAfter(null, ZoneOffset.UTC))
    }

    /** Em outro dia, mandar os mesmos preços é confirmá-los agora. */
    @Test
    fun sendingWithoutChangesOnAnotherDayIsTypedNow() {
        val form = withCashback()

        assertEquals(LastReading(form.prices()!!, nextDay, null, ReadingSource.TYPED), after(form, read, nextDay))
    }

    /** 22h em Brasília já é o dia seguinte em UTC: o dia é o de quem compara. */
    @Test
    fun theDayIsTheOneInTheGivenZone() {
        val evening = millis("2026-12-21T01:00:00Z")

        assertSame(read, after(withCashback(), read, evening, ZoneId.of("America/Sao_Paulo")))
        assertEquals(evening, after(withCashback(), read, evening).readAtMillis)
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
