package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenshotParser
import org.junit.Assert.assertEquals
import org.junit.Test

/** Um texto só com vários combustíveis: a linha de um print ou a descrição de um cartão inteiro. */
class FuelListTextTest {
    private val nothing = emptyMap<Fuel, List<PriceQuote>>()
    private val regularAndPremium = single(Fuel.REGULAR to 5990, Fuel.PREMIUM to 6190)

    private fun single(vararg prices: Pair<Fuel, Int>) = prices.associate { (fuel, price) -> fuel to listOf(quote(price)) }

    /** Pela tela, com e sem posição, e pelo print: a regra é uma só. */
    private fun assertReads(expected: Map<Fuel, List<PriceQuote>>, text: String) {
        assertEquals("pela posição: $text", expected, read(at(text, 0, 100)))
        assertEquals("pela ordem: $text", expected, readInOrder(at(text, 0, 100)))
        assertEquals("no print: $text", expected, ScreenshotParser.parse(listOf(at(text, 0, 100))).quotes)
    }

    @Test
    fun eachFuelKeepsItsOwnPrice() {
        assertReads(
            single(Fuel.REGULAR to 5280, Fuel.ETHANOL to 4330, Fuel.PREMIUM to 5480), "GAS 5,28 ETA 4,33 GAS ADT 5,48"
        )
        assertReads(single(Fuel.REGULAR to 5280, Fuel.PREMIUM to 5480), "GAS 5,28 GAS ADT 5,48")
        assertReads(single(Fuel.REGULAR to 5990, Fuel.PREMIUM to 7990), "Gasolina 5,99 Podium 7,99")
        assertReads(single(Fuel.DIESEL to 6100, Fuel.DIESEL_S10 to 6300), "Diesel 6,10 S10 6,30")
        assertReads(single(Fuel.ETHANOL to 4090, Fuel.REGULAR to 6190), "Etanol R$ 4,09 Gasolina R$ 6,19")
        assertReads(single(Fuel.REGULAR to 5990), "GNV 4,50 Gasolina 5,99")
    }

    @Test
    fun separatorsDoNotMatter() {
        listOf(
            "Gasolina 5,99 Aditivada 6,19", "Gasolina 5,99, Aditivada 6,19", "Gasolina 5,99\nAditivada 6,19",
            "Gasolina: R$ 5,99 Gasolina Aditivada: R$ 6,19", "Gasolina R$ 5,99/L | Aditivada R$ 6,19/L",
            "Gasolina a partir de 5,99 e aditivada a partir de 6,19"
        ).forEach { assertReads(regularAndPremium, it) }
    }

    @Test
    fun sameFuelTwiceIsAChoiceAndNotAPromotion() {
        assertReads(mapOf(Fuel.ETHANOL to listOf(quote(3990), quote(4290))), "Etanol 3,99 Etanol aditivado 4,29")
    }

    @Test
    fun promotionalPriceStaysWithItsFuel() {
        assertReads(mapOf(Fuel.REGULAR to listOf(quote(5990, 5790))), "Gasolina 5,99 5,79")
        assertReads(mapOf(Fuel.REGULAR to listOf(quote(5990, 5790))), "Gasolina de 5,99 por 5,79")
        assertReads(
            mapOf(Fuel.REGULAR to listOf(quote(5990, 5790)), Fuel.ETHANOL to listOf(quote(3990))),
            "Gasolina 5,99 5,79 Etanol 3,99"
        )
        assertReads(mapOf(Fuel.REGULAR to listOf(quote(5990))), "Gasolina 5,99 comum")
    }

    @Test
    fun unclearOrderGivesNoPrice() {
        listOf(
            "5,99 Gasolina 6,19 Aditivada", "5,99 Gasolina 6,19", "Gasolina 5,99 Aditivada", "Diesel 6,10 S10",
            "Gasolina 5,99 6,09 6,19 Aditivada 6,29", "Gasolina 5,99 comum etanol 3,99", "GAS 5,28 ETA ADT 4,33",
            "Etanol Gasolina 3,99 5,99", "Gasolina 5,99 -6,19 Aditivada 6,19"
        ).forEach { assertReads(nothing, it) }
    }

    @Test
    fun anythingElseInTheTextGivesNoPrice() {
        listOf(
            "Posto Central, Gasolina 5,99, Aditivada 6,19", "Gasolina 5,99 1,2 km Aditivada 6,19",
            "Gasolina 5,99 Aditivada 6,19 há 3 dias", "Média Gasolina 5,99 Aditivada 6,19",
            "Gasolina 47,80 Etanol 5,19", "Por km: gasolina 0,47, etanol 0,44"
        ).forEach { assertReads(nothing, it) }
    }

    /** "Clube" parece nome de combustível, mas não diz de quem é o preço. O resto da tela continua valendo. */
    @Test
    fun priceOfAClubDoesNotStopTheReading() {
        listOf("Gasolina 5,99 Clube 5,79", "Gasolina R$ 5,99 Preço clube R$ 5,79", "Etanol 3,99 Gasolinas 5,99").forEach {
            assertReads(nothing, it)
            val screen = arrayOf(at("Etanol", 10, 100), at("3,79", 300, 100), at(it, 10, 300, 400))
            val ethanol = mapOf(Fuel.ETHANOL to listOf(quote(3790)))
            assertEquals(ethanol, read(*screen))
            assertEquals(ethanol, readInOrder(*screen))
        }
    }

    @Test
    fun descriptionOfACardIsNotAnotherOffer() {
        val card = at("Gasolina 5,99 Aditivada 6,19", 0, 90, 400, 90)
        val children = listOf(
            at("Gasolina", 10, 100), at("5,99", 300, 100), at("Aditivada", 10, 150), at("6,19", 300, 150)
        )
        val namesAfter = listOf(
            at("5,99", 10, 100), at("Gasolina", 300, 100), at("6,19", 10, 150), at("Aditivada", 300, 150)
        )
        for (inside in listOf(children, namesAfter)) {
            for (texts in listOf(listOf(card) + inside, inside + card)) {
                assertEquals(regularAndPremium, read(*texts.toTypedArray()))
                assertEquals(regularAndPremium, readInOrder(*texts.toTypedArray()))
            }
        }
        // Só os preços também estão em textos soltos: o último nome do cartão não fica com eles.
        val prices = arrayOf(at("5,99", 300, 100), at("6,19", 300, 150))
        assertEquals(regularAndPremium, read(card, *prices))
        assertEquals(regularAndPremium, readInOrder(card, *prices))
    }

    @Test
    fun descriptionsOfSeveralCardsAndOfTheWholeList() {
        val texts = arrayOf(
            at("Gasolina 5,99 Aditivada 6,19 Gasolina 5,89 Aditivada 6,09", 0, 80, 400, 210),
            at("Gasolina 5,99 Aditivada 6,19", 0, 90, 400, 80), at("Gasolina 5,89 Aditivada 6,09", 0, 190, 400, 80)
        )
        val expected = mapOf(
            Fuel.REGULAR to listOf(quote(5990), quote(5890)), Fuel.PREMIUM to listOf(quote(6190), quote(6090))
        )
        assertEquals(expected, read(*texts))
        assertEquals(expected, readInOrder(*texts))
    }

    @Test
    fun aPriceNextToTheListBelongsToNoOne() {
        assertEquals(regularAndPremium, read(at("Gasolina 5,99 Aditivada 6,19", 0, 100, 280), at("5,79", 300, 100)))
        assertEquals(regularAndPremium, readInOrder(at("Gasolina 5,99 Aditivada 6,19", 0, 100), at("5,79", 0, 0)))
    }
}
