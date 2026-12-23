package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PriceQuote
import org.junit.Assert.assertEquals
import org.junit.Test

/** Listas que rolam: o que está na borda vem cortado, e o que passou dela, com a caixa invertida. */
class ClippedScreenTest {
    /** Nome do posto em cima, e embaixo o etanol e a gasolina em colunas. */
    private fun station(index: Int) = arrayOf(
        at("Posto $index", 0, index * 100),
        at("Etanol", 0, index * 100 + 28), at("4,${10 + index}", 0, index * 100 + 50),
        at("Gasolina", 200, index * 100 + 28), at("5,${70 + index}", 200, index * 100 + 50)
    )

    private fun list(top: Int, bottom: Int, count: Int = 12) = (0 until count).flatMap { station(it).toList() }
        .map { it.clippedTo(ScreenBox(0, top, 400, bottom)) }.toTypedArray()

    private fun stations(indexes: IntRange) = mapOf(
        Fuel.ETHANOL to indexes.map { quote(4100 + it * 10) }, Fuel.REGULAR to indexes.map { quote(5700 + it * 10) }
    )

    /** De um corte a outro, linha a linha: o posto da borda pode sair ou não, mas os inteiros sempre saem. */
    @Test
    fun wholeStationsAreReadWhateverTheScrollIs() {
        for (offset in 0 until 100) {
            val top = 300 + offset
            val bottom = top + 430
            val quotes = read(*list(top, bottom))
            val whole = (0 until 12).filter { it * 100 >= top && it * 100 + 70 <= bottom }
            val partial = (0 until 12).filter { it * 100 + 70 > top && it * 100 < bottom }
            for ((fuel, base) in listOf(Fuel.ETHANOL to 4100, Fuel.REGULAR to 5700)) {
                val found = quotes[fuel].orEmpty()
                val required = whole.map { quote(base + it * 10) }
                val allowed = partial.map { quote(base + it * 10) }
                assertEquals("corte em $top", required, found.filter { it in required })
                assertEquals("corte em $top", emptyList<PriceQuote>(), found - allowed.toSet())
            }
        }
    }

    @Test
    fun stationsOutOfTheScreenAreNotOptions() {
        assertEquals(stations(0..2), read(*list(0, 300)))
    }

    @Test
    fun aLabelWhosePriceIsBelowTheEdgeDoesNotUndoTheOthers() {
        // O nome do posto 3 aparece inteiro, ou só uma fatia dele; o preço, não.
        assertEquals(stations(0..2), read(*list(0, 349)))
        assertEquals(stations(0..2), read(*list(0, 334)))
    }

    @Test
    fun fixedFiltersDoNotNameThePricesThatRollUnderThem() {
        // O corte deixa os preços do posto 2 logo abaixo dos filtros, sem os nomes deles.
        val filters = arrayOf(at("Gasolina", 0, 220), at("Etanol", 200, 220))
        assertEquals(stations(3..5), read(*filters, *list(250, 600)))
    }

    @Test
    fun fixedHeaderNamesThePricesThatRollUnderIt() {
        val rows = (0 until 9).flatMap {
            listOf(at("Posto $it", 0, it * 40), at("4,${10 + it}", 150, it * 40), at("5,${70 + it}", 250, it * 40))
        }.map { it.clippedTo(ScreenBox(0, 130, 400, 290)) }
        val quotes = read(at("Etanol", 150, 100), at("Gasolina", 250, 100), *rows.toTypedArray())
        assertEquals(stations(4..6), quotes.mapValues { (_, all) -> all.filter { it in stations(4..6).values.flatten() } })
    }

    @Test
    fun theOnlyStationContinuesBelowTheFold() {
        val texts = arrayOf(
            at("Etanol", 0, 100), at("4,09", 200, 100), at("Gasolina", 0, 140), at("5,99", 200, 140),
            at("Aditivada", 0, 180), at("6,19", 200, 180), at("Diesel S10", 0, 220), at("6,29", 200, 220)
        )
        val expected = mapOf(
            Fuel.ETHANOL to listOf(quote(4090)), Fuel.REGULAR to listOf(quote(5990)),
            Fuel.PREMIUM to listOf(quote(6190)), Fuel.DIESEL_S10 to listOf(quote(6290))
        )
        for (bottom in listOf(130, 145, 165, 185, 210, 230, 300)) {
            val clipped = texts.map { it.clippedTo(ScreenBox(0, 0, 400, bottom)) }.toTypedArray()
            assertEquals("corte em $bottom", expected, read(*clipped))
        }
    }

    @Test
    fun fuelOfAnotherStationDoesNotCompleteTheOneInTheScreen() {
        val texts = arrayOf(
            at("Etanol", 0, 100), at("4,09", 200, 100), at("Gasolina", 0, 140), at("5,99", 200, 140),
            at("Etanol", 0, 300), at("3,99", 200, 300), at("Aditivada", 0, 340), at("6,19", 200, 340)
        ).map { it.clippedTo(ScreenBox(0, 0, 400, 200)) }.toTypedArray()
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(4090)), Fuel.REGULAR to listOf(quote(5990))), read(*texts))
    }

    @Test
    fun withoutAnyVisiblePriceOfATypeAllTheOthersAreOptions() {
        val texts = arrayOf(
            at("Etanol", 0, 100), at("4,09", 200, 100),
            at("Gasolina", 0, 300), at("5,99", 200, 300), at("Gasolina", 0, 340), at("5,89", 200, 340)
        ).map { it.clippedTo(ScreenBox(0, 0, 400, 200)) }.toTypedArray()
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090)), Fuel.REGULAR to listOf(quote(5990), quote(5890))), read(*texts)
        )
    }

    @Test
    fun cardsCutOnTheSides() {
        val cards = listOf("Comum" to "5,99", "Etanol" to "4,09", "Aditivada" to "6,19", "Diesel S10" to "6,29")
        for (scroll in 0..400 step 7) {
            val quotes = read(
                at("Postos perto", 0, 60),
                *cards.flatMapIndexed { index, (name, price) ->
                    val left = index * 150 - scroll
                    listOf(at(name, left, 100), at(price, left, 126)).map { it.clippedTo(ScreenBox(0, 0, 330, 400)) }
                }.toTypedArray()
            )
            val all = mapOf(
                Fuel.REGULAR to listOf(quote(5990)), Fuel.ETHANOL to listOf(quote(4090)),
                Fuel.PREMIUM to listOf(quote(6190)), Fuel.DIESEL_S10 to listOf(quote(6290))
            )
            assertEquals("rolagem de $scroll", all, quotes)
        }
    }

    /** Nome embaixo do preço, com um rótulo sobrando em cima e um preço embaixo: "Aditivada" não custa 6,29. */
    @Test
    fun aPriceLeftAtTheEndDoesNotTakeTheNameThatTheSpacingDenies() {
        assertEquals(
            emptyMap<Fuel, List<PriceQuote>>(),
            read(
                at("Gasolina", 0, 0), at("4,09", 0, 40), at("Etanol", 0, 64),
                at("6,19", 0, 104), at("Aditivada", 0, 128), at("6,29", 0, 168)
            )
        )
    }

    @Test
    fun aSliceIsNoticedEvenWithoutTheTextsOutOfTheScreen() {
        val texts = list(0, 334, count = 4).filter { text -> text.box?.isEmpty == false }.toTypedArray()
        assertEquals(stations(0..2), read(*texts))
    }

    /** "Gasolina Aditivada" rolou para fora, e os dois preços dela ficaram: não são do etanol do posto seguinte. */
    @Test
    fun bothPricesOfANameAboveTheEdgeAreCutOff() {
        val texts = arrayOf(
            at("Gasolina Aditivada", 0, 60), at("6,26", 0, 100), at("6,06", 0, 125),
            at("Posto B", 0, 165), at("Etanol", 0, 190), at("4,27", 0, 215),
            at("Diesel S10", 0, 260), at("6,31", 0, 285)
        ).map { it.clippedTo(ScreenBox(0, 90, 400, 250)) }
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4270)))
        assertEquals(expected, read(*texts.toTypedArray()).filterKeys { it == Fuel.ETHANOL })
        assertEquals(null, read(*texts.toTypedArray())[Fuel.REGULAR])
        // A lista pode não informar o que saiu por cima, ou não informar nada do que saiu.
        val withoutTop = texts.drop(1)
        assertEquals(expected, read(*withoutTop.toTypedArray()).filterKeys { it == Fuel.ETHANOL })
        val visible = texts.filter { it.box?.isEmpty == false }
        assertEquals(expected, read(*visible.toTypedArray()))
    }

    /** Duas colunas com o nome embaixo: a linha do promocional do etanol cruza o nome da gasolina ao lado. */
    @Test
    fun promotionalPriceDoesNotTakeTheNameOfTheNextColumn() {
        val texts = (0..2).flatMap { index ->
            val top = index * 237
            listOf(
                at("Posto", 0, top), at("3,5${index}1", 0, top + 41), at("3,3${index}1", 0, top + 66),
                at("Etanol", 0, top + 91), at("5,5${index}1", 200, top + 41), at("Gasolina comum", 200, top + 66),
                at("6,0${index}1", 0, top + 123), at("5,8${index}1", 0, top + 148), at("Aditivada", 0, top + 173)
            )
        }.map { it.clippedTo(ScreenBox(0, 100, 400, 324)) }
        val regular = read(*texts.toTypedArray())[Fuel.REGULAR].orEmpty()
        assertEquals(emptyList<PriceQuote>(), regular - setOf(quote(5501), quote(5511), quote(5521)))
    }
}
