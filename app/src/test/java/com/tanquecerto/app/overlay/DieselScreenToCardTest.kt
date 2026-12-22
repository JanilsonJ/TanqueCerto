package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.ScreenParser
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.reading.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Da tela ao cartão, em postos que também vendem diesel. */
class DieselScreenToCardTest {
    private fun session(vararg lines: String) = CardSession(ScreenParser.parse(lines.map(::ScreenText)))

    private fun fuelsShown(state: WidgetState): List<Fuel> = when (state) {
        is WidgetState.Winner -> state.ranking.map(FuelCost::fuel)
        is WidgetState.SingleFuel -> state.ranking.map(FuelCost::fuel)
        else -> error("Sem resultado: $state")
    }

    private val station = arrayOf("Etanol", "4,09", "Gasolina", "6,19", "Gasolina aditivada", "6,39")
    private val diesel = arrayOf("Diesel S500", "6,09", "Diesel S10", "6,29")

    @Test
    fun eachCarSeesOnlyItsFuels() {
        val session = session(*station, *diesel)
        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), fuelsShown(session.state(ONIX)))
        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), fuelsShown(session.state(BIZ)))
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), fuelsShown(session.state(HILUX)))
    }

    /** Certo, repetido, com valores incompatíveis, sem preço, em cabeçalho: nada disso é assunto de quem não usa diesel. */
    @Test
    fun dieselNeverChangesTheCardOfAnotherCar() {
        val cars: List<Vehicle?> = listOf(ONIX, BIZ, null)
        val screens = listOf(
            diesel,
            arrayOf("Diesel S10", "6,29", "Diesel S10", "6,49"),
            arrayOf("Diesel S10", "6,29", "4,00", "Diesel S10", "12,90"),
            arrayOf("Diesel S10"),
            arrayOf("Diesel S500", "Diesel S10", "6,09", "6,29"),
            arrayOf("S10", "6,29"),
            arrayOf("Diesel", "Aditivado", "6,49")
        )
        for (extra in screens) for (car in cars) {
            val expected = session(*station).state(car)
            assertEquals(extra.toList().toString(), expected, session(*station, *extra).state(car))
            assertEquals(extra.toList().toString(), expected, session(*extra, *station).state(car))
        }
    }

    @Test
    fun severalPricesOfDieselAskOnlyTheDieselCar() {
        val session = session(*station, "Diesel S10", "6,29", "Diesel S10", "6,49")
        assertTrue(session.state(ONIX) is WidgetState.Winner)
        assertTrue(session.state(BIZ) is WidgetState.SingleFuel)
        assertEquals(
            WidgetState.SeveralPrices(listOf(PriceChoice(Fuel.DIESEL_S10, listOf(quote(6_290), quote(6_490)), selected = 0))),
            session.state(HILUX)
        )
    }

    @Test
    fun severalPricesOfGasolineDoNotAskTheDieselCar() {
        val session = session(*station, *diesel, "Gasolina", "5,99")
        assertTrue(session.state(ONIX) is WidgetState.SeveralPrices)
        assertEquals(listOf(Fuel.DIESEL, Fuel.DIESEL_S10), fuelsShown(session.state(HILUX)))
    }

    @Test
    fun screenWithOnlyDieselSaysThatThePricesAreOfOtherFuels() {
        val missing = session(*diesel).state(ONIX) as WidgetState.MissingPrice
        assertEquals(null, missing.known)
        assertTrue(missing.offersCarSwitch)
    }

    @Test
    fun statementShowsNoPricesToAnyCar() {
        val session = session("Diesel S10", "R$ 250,00", "Gasolina", "R$ 6,19", "Etanol", "R$ 4,09")
        for (car in listOf(ONIX, BIZ, HILUX)) assertEquals(WidgetState.NoPrices(readFailed = false), session.state(car))
    }
}
