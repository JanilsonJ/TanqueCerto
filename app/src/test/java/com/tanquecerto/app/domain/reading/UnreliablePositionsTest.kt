package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import org.junit.Assert.assertEquals
import org.junit.Test

/** Posições que mentem: a leitura volta para a ordem ou pergunta, mas não troca preço em silêncio. */
class UnreliablePositionsTest {
    private val expected = mapOf(Fuel.ETHANOL to listOf(quote(4090)), Fuel.REGULAR to listOf(quote(5990)))

    @Test
    fun emptyAndInvertedBoxesUseTheOrder() {
        assertEquals(
            expected,
            read(
                at("Etanol", 0, 0, 0, 0), at("4,09", 0, 0, 0, 0),
                ScreenText("Gasolina", ScreenBox(0, 2600, 200, 2200)), ScreenText("5,99", ScreenBox(0, 2650, 90, 2200))
            )
        )
    }

    @Test
    fun boxOfTheParentInEveryChildUsesTheOrder() {
        assertEquals(
            expected,
            read(
                at("Etanol", 0, 100, 400, 60), at("4,09", 0, 100, 400, 60),
                at("Gasolina", 0, 160, 400, 60), at("5,99", 0, 160, 400, 60)
            )
        )
    }

    @Test
    fun textsOfAnotherScreenUnderneathUseTheOrder() {
        assertEquals(
            expected,
            read(
                at("Posto Central", 0, 98), at("1.7 km", 200, 98), at("Posto da Praia", 0, 145),
                at("Etanol", 0, 100), at("4,09", 200, 100), at("Gasolina", 0, 140), at("5,99", 200, 140)
            )
        )
    }

    @Test
    fun belowTheFoldTheOrderCompletesTheReading() {
        assertEquals(
            expected + (Fuel.PREMIUM to listOf(quote(6190))),
            read(
                at("Etanol", 0, 100), at("4,09", 300, 100), at("Gasolina", 0, 140), at("5,99", 300, 140),
                at("Aditivada", 0, 0, 0, 0), at("6,19", 0, 0, 0, 0)
            )
        )
    }

    @Test
    fun belowTheFoldTheOrderIsNotTrustedWhenTheNameComesAfterThePrice() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090))),
            read(
                at("4,09", 0, 100), at("Etanol", 100, 100),
                at("5,99", 0, 0, 0, 0), at("Gasolina", 0, 0, 0, 0),
                at("6,19", 0, 0, 0, 0), at("Aditivada", 0, 0, 0, 0)
            )
        )
    }

    @Test
    fun namesThatDidNotFollowTheScrollBecomeAChoice() {
        // Os nomes ficaram uma linha abaixo dos preços deles: as duas leituras são possíveis.
        val quotes = read(
            at("Etanol", 0, 140), at("4,59", 300, 100),
            at("Gasolina", 0, 180), at("5,99", 300, 140),
            at("Aditivada", 0, 220), at("6,19", 300, 180)
        )
        assertEquals(listOf(quote(4590), quote(5990)), quotes[Fuel.ETHANOL])
        assertEquals(listOf(quote(5990), quote(6190)), quotes[Fuel.REGULAR])
        assertEquals(null, quotes[Fuel.PREMIUM])
    }

    @Test
    fun repeatedTextsOfWebViewsCountOnce() {
        assertEquals(
            expected,
            read(
                at("Etanol", 0, 100, 390, 24), at("Etanol", 0, 102), at("4,09", 300, 102),
                at("Gasolina 5,99", 0, 138, 390, 28), at("Gasolina", 0, 142), at("5,99", 300, 142)
            )
        )
    }

    @Test
    fun descriptionOfAWholeCardIsNotATextBetweenNameAndPrice() {
        assertEquals(
            expected,
            read(
                at("Abrir detalhes do posto", 0, 90, 400, 100),
                at("4,09", 0, 100), at("Etanol", 100, 100), at("5,99", 0, 140), at("Gasolina", 100, 140)
            )
        )
    }

    @Test(timeout = 10_000)
    fun aHugeScreenIsReadQuickly() {
        val rows = (0 until 700).flatMap { row ->
            val top = row * 40
            listOf(at("Posto $row", 0, top), at("Etanol", 200, top), at("4,09", 300, top))
        }
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(4090))), read(*rows.toTypedArray()))
    }
}
