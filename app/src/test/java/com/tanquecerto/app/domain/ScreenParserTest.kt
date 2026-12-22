package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.reading.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenParserTest {
    private fun parse(vararg lines: String) = ScreenParser.parse(lines.map(::ScreenText)).quotes

    @Test
    fun qualifierAfterDieselDoesNotBecomeGasoline() {
        val quotes = parse("Gasolina", "5,99", "Diesel S10", "Aditivado", "5,49", "Diesel S10", "Comum", "6,12")

        // O S10 aditivado não é outra oferta do comum.
        assertEquals(mapOf(Fuel.REGULAR to listOf(quote(5990)), Fuel.DIESEL_S10 to listOf(quote(6120))), quotes)
    }

    @Test
    fun s10WithoutTheWordDieselIsDiscarded() {
        assertNothingRead("S10 Comum", "6,12")
    }

    @Test
    fun discountAmountIsNotTheFuelPrice() {
        val quotes = parse("Gasolina Comum", "Desconto por litro", "R$ 1,07", "R$ 5,99", "Etanol", "4,29")

        assertEquals(listOf(quote(5990)), quotes[Fuel.REGULAR])
    }

    @Test
    fun cashbackOnAFuelOpensNoQuote() {
        val quotes = parse("Cashback na gasolina", "R$ 2,00", "Etanol", "4,29", "Gasolina comum", "5,99")

        assertEquals(listOf(quote(5990)), quotes[Fuel.REGULAR])
        assertEquals(listOf(quote(4290)), quotes[Fuel.ETHANOL])
    }

    @Test
    fun amountFarBelowTheOtherIsNotAPromotionalPrice() {
        val quotes = parse("Gasolina", "R$ 5,99", "- R$ 1,07")

        assertEquals(listOf(quote(5990)), quotes[Fuel.REGULAR])
    }

    @Test
    fun brandedGasolineIsNotTheRegularOne() {
        val quotes = parse("Gasolina V-Power", "6,49", "Gasolina Podium", "7,49", "Gasolina Comum", "5,99")

        assertEquals(listOf(quote(5990)), quotes[Fuel.REGULAR])
        assertEquals(listOf(quote(6490), quote(7490)), quotes[Fuel.PREMIUM])
    }

    @Test
    fun paymentConditionKeepsThePrice() {
        val quotes = parse("Etanol", "R$ 3,99 à vista", "Gasolina", "R$ 5,99 no Pix")

        assertEquals(listOf(quote(3990)), quotes[Fuel.ETHANOL])
        assertEquals(listOf(quote(5990)), quotes[Fuel.REGULAR])
    }

    @Test
    fun productsNamedLikeFuelAreIgnored() {
        assertNothingRead("Clube Premium", "R$ 9,90", "Álcool em gel 70%", "R$ 9,90")
    }

    @Test
    fun tableHeaderWithPricesAfterItReadsNothing() {
        assertNothingRead("Etanol", "Gasolina Comum", "Gasolina Aditivada", "3,99", "5,99", "6,19")
    }

    @Test
    fun filtersFollowedByALooseListReadNothing() {
        assertNothingRead("Etanol", "Gasolina Comum", "Gasolina Aditivada", "Posto Avenida", "5,89")
    }

    @Test
    fun filtersDoNotHideTheListBelowThem() {
        val quotes = parse(
            "Etanol", "Gasolina Comum", "Gasolina Aditivada",
            "Etanol comum", "4,44", "3,67", "Gasolina aditivada", "6,84", "5,77"
        )

        assertEquals(listOf(quote(4440, 3670)), quotes[Fuel.ETHANOL])
        assertEquals(listOf(quote(6840, 5770)), quotes[Fuel.PREMIUM])
    }

    @Test
    fun unavailableEthanolKeepsTheGasolinePrices() {
        val quotes = parse("Etanol", "Indisponível", "Gasolina", "5,99", "4,99")

        assertEquals(listOf(quote(5990, 4990)), quotes[Fuel.REGULAR])
    }

    private fun quote(regular: Int, promo: Int? = null) =
        PriceQuote(PricePerLiter(regular), promo?.let(::PricePerLiter))

    private fun assertNothingRead(vararg lines: String) {
        val reading = ScreenParser.parse(lines.map(::ScreenText))
        assertTrue("Lido de ${lines.toList()}: ${reading.quotes}", reading.quotes.values.all { it.isEmpty() })
    }

    // Tabela "Defeitos do leitor atual"

    @Test
    fun premiumWithoutTheWordGasolineDoesNotReplaceRegular() {
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6190)), Fuel.PREMIUM to listOf(quote(6390))),
            parse("Gasolina comum", "6,19", "Aditivada", "6,39")
        )
    }

    @Test
    fun couponIsNotAPrice() {
        assertNothingRead("Ganhe R$ 20,00 de desconto")
        assertNothingRead("Gasolina", "Ganhe R$ 5,00 de desconto")
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6190))),
            parse("Gasolina", "6,19", "Ganhe R$ 5,00 de desconto")
        )
    }

    @Test
    fun distanceAndTotalDoNotBecomeGasolinePrice() {
        val expected = mapOf(Fuel.REGULAR to listOf(quote(6190)))

        assertEquals(expected, parse("Gasolina", "6,19", "1,25 km"))
        assertEquals(expected, parse("Gasolina", "6,19", "Total R$ 150,00"))
        assertEquals(expected, parse("Gasolina", "6,19", "Total R$ 12,00"))
        assertNothingRead("Gasolina", "1,25 km")
        assertNothingRead("Gasolina", "Total R$ 12,00")
    }

    @Test
    fun naturalGasIsDiscardedAfterEthanol() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4090)))

        assertEquals(expected, parse("Etanol", "4,09", "GNV", "4,99"))
        assertEquals(expected, parse("Etanol", "4,09", "Gás Natural", "4,99"))
        assertNothingRead("Etanol", "GNV", "4,99")
    }

    @Test
    fun thirdDecimalIsKeptWithAndWithoutCurrency() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4199)))

        assertEquals(expected, parse("Etanol", "R$ 4,199"))
        assertEquals(expected, parse("Etanol", "4,199"))
        assertEquals(expected, parse("Etanol", "4.199"))
        assertEquals(expected, parse("Etanol", "4,19⁹"))
    }

    @Test
    fun twoStationsKeepBothQuotesInScreenOrder() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090), quote(3990))),
            parse("Posto A", "Etanol", "4,09", "Posto B", "Etanol", "3,99")
        )
    }

    @Test
    fun regularAndPromotionalPricesAreBothKept() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670)))

        assertEquals(expected, parse("Etanol", "4,44", "3,67"))
        assertEquals(expected, parse("Etanol", "3,67", "4,44"))
    }

    // Textos reais

    @Test
    fun firstRealStation() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4440, 3670)),
                Fuel.PREMIUM to listOf(quote(6840, 5770)),
                Fuel.DIESEL_S10 to listOf(quote(6240, 6120))
            ),
            parse(
                "ETANOL COMUM", "4.44", "3.67", "OLEO DIESEL S-10", "6.24", "6.12",
                "GASOLINA ADITIVADA", "6.84", "5.77"
            )
        )
    }

    @Test
    fun secondRealStation() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(3970, 3670)),
                Fuel.REGULAR to listOf(quote(6570, 5770))
            ),
            parse("ETANOL HIDRATADO COMUM", "3.97", "3.67", "GASOLINA C COMUM", "6.57", "5.77")
        )
    }

    @Test
    fun distanceInStationListIsNotAPrice() {
        assertNothingRead("1.7 km")
        assertNothingRead("Gasolina", "1.7 km")
    }

    // Rótulos

    @Test
    fun labelOrderDecidesTheFuel() {
        val price = listOf(quote(4090))

        assertEquals(mapOf(Fuel.ETHANOL to price), parse("Etanol comum", "4,09"))
        assertEquals(mapOf(Fuel.ETHANOL to price), parse("Etanol aditivado", "4,09"))
        assertEquals(mapOf(Fuel.ETHANOL to price), parse("ÁLCOOL", "4,09"))
        assertEquals(mapOf(Fuel.REGULAR to price), parse("Gasolina C comum", "4,09"))
        assertEquals(mapOf(Fuel.REGULAR to price), parse("Regular", "4,09"))
        assertEquals(mapOf(Fuel.PREMIUM to price), parse("Gasolina Premium", "4,09"))
        assertEquals(mapOf(Fuel.PREMIUM to price), parse("Gasolina adit.", "4,09"))
    }

    @Test
    fun unsupportedFuelsDiscardTheFollowingPrices() {
        for (label in listOf("GNV", "Gás natural", "Biodiesel", "Arla 32", "Querosene")) {
            assertNothingRead("Gasolina", label, "6,24")
        }
    }

    @Test
    fun wordsThatOnlyResembleLabelsAreNotLabels() {
        assertNothingRead("Preço irregular", "4,09")
        assertNothingRead("Aditivo para radiador", "9,90")
        assertNothingRead("Bebida alcoolica", "9,90")
    }

    @Test
    fun qualifierSplitFromEthanolStaysEthanol() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4090)))

        assertEquals(expected, parse("Etanol", "Comum", "4,09"))
        assertEquals(expected, parse("Etanol", "Hidratado", "Comum", "4,09"))
        assertEquals(expected, parse("Etanol", "Aditivado", "4,09"))
    }

    @Test
    fun bareLabelAfterEthanolWithoutPriceIsGasoline() {
        assertEquals(
            mapOf(Fuel.PREMIUM to listOf(quote(6390))),
            parse("Etanol", "Aditivada", "6,39")
        )
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6190))),
            parse("Etanol", "Indisponível", "Comum", "6,19")
        )
    }

    @Test
    fun textNamingTwoFuelsIsNotTrusted() {
        assertNothingRead("Etanol R$ 4,09 Gasolina R$ 6,19")
        assertNothingRead("Gasolina comum 6,19 aditivada 6,39")
        assertNothingRead("Etanol ou gasolina?", "4,09")
    }

    // Texto de preço

    @Test
    fun labelAndPriceInTheSameText() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4190)),
                Fuel.REGULAR to listOf(quote(6090)),
                Fuel.PREMIUM to listOf(quote(6290))
            ),
            parse("Etanol: R$ 4,19", "Gasolina comum R$ 6,09", "Gasolina aditivada - 6,29")
        )
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670))), parse("Etanol\n4.44\n3.67"))
    }

    @Test
    fun brazilianCurrencyWithLabelsOnAndAboveThePrice() {
        assertEquals(
            mapOf(
                Fuel.ETHANOL to listOf(quote(4190)),
                Fuel.REGULAR to listOf(quote(6090)),
                Fuel.PREMIUM to listOf(quote(6290))
            ),
            parse("Etanol", "R$ 4,19", "Gasolina comum R$ 6,09", "Gasolina aditivada 6,29")
        )
    }

    @Test
    fun priceWordsAreAccepted() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4090)))
        val variants = listOf(
            "R$ 4,09/L", "R$ 4,09/Lt", "R$4,09 / litro", "R$ 4,09 o litro", "a partir de R$ 4,09",
            "Por R$ 4,09 no app", "R$\u00a04,09"
        )

        for (variant in variants) assertEquals(variant, expected, parse("Etanol", variant))
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670))),
            parse("Etanol", "de R$ 4,44 por R$ 3,67")
        )
    }

    @Test
    fun separateNormalAndPromotionalCaptionsKeepTheQuoteOpen() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670))),
            parse("Etanol", "Normal", "R$", "4,44", "Preço promocional", "R$", "3,67")
        )
    }

    @Test
    fun otherTextsAreNotPrices() {
        val variants = listOf(
            "13,30 km/L", "10,00 L", "10,00 litros", "-R$ 1,50", "+ R$ 1,50", "1,50%",
            "US$ 4,09", "Atualizado às 8.45", "8h45", "20/12", "4,1", "R$ 4", "4,0999", "1.234,56"
        )

        for (variant in variants) assertNothingRead("Etanol", variant)
    }

    @Test
    fun onlyPricesBetweenOneAndFifteenReaisAreAccepted() {
        assertNothingRead("Etanol", "0,99")
        assertNothingRead("Etanol", "15,01")
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(1000))), parse("Etanol", "1,00"))
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(15000))), parse("Etanol", "15,00"))
    }

    @Test
    fun priceBeforeAnyLabelIsIgnored() {
        assertNothingRead("R$ 4,09", "Etanol")
        assertNothingRead("Posto Central", "4,09", "6,19")
    }

    // Agrupamento

    @Test
    fun textBeforeTheFirstPriceIsTolerated() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090))),
            parse("Etanol", "atualizado hoje", "4,09")
        )
    }

    @Test
    fun textAfterTheFirstPriceClosesTheQuote() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090))),
            parse("Etanol", "4,09", "Cupom", "R$ 3,00")
        )
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4090))),
            parse("Etanol", "4,09", "R$ 20,00", "3,00")
        )
    }

    @Test
    fun quoteTakesAtMostTwoDifferentPrices() {
        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670))),
            parse("Etanol", "4,44", "3,67", "2,00")
        )
        assertEquals(mapOf(Fuel.ETHANOL to listOf(quote(4440))), parse("Etanol", "4,44", "4.440"))
    }

    @Test
    fun duplicatedTextAndContentDescriptionBecomeOneQuote() {
        val expected = mapOf(Fuel.ETHANOL to listOf(quote(4440, 3670)))

        assertEquals(expected, parse("Etanol", "Etanol", "4,44", "4,44", "3,67", "3,67"))
        assertEquals(expected, parse("Etanol", "4,44", "3,67", "Etanol 4,44 3,67"))
        assertEquals(
            mapOf(Fuel.REGULAR to listOf(quote(6090))),
            parse("Gasolina R$ 6,09", "Gasolina R$ 6,09")
        )
    }
}
