package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.ScreenParser
import com.tanquecerto.app.domain.reading.ScreenBox
import com.tanquecerto.app.domain.reading.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Test

class SampleAnonymizerTest {
    private fun anonymized(vararg texts: String) = SampleAnonymizer.anonymize(texts.map(::ScreenText)).map { it.text }

    @Test
    fun keepsWhatTheReaderUnderstands() {
        val texts = arrayOf(
            "ETANOL COMUM", "4,44", "R$ 3,67/L", "ÓLEO DIESEL S-10", "Gasolina aditivada: R$ 6,19", "Preço promocional",
            "Desconto por litro", "há 9 dias", "GAS ADT 5,56"
        )
        assertEquals(texts.toList(), anonymized(*texts))
    }

    @Test
    fun removesPersonalData() {
        assertEquals(
            listOf("aaa, aaa da aaa", "aaa 999.999.999-99", "(99) 99999-9999", "aaa aaa-9999", "aaa", "aaa@aaa.aaa.aaa"),
            anonymized("Olá, Maria da Conceição", "CPF 123.456.789-00", "(35) 98765-4321", "Placa ABC-1234", "BRA2E19", "fulana@correio.com.br")
        )
    }

    @Test
    fun removesStationAndAddress() {
        assertEquals(
            listOf("aaa aaa aaa aaa", "aaa. aaa aaa, 999 - aaa", "9.9 km", "aaa 99"),
            anonymized("Auto Posto Três Irmãos", "Av. Brasil Norte, 120 - Centro", "1.7 km", "Rua 10")
        )
    }

    @Test
    fun removesBalancesAndAmountsPaid() {
        assertEquals(
            listOf("Seu Saldo", "R$ 9,99", "Etanol", "R$ 99,99", "Total R$ 9,99", "+ R$ 9,99", "R$ 0,00"),
            anonymized("Seu Saldo", "R$ 7,72", "Etanol", "R$ 47,80", "Total R$ 8,10", "+ R$ 4,80", "R$ 0,48")
        )
    }

    @Test
    fun keepsAPriceSplitInPiecesAndItsPosition() {
        val texts = listOf(
            ScreenText("Etanol", ScreenBox(0, 0, 60, 20)), ScreenText("4,", ScreenBox(100, 0, 120, 20)),
            ScreenText("09", ScreenBox(120, 0, 140, 20)), ScreenText("9", ScreenBox(300, 0, 310, 20))
        )
        val expected = texts.dropLast(1) + texts.last()
        assertEquals(expected, SampleAnonymizer.anonymize(texts))
        // Longe um do outro, são números quaisquer.
        val apart = listOf(ScreenText("4", ScreenBox(0, 0, 10, 20)), ScreenText("12", ScreenBox(300, 0, 320, 20)))
        assertEquals(listOf("9", "99"), SampleAnonymizer.anonymize(apart).map { it.text })
    }

    @Test
    fun theReadingIsTheSameAfterwards() {
        val screens = listOf(
            listOf("Posto Central", "1.7 km", "ETANOL COMUM", "4.44", "3.67", "OLEO DIESEL S-10", "6.24", "6.12", "GASOLINA ADITIVADA", "6.84", "5.77"),
            listOf("Histórico · Gasolina", "6,36", "6,07"),
            listOf("Etanol", "R$ 47,80", "Gasolina", "R$ 5,19"),
            listOf("Gasolina", "Atualizado às", "8.45", "5,99", "Ofertas de cashback", "Etanol", "R$ 0,48")
        )
        for (screen in screens.map { it.map(::ScreenText) }) {
            assertEquals(ScreenParser.parse(screen), ScreenParser.parse(SampleAnonymizer.anonymize(screen)))
        }
    }

    @Test
    fun anonymizingAgainChangesNothing() {
        val once = SampleAnonymizer.anonymize(listOf("Rua 7, 45", "Total R$ 1.234,56", "R$ 0,20").map(::ScreenText))
        assertEquals(once, SampleAnonymizer.anonymize(once))
    }
}
