package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PriceQuote
import org.junit.Assert.assertEquals
import org.junit.Test

class DieselReadingTest {
    private val nothing = emptyMap<Fuel, List<PriceQuote>>()

    /** Uma linha por texto, com o preço à direita. Lida também sem posições, com o mesmo resultado. */
    private fun assertRead(expected: Map<Fuel, List<PriceQuote>>, vararg rows: Pair<String, String>) {
        val texts = rows.flatMapIndexed { row, (name, price) ->
            listOf(at(name, 0, 100 + row * 40), at(price, 400, 100 + row * 40))
        }.toTypedArray()
        assertEquals(expected, read(*texts))
        assertEquals(expected, readInOrder(*texts))
    }

    @Test
    fun namesOfTheTwoDiesels() {
        val s10 = listOf("DIESEL S10", "OLEO DIESEL S-10", "Óleo Diesel B S10", "Diesel S10 comum", "Diesel S10 aditivado")
        for (name in s10) assertRead(mapOf(Fuel.DIESEL_S10 to listOf(quote(6240))), name to "6,24")
        for (name in listOf("DIESEL S500", "Diesel S-500", "Diesel comum", "Diesel aditivado", "Diesel")) {
            assertRead(mapOf(Fuel.DIESEL to listOf(quote(6240))), name to "6,24")
        }
    }

    @Test
    fun dieselWithoutTheGradeIsTheCommonOneEvenBesideS10() {
        val both = mapOf(Fuel.DIESEL to listOf(quote(6090)), Fuel.DIESEL_S10 to listOf(quote(6290)))
        assertRead(both, "Diesel" to "6,09", "Diesel S10" to "6,29")
        assertRead(both, "Diesel S10" to "6,29", "Diesel" to "6,09")
        assertRead(both, "Diesel" to "6,09", "S10" to "6,29")
        assertRead(both, "S500" to "6,09", "S10" to "6,29")
    }

    @Test
    fun gradeAloneNeedsAnotherFuelInTheScreen() {
        assertRead(nothing, "S10" to "6,29")
        assertRead(nothing, "S10" to "6,29", "Café" to "4,50")
        assertEquals(nothing, readInOrder(at("S10", 0, 0), at("Comum", 0, 0), at("6,29", 0, 0)))
        assertRead(
            mapOf(Fuel.ETHANOL to listOf(quote(4090)), Fuel.DIESEL_S10 to listOf(quote(6290))),
            "Etanol" to "4,09", "S10" to "6,29"
        )
        assertRead(
            mapOf(Fuel.REGULAR to listOf(quote(5990)), Fuel.PREMIUM to listOf(quote(6190)), Fuel.DIESEL_S10 to listOf(quote(6290))),
            "Comum" to "5,99", "Aditivada" to "6,19", "S10" to "6,29"
        )
    }

    @Test
    fun textAboutTheTwoDieselsNamesNoPrice() {
        assertRead(nothing, "S10 e S500" to "6,29")
        assertRead(mapOf(Fuel.REGULAR to listOf(quote(5990))), "Gasolina" to "5,99", "Diesel S10 ou S500" to "6,29")
    }

    @Test
    fun additiveDieselAnswersOnlyWhereThereIsNoCommonOne() {
        assertRead(
            mapOf(Fuel.DIESEL_S10 to listOf(quote(6290))), "Diesel S10" to "6,29", "Diesel S10 Aditivado" to "6,49"
        )
        assertRead(
            mapOf(Fuel.DIESEL to listOf(quote(6090))), "Diesel aditivado" to "6,39", "Diesel comum" to "6,09"
        )
        assertRead(
            mapOf(Fuel.DIESEL_S10 to listOf(quote(6290)), Fuel.DIESEL to listOf(quote(6390))),
            "Diesel S10" to "6,29", "Diesel aditivado" to "6,39"
        )
    }

    @Test
    fun twoStationsWithTheSameDieselAreOptions() {
        assertRead(
            mapOf(Fuel.DIESEL_S10 to listOf(quote(6290), quote(6190))), "Diesel S10" to "6,29", "Diesel S10" to "6,19"
        )
    }

    @Test
    fun nameSplitInTwoTexts() {
        val s10 = mapOf(Fuel.DIESEL_S10 to listOf(quote(6290, 6190)))
        assertEquals(s10, readInOrder(at("Diesel", 0, 0), at("S10", 0, 0), at("6,29", 0, 0), at("6,19", 0, 0)))
        assertEquals(s10, read(at("Diesel", 0, 100), at("S10", 66, 100), at("6,29", 200, 100), at("6,19", 260, 100)))
        assertEquals(
            mapOf(Fuel.DIESEL_S10 to listOf(quote(6090))),
            readInOrder(
                at("Diesel S10", 0, 0), at("Aditivado", 0, 0), at("6,49", 0, 0),
                at("Diesel S10", 0, 0), at("Comum", 0, 0), at("6,09", 0, 0)
            )
        )
    }

    @Test
    fun headerOfTheTwoDieselsIsATable() {
        val table = arrayOf(
            at("Diesel S500", 0, 100), at("Diesel S10", 200, 100), at("6,09", 0, 130), at("6,29", 200, 130)
        )
        assertEquals(mapOf(Fuel.DIESEL to listOf(quote(6090)), Fuel.DIESEL_S10 to listOf(quote(6290))), read(*table))
        // Só pela ordem, os dois preços passariam por normal e promocional do S10.
        assertEquals(nothing, readInOrder(*table))
    }

    @Test
    fun dieselNextToOtherFuelsWithoutPricesIsNotGuessed() {
        assertEquals(
            nothing,
            readInOrder(at("Etanol", 0, 0), at("Diesel S10", 0, 0), at("4,09", 0, 0), at("6,29", 0, 0))
        )
    }

    @Test
    fun statementOfDieselIsNotAPriceList() {
        assertRead(nothing, "Diesel S10" to "R$ 250,00", "Diesel S10" to "R$ 6,29")
    }

    @Test
    fun otherProductsNamedAfterDieselAreStillDiscarded() {
        assertRead(nothing, "Biodiesel" to "6,29", "Arla 32" to "3,99", "GNV" to "4,59", "Querosene" to "7,99")
    }
}
