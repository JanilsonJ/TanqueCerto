package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenshotParser
import org.junit.Assert.assertEquals
import org.junit.Test

/** Os textos trazem os erros vistos em prints de verdade, com valores e nomes trocados. */
class ScreenshotParserTest {
    private val nothing = emptyMap<Fuel, List<PriceQuote>>()

    private fun readPrint(vararg lines: ScreenText) = ScreenshotParser.parse(lines.toList()).quotes

    private fun textsOf(vararg lines: ScreenText) = ScreenshotText.prepare(lines.toList()).map { it.text }

    /** Uma linha com o nome à esquerda e o preço, como foi reconhecido, à direita. */
    private fun priceOf(recognized: String) =
        readPrint(at("Etanol", 0, 100), at(recognized, 300, 100))[Fuel.ETHANOL]

    @Test
    fun currencyMisreadsAreRepaired() {
        listOf("RS 4,29", "RS4,29", "R$4,29", "2$ 4,29").forEach {
            assertEquals(it, listOf(quote(4290)), priceOf(it))
        }
    }

    @Test
    fun unitMisreadsAreRepaired() {
        listOf("R$ 4,29/IL", "R$ 4,29/1L", "R$ 4.29IL", "R$ 4,29 L", "R$ 4,29|L", "4,29/lL").forEach {
            assertEquals(it, listOf(quote(4290)), priceOf(it))
        }
    }

    @Test
    fun threeDecimalsSurviveTheRepairs() {
        assertEquals(listOf(quote(4299)), priceOf("2$ 4,299"))
        assertEquals(listOf(quote(4299)), priceOf("RS4,299/IL"))
    }

    @Test
    fun gluedUnitThatMayBeADigitDiscardsThePrice() {
        assertEquals(null, priceOf("R$ 4,291L"))
    }

    @Test
    fun incompletePriceIsDiscarded() {
        listOf("R$6,9", "RS 6,", "6,9/L").forEach { assertEquals(it, null, priceOf(it)) }
    }

    @Test
    fun volumeIsNotAPrice() {
        assertEquals(null, priceOf("8,45 L"))
        assertEquals(null, priceOf("8,45IL"))
    }

    @Test
    fun unitGluedToTheNameOfTheFuelIsRemoved() {
        listOf("IL Gasolina", "/L· Gasolina", "|L · Gasolina", "1L · Gasolina").forEach {
            assertEquals(it, listOf("Gasolina"), textsOf(at(it, 0, 100)))
        }
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6170))),
            readPrint(at("RS 6,17", 0, 100), at("IL · Gasolina", 0, 122))
        )
    }

    @Test
    fun linesAreReadRowByRowWhateverTheOrderOfTheBlocks() {
        val lines = arrayOf(
            at("R$ 3,99", 300, 104), at("Gasolina comum", 0, 150), at("R$ 5,89", 300, 146), at("Etanol", 0, 100)
        )

        assertEquals(listOf("Etanol", "R$ 3,99", "Gasolina comum", "R$ 5,89"), textsOf(*lines))
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(3990)), Fuel.REGULAR to listOf(quote(5890))),
            readPrint(*lines)
        )
    }

    @Test
    fun namesAbovePricesAreMatchedByColumn() {
        assertEquals(
            mapOf(
                Fuel.PREMIUM to listOf(quote(5199)),
                Fuel.ETHANOL to listOf(quote(2699)),
                Fuel.DIESEL_S10 to listOf(quote(4699))
            ),
            readPrint(
                at("Aditivada", 50, 930, 190, 32), at("2$ 5,199", 30, 995, 183, 43),
                at("Etanol", 380, 929, 120, 32), at("R$ 2,699", 363, 994, 177, 47),
                at("Diesel S10", 670, 928, 210, 35), at("R$ 4,699", 678, 995, 192, 43)
            )
        )
    }

    @Test
    fun lineThatListsEveryFuelIsSplit() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4130)),
                Fuel.REGULAR to listOf(quote(5180)),
                Fuel.PREMIUM to listOf(quote(5380))
            ),
            readPrint(at("GAS 5,18 ETA 4,13 GAS ADT 5,38", 0, 100))
        )
    }

    @Test
    fun severalStationsBecomeOptions() {
        val reading = readPrint(
            at("GAS 5,18 ETA 4,13", 0, 100), at("Posto do Lago", 0, 140),
            at("GAS 5,29 ETA 4,25", 0, 200), at("Posto da Serra", 0, 240)
        )

        assertEquals(listOf(quote(4130), quote(4250)), reading[Fuel.ETHANOL])
        assertEquals(listOf(quote(5180), quote(5290)), reading[Fuel.REGULAR])
    }

    @Test
    fun lineWithSeveralFuelsAndSomethingElseGivesNoPrice() {
        listOf(
            "Média GAS 5.19 ETA 4.11 GAS ADT 5.45",
            "Preço médio Gasolina 5,19 Etanol 4,11",
            "GAS 5,18 ETA 4,13 GAS ADT 5,38 há 4 meses"
        ).forEach { assertEquals(it, nothing, readPrint(at(it, 0, 100))) }
    }

    @Test
    fun regularAndPromotionalPricesInOneLineStayTogether() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4290, promo = 4090))),
            readPrint(at("Etanol RS 4,29 por RS 4,09", 0, 100))
        )
    }

    @Test
    fun stationNameGluedToThePriceGivesNoPrice() {
        assertEquals(
            nothing,
            readPrint(
                at("Gasolina", 100, 100), at("Etanol", 400, 100),
                at("Auto Posto do Lago ... R$ 5,59/IL", 0, 300)
            )
        )
    }

    @Test
    fun tiltedTextWithoutReliablePositionsGivesNoPrice() {
        assertEquals(
            nothing,
            readPrint(
                at("Etanol", 0, 100, 200, 80), at("R$ 3,99", 20, 120, 200, 80),
                at("Gasolina", 40, 140, 200, 80), at("R$ 5,89", 60, 160, 200, 80)
            )
        )
    }

    @Test
    fun lineWithoutPositionIsIgnored() {
        assertEquals(nothing, readPrint(ScreenText("Etanol R$ 3,99")))
    }
}
