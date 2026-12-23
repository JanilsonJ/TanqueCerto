package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import org.junit.Assert.assertEquals
import org.junit.Test

/** Um teste por desenho de tela que a leitura pela ordem não resolve, ou resolve por sorte. */
class PositionReadingTest {
    private val threeFuels = mapOf(
        Fuel.ETHANOL to listOf(quote(4090)),
        Fuel.REGULAR to listOf(quote(5990)),
        Fuel.PREMIUM to listOf(quote(6190))
    )
    private val twoFuels = threeFuels - Fuel.PREMIUM

    // Linha

    @Test
    fun namesOnTheLeftAndPricesOnTheRightEdge() {
        assertEquals(
            threeFuels,
            read(
                at("Etanol", 16, 100), at("R$ 4,09", 330, 100),
                at("Gasolina comum", 16, 140), at("R$ 5,99", 330, 140),
                at("Gasolina aditivada", 16, 180), at("R$ 6,19", 330, 180)
            )
        )
    }

    @Test
    fun namesAndPricesInSeparateColumnsOfTheTree() {
        assertEquals(
            threeFuels,
            read(
                at("Etanol", 16, 100), at("Gasolina comum", 16, 140), at("Gasolina aditivada", 16, 180),
                at("R$ 4,09", 330, 100), at("R$ 5,99", 330, 140), at("R$ 6,19", 330, 180)
            )
        )
    }

    @Test
    fun priceOnTheLeftOfTheName() {
        assertEquals(
            threeFuels,
            read(
                at("4,09", 16, 100), at("Etanol", 120, 100),
                at("5,99", 16, 140), at("Gasolina comum", 120, 140),
                at("6,19", 16, 180), at("Aditivada", 120, 180)
            )
        )
    }

    @Test
    fun priceDeclaredFirstInTheTreeButShownOnTheRight() {
        assertEquals(
            twoFuels,
            read(
                at("4,09", 330, 100), at("Etanol", 16, 100),
                at("5,99", 330, 140), at("Gasolina comum", 16, 140)
            )
        )
    }

    @Test
    fun threeNamesAndPricesInOneRowAreReadInTheOnlyDirectionThatFits() {
        assertEquals(
            twoFuels,
            read(at("Etanol", 0, 100), at("4,09", 80, 100), at("Gasolina", 140, 100), at("5,99", 240, 100))
        )
        assertEquals(
            twoFuels,
            read(at("4,09", 0, 100), at("Etanol", 60, 100), at("5,99", 140, 100), at("Gasolina", 200, 100))
        )
    }

    @Test
    fun cardNextToAnotherKeepsItsPriceEvenWhenTheNeighborNameIsCloser() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4090), quote(3990)),
                Fuel.REGULAR to listOf(quote(5990), quote(5790))
            ),
            read(
                at("Posto A", 0, 60), at("Etanol", 0, 100), at("4,09", 150, 100),
                at("Gasolina", 0, 140), at("5,99", 150, 140),
                at("Posto B", 210, 60), at("Etanol", 210, 100), at("3,99", 360, 100),
                at("Gasolina", 210, 140), at("5,79", 360, 140)
            )
        )
    }

    @Test
    fun subtitleUnderTheNameDoesNotHideIt() {
        assertEquals(
            twoFuels,
            read(
                at("Gasolina", 16, 100), at("Posto conferido", 16, 124, height = 14), at("R$ 5,99/L", 300, 108),
                at("Etanol", 16, 160), at("Posto conferido", 16, 184, height = 14), at("R$ 4,09/L", 300, 168)
            )
        )
    }

    @Test
    fun normalAndPromotionalColumns() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670)), Fuel.PREMIUM to listOf(quote(6840, 5770))),
            read(
                at("Normal", 200, 60), at("Promocional", 300, 60),
                at("Etanol", 16, 100), at("4,44", 200, 100), at("3,67", 300, 100),
                at("Aditivada", 16, 140), at("6,84", 200, 140), at("5,77", 300, 140)
            )
        )
    }

    // Coluna

    @Test
    fun nameAbovePriceInAList() {
        assertEquals(
            twoFuels,
            read(
                at("Etanol", 16, 100), at("R$ 4,09", 16, 124), at("Gasolina comum", 16, 170), at("R$ 5,99", 16, 194)
            )
        )
    }

    @Test
    fun priceAboveItsNameEvenWhenEverythingIsEvenlySpaced() {
        assertEquals(
            threeFuels,
            read(
                at("4,09", 16, 100), at("Etanol", 16, 130), at("5,99", 16, 160),
                at("Gasolina", 16, 190), at("6,19", 16, 220), at("Aditivada", 16, 250)
            )
        )
    }

    @Test
    fun normalAndPromotionalStackedBetweenTwoNames() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670)), Fuel.REGULAR to listOf(quote(6570, 5770))),
            read(
                at("Etanol", 16, 100), at("4,44", 16, 124), at("3,67", 16, 148),
                at("Gasolina", 16, 176), at("6,57", 16, 200), at("5,77", 16, 224)
            )
        )
    }

    @Test
    fun cardsSideBySideWithTheTreeInRows() {
        assertEquals(
            threeFuels,
            read(
                at("Etanol", 10, 100), at("Comum", 130, 100), at("Aditivada", 250, 100),
                at("R$ 4,09", 10, 126), at("R$ 5,99", 130, 126), at("R$ 6,19", 250, 126)
            )
        )
    }

    @Test
    fun cardsSideBySideWithThePriceOnTop() {
        assertEquals(
            twoFuels,
            read(at("4,09", 10, 100), at("Etanol", 10, 126), at("5,99", 200, 100), at("Gasolina", 200, 126))
        )
    }

    @Test
    fun gridOfCardsWithDieselAmongThem() {
        assertEquals(
            threeFuels + (Fuel.DIESEL_S10 to listOf(quote(6490))),
            read(
                at("Etanol", 10, 100), at("Diesel S10", 200, 100), at("4,09", 10, 126), at("6,49", 200, 126),
                at("Gasolina", 10, 190), at("Aditivada", 200, 190), at("5,99", 10, 216), at("6,19", 200, 216)
            )
        )
    }

    @Test
    fun tableOfStationsWithFuelsInTheHeader() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090), quote(3990)), Fuel.REGULAR to listOf(quote(5990), quote(5890))),
            read(
                at("Etanol", 150, 100), at("Gasolina", 250, 100),
                at("Posto A", 0, 140), at("4,09", 150, 140), at("5,99", 250, 140),
                at("Posto B", 0, 180), at("3,99", 150, 180), at("5,89", 250, 180)
            )
        )
    }

    @Test
    fun singleFuelInTheHeaderOfAListOfStationsBecomesAChoice() {
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(5290), quote(5390), quote(5490))),
            read(
                at("100 postos", 10, 100), at("GASOLINA COMUM", 250, 100),
                at("Posto A", 10, 150), at("R$ 5,29", 300, 150), at("1 dia atrás", 290, 174),
                at("Posto B", 10, 230), at("R$ 5,39", 300, 230), at("1 dia atrás", 290, 254),
                at("Posto C", 10, 310), at("R$ 5,49", 300, 310), at("2 dias atrás", 290, 334)
            )
        )
    }

    // Textos em pedaços

    @Test
    fun priceSplitInNeighborTexts() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4099)))
        assertEquals(
            expected,
            read(at("Etanol", 0, 100), at("4,", 100, 100), at("09", 120, 100), at("9", 141, 98, height = 10))
        )
        assertEquals(
            expected,
            read(at("Etanol", 0, 100), at("R$ 4", 100, 100), at(",09", 141, 100), at("9", 172, 98, height = 10))
        )
    }

    @Test
    fun splitPriceIsNotGuessed() {
        // Sem posição, sem a vírgula ou longe demais, pode ser qualquer coisa.
        val nothing = emptyMap<Fuel, Any>()
        assertEquals(nothing, readInOrder(at("Etanol", 0, 100), at("4,", 100, 100), at("09", 120, 100)))
        assertEquals(nothing, read(at("Etanol", 0, 100), at("4", 100, 100), at("09", 111, 100)))
        assertEquals(nothing, read(at("Etanol", 0, 100), at("4,", 100, 100), at("09", 200, 100)))
        // "1" e "4,09" não são 14,09. E, com um texto desconhecido no meio, o preço não é do etanol.
        assertEquals(nothing, read(at("Etanol", 0, 100), at("1", 100, 100), at("4,09", 111, 100)))
    }

    @Test
    fun nameSplitInNeighborTexts() {
        assertEquals(
            mapOf(Fuel.PREMIUM to listOf(quote(6190)), Fuel.ETHANOL to listOf(quote(4090))),
            read(
                at("Gasolina", 0, 100), at("Aditivada", 85, 100), at("6,19", 300, 100),
                at("Etanol", 0, 140), at("Comum", 0, 162), at("4,09", 300, 151)
            )
        )
    }

    @Test
    fun namesOfAListAreNotJoined() {
        assertEquals(
            twoFuels,
            read(at("Etanol", 0, 100), at("Comum", 0, 124), at("4,09", 300, 100), at("5,99", 300, 124))
        )
    }

    @Test
    fun shortNamesAreReadOnlyWhenBothAreOnTheScreen() {
        assertEquals(
            threeFuels, read(at("GAS 5,99", 0, 100), at("ETA 4,09", 100, 100), at("GAS ADT 6,19", 200, 100))
        )
        assertEquals(emptyMap<Fuel, Any>(), read(at("GÁS 5,99", 0, 100), at("Etanol", 100, 100)))
    }

    /** O cartão sem preço deixa um rótulo sobrando, e os nomes da linha de baixo parecem outro cabeçalho. */
    @Test
    fun gridWithACardWithoutPriceKeepsTheOthers() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4090, 3920)), Fuel.REGULAR to listOf(quote(5990, 5710)))
        for (cards in listOf("GNV" to "Diesel S10", "Aditivada" to "GNV", "Diesel S500" to "GNV")) {
            for (gap in listOf(16, 25, 40)) {
                val below = 168 + gap
                assertEquals(
                    "$cards a $gap",
                    expected,
                    read(
                        at("Etanol", 10, 100), at("4,09", 10, 124), at("3,92", 10, 148),
                        at("Gasolina comum", 270, 100), at("5,99", 270, 124), at("5,71", 270, 148),
                        at(cards.first, 10, below), at("Indisponível", 10, below + 24),
                        at(cards.second, 270, below), at("Indisponível", 270, below + 24)
                    )
                )
            }
        }
    }

    @Test
    fun brandedGasolines() {
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6090)), Fuel.PREMIUM to listOf(quote(6290))),
            read(at("Gasolina Original", 0, 100), at("6,09", 300, 100), at("Gasolina Ipimax", 0, 140), at("6,29", 300, 140))
        )
        // Em dois textos distantes, só a ordem junta o nome, e "Ipimax" sozinho não diz o combustível.
        assertEquals(emptyMap<Fuel, Any>(), readInOrder(at("Gasolina", 0, 0), at("Ipimax", 0, 0), at("6,29", 0, 0)))
    }
}
