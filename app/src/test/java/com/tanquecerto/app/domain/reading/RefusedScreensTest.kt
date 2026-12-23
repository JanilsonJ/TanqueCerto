package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import org.junit.Assert.assertEquals
import org.junit.Test

/** Quando a tela inteira é recusada, e o que não pode mais recusá-la. */
class RefusedScreensTest {
    private val nothing = emptyMap<Fuel, Any>()
    private val station = arrayOf(
        at("Etanol", 0, 100), at("4,19", 300, 100), at("Gasolina comum", 0, 150), at("6,09", 300, 150)
    )
    private val stationQuotes = mapOf(Fuel.ETHANOL to listOf(quote(4190)), Fuel.REGULAR to listOf(quote(6090)))

    private fun assertReads(expected: Map<Fuel, Any>, vararg texts: ScreenText) {
        assertEquals("pela posição", expected, read(*texts))
        assertEquals("pela ordem", expected, readInOrder(*texts))
    }

    @Test
    fun additiveAndHighOctaneAreTwoOffers() {
        for ((name, price) in listOf("Gasolina Podium" to 9290, "V-Power Racing" to 9490, "Gasolina Octapro" to 9990)) {
            assertReads(
                stationQuotes + (Fuel.PREMIUM to listOf(quote(6290), quote(price))),
                *station, at("Gasolina aditivada", 0, 200), at("6,29", 300, 200),
                at(name, 0, 250), at("%d,%02d".format(price / 1000, price % 1000 / 10), 300, 250)
            )
        }
    }

    /** Valores tão distantes do mesmo produto são sinal de preços trocados: os outros nomes também não valem. */
    @Test
    fun implausiblePricesOfTheSameProductRefuseTheScreen() {
        assertReads(nothing, *station, at("Gasolina comum", 0, 200), at("12,40", 300, 200))
        assertReads(
            nothing,
            *station, at("Aditivada", 0, 200), at("4,29", 300, 200), at("Aditivada", 0, 250), at("9,29", 300, 250)
        )
    }

    @Test
    fun advertisementsAndButtonsAreNotAReceipt() {
        val texts = listOf(
            "Ganhe cashback na sua compra", "Enviar comprovante", "Cadastre seu cupom fiscal", "Finalizar pagamento"
        )
        for (text in texts) {
            assertReads(stationQuotes, at(text, 0, 50), *station)
            assertReads(stationQuotes, *station, at(text, 0, 200))
        }
    }

    @Test
    fun productsSoldByThePackageAreNotAPaidRefuel() {
        assertReads(stationQuotes, *station, at("Arla 32", 0, 200), at("R$ 79,90", 300, 200))
        assertReads(stationQuotes, *station, at("Arla 32 R$ 79,90", 0, 200))
        assertReads(stationQuotes, *station, at("Troca de óleo", 0, 200), at("R$ 120,00", 300, 200))
    }

    @Test
    fun receiptWithATotalIsRefusedEvenIfEveryValueFitsAPricePerLiter() {
        assertReads(
            nothing,
            at("Comprovante", 0, 50), at("Gasolina comum", 0, 100), at("R$ 12,00", 300, 100),
            at("Total", 0, 150), at("R$ 12,00", 300, 150)
        )
    }

    @Test
    fun paidRefuelIsRefusedWhateverTheFuel() {
        assertReads(nothing, *station, at("Diesel S10", 0, 200), at("R$ 99,90", 300, 200))
        assertReads(
            nothing,
            at("Etanol", 0, 100), at("R$ 4,78", 300, 100), at("Valor pago", 0, 150), at("R$ 4,78", 300, 150)
        )
    }
}
