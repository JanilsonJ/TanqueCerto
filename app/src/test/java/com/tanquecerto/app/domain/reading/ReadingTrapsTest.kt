package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import org.junit.Assert.assertEquals
import org.junit.Test

/** Números com cara de preço que não são o preço do litro. Onde não há certeza, nada é lido. */
class ReadingTrapsTest {
    private val nothing = emptyMap<Fuel, Any>()
    private val regular = mapOf(Fuel.REGULAR to listOf(quote(5990)))

    @Test
    fun discountNextToThePrice() {
        assertEquals(regular, read(at("Gasolina", 0, 100), at("5,99", 200, 100), at("R$ 0,20 de desconto", 260, 100)))
        assertEquals(
            regular,
            read(at("Gasolina", 0, 100), at("R$ 5,99", 0, 124), at("Desconto por litro", 0, 160), at("R$ 1,07", 200, 160))
        )
    }

    @Test
    fun couponSplitInTwoTexts() {
        val coupon = arrayOf(
            at("Gasolina", 0, 100), at("5,99", 200, 100), at("R$ 5,00", 0, 140), at("de desconto", 80, 140)
        )
        assertEquals(regular, read(*coupon))
        assertEquals(regular, readInOrder(*coupon))
    }

    @Test
    fun signedCreditIsNotAPrice() {
        val credit = arrayOf(at("Gasolina", 0, 100), at("R$ 5,99", 200, 100), at("+ R$ 5,60", 200, 124))
        assertEquals(regular, read(*credit))
        assertEquals(regular, readInOrder(*credit))
    }

    @Test
    fun distanceAndTotal() {
        assertEquals(
            regular,
            read(
                at("Gasolina", 0, 100), at("5,99", 200, 100), at("1,7 km", 260, 100),
                at("Total", 0, 140), at("12,00", 200, 140)
            )
        )
        assertEquals(nothing, readInOrder(at("Gasolina", 0, 100), at("Total", 0, 140), at("12,00", 200, 140)))
    }

    @Test
    fun priceOfAnotherProduct() {
        val sameRow = arrayOf(at("Gasolina", 0, 100), at("5,99", 90, 100), at("Café", 200, 100), at("4,50", 250, 100))
        assertEquals(regular, read(*sameRow))
        // O combustível está sem preço: o do café não vira o dele.
        assertEquals(nothing, read(at("Gasolina", 0, 100), at("Café", 200, 100), at("4,50", 250, 100)))
        assertEquals(nothing, read(at("Gasolina", 0, 100), at("Café", 0, 140), at("4,50", 250, 140)))
    }

    @Test
    fun timeOfTheUpdate() {
        assertEquals(
            regular,
            read(at("Gasolina", 0, 100), at("5,99", 200, 100), at("Atualizado às", 0, 124), at("8.45", 140, 124))
        )
        assertEquals(regular, readInOrder(at("Gasolina", 0, 0), at("Atualizado às", 0, 0), at("8.45", 0, 0), at("5.99", 0, 0)))
        // Com os preços da tela em vírgula, o ponto denuncia a hora.
        assertEquals(regular, readInOrder(at("Gasolina", 0, 0), at("8.45", 0, 0), at("5,99", 0, 0)))
    }

    @Test
    fun loneNumberWithADotIsStillAPrice() {
        // "4.44" é como o app conferido escreve. Sozinho, "8.45" não se distingue disso.
        assertEquals(mapOf(Fuel.REGULAR to listOf(quote(8450))), readInOrder(at("Gasolina", 0, 0), at("8.45", 0, 0)))
    }

    @Test
    fun filtersAboveALooseListOfStations() {
        val chips = arrayOf(at("Etanol", 0, 100), at("Gasolina", 100, 100), at("Aditivada", 220, 100))
        assertEquals(
            nothing,
            read(*chips, at("Posto Avenida", 0, 150), at("5,89", 230, 150), at("Posto Central", 0, 190), at("5,99", 230, 190))
        )
    }

    @Test
    fun filtersAboveNormalAndPromotionalPricesOfAnotherFuel() {
        // Dois filtros, dois preços por posto: parece tabela, mas o etanol sairia mais caro.
        assertEquals(
            nothing,
            read(
                at("Etanol", 150, 100), at("Gasolina", 250, 100),
                at("Posto A", 0, 140), at("5,89", 150, 140), at("5,49", 250, 140)
            )
        )
    }

    @Test
    fun priceBetweenTwoNamesWithoutAnyOtherClue() {
        assertEquals(nothing, read(at("Etanol", 0, 100), at("4,09", 80, 100), at("Gasolina", 140, 100)))
    }

    @Test
    fun headerWithAColumnWithoutPrices() {
        assertEquals(
            nothing,
            read(
                at("Comum", 100, 100), at("Aditivada", 200, 100), at("Premium", 320, 100),
                at("5,99", 150, 140), at("6,19", 260, 140)
            )
        )
    }

    @Test
    fun chartAxisUnderTheFuelName() {
        val chart = arrayOf(
            at("Histórico · Gasolina", 16, 100), at("6,36", 0, 150), at("6,07", 0, 200), at("5,79", 0, 250)
        )
        assertEquals(nothing, read(*chart))
        assertEquals(nothing, readInOrder(*chart))
    }

    @Test
    fun averagesAreNotTheStationPrice() {
        val average = arrayOf(at("Preço médio da gasolina", 0, 100), at("R$ 6,38", 0, 130))
        assertEquals(nothing, read(*average))
        assertEquals(nothing, readInOrder(*average))
    }

    @Test
    fun statementOfPurchases() {
        val statement = arrayOf(
            at("Etanol", 0, 100), at("R$ 47,80", 300, 100),
            at("Gasolina comum", 0, 150), at("R$ 5,19", 300, 150),
            at("Etanol", 0, 200), at("R$ 4,78", 300, 200)
        )
        assertEquals(nothing, read(*statement))
        assertEquals(nothing, readInOrder(*statement))
    }

    @Test
    fun statementWithTheAmountsInAnotherColumnOfTheTree() {
        assertEquals(
            nothing,
            read(
                at("Gasolina comum", 0, 100), at("Etanol", 0, 150),
                at("R$ 5,19", 300, 100), at("R$ 47,80", 300, 150)
            )
        )
    }

    @Test
    fun sameFuelWithValuesTooFarApart() {
        assertEquals(
            nothing,
            readInOrder(
                at("Etanol", 0, 0), at("R$ 4,78", 0, 0), at("Gasolina", 0, 0), at("R$ 5,19", 0, 0),
                at("Etanol", 0, 0), at("R$ 12,40", 0, 0)
            )
        )
    }

    @Test
    fun valuesTooFarApartInTheSameQuote() {
        assertEquals(nothing, readInOrder(at("Gasolina", 0, 0), at("5,99", 0, 0), at("3,50", 0, 0)))
    }

    @Test
    fun singleLettersAreNotFuelNames() {
        assertEquals(
            nothing,
            read(
                at("G", 0, 100), at("R$ 3,99", 20, 100), at("D", 0, 124), at("R$ 4,49", 20, 124),
                at("E", 0, 148), at("R$ 2,49", 20, 148)
            )
        )
    }

    @Test
    fun promotionalPriceAlignedWithTheNextNameStaysInItsRow() {
        // O 5,50 é do GNV, mas "GNV" é curto e só "Gasolina comum", na linha seguinte, chega até ele.
        assertEquals(
            mapOf(Fuel.PREMIUM to listOf(quote(5600, 5360)), Fuel.REGULAR to listOf(quote(5830, 5620))),
            read(
                at("5,60", 16, 69), at("5,36", 76, 69), at("Aditivada", 16, 94),
                at("5,71", 16, 138), at("5,50", 76, 138), at("GNV", 16, 163),
                at("5,83", 16, 207), at("5,62", 76, 207), at("Gasolina comum", 16, 232)
            )
        )
    }

    @Test
    fun priceOfAnotherProductFollowsTheDirectionOfTheList() {
        // O nome fica à direita do preço, e a aditivada está sem preço: o 6,50 é do café.
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(5940))),
            read(
                at("5,94", 10, 100), at("Gasolina", 160, 100), at("Aditivada", 160, 140),
                at("6,50", 10, 180), at("Café", 160, 180)
            )
        )
    }

    @Test
    fun oppositeDirectionsInTheSameScreenProveNothing() {
        assertEquals(
            nothing,
            read(
                at("5,61", 16, 80), at("Aditivada", 16, 105), at("Gasolina comum", 16, 210),
                at("6,50", 16, 235), at("Café", 16, 260)
            )
        )
    }

    @Test
    fun inOrderNamesAfterPricesAreNotReadEvenIfAnotherProductComesLast() {
        assertEquals(
            nothing,
            readInOrder(
                at("3,55", 0, 0), at("Etanol", 0, 0), at("5,84", 0, 0), at("Gasolina", 0, 0), at("Café", 0, 0), at("6,50", 0, 0)
            )
        )
    }

    @Test
    fun ethanolDearerThanGasolineMeansSwappedPrices() {
        assertEquals(nothing, readInOrder(at("Etanol", 0, 0), at("5,99", 0, 0), at("Gasolina", 0, 0), at("4,59", 0, 0)))
    }

    @Test
    fun valueBetweenAFuelWithoutPriceAndAnotherProduct() {
        // Nada mais mostra se o nome vem em cima ou embaixo, e outro combustível está sem preço.
        assertEquals(
            nothing,
            read(at("Gasolina", 0, 100), at("Etanol", 0, 180), at("6,50", 0, 210), at("Café", 0, 240))
        )
        // O valor não está alinhado com rótulo nenhum, e está na linha do café.
        assertEquals(nothing, read(at("Etanol", 160, 100), at("6,50", 10, 145), at("Café", 160, 145)))
    }

    @Test
    fun textUnderThePriceDoesNotTakeItFromTheFuel() {
        assertEquals(regular, read(at("Gasolina", 0, 100), at("5,99", 0, 130), at("Rua tal", 0, 160)))
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090)), Fuel.REGULAR to listOf(quote(5990))),
            read(
                at("Etanol", 0, 100), at("4,09", 0, 130), at("Rua tal", 0, 155),
                at("Gasolina", 0, 200), at("5,99", 0, 230), at("Rua tal", 0, 255), at("Aditivada", 0, 300)
            )
        )
    }
}
