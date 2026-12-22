package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.reading.ScreenBox
import com.tanquecerto.app.domain.reading.ScreenText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ScreenSampleCodecTest {
    private val quotes = mapOf(
        Fuel.ETHANOL to listOf(PriceQuote(PricePerLiter(4440), PricePerLiter(3670)), PriceQuote(PricePerLiter(4099)))
    )

    @Test
    fun everyFieldSurvivesTheFile() {
        val sample = ScreenSample(
            origin = SampleOrigin.DEVICE,
            texts = listOf(ScreenText("Etanol \"comum\"\n", ScreenBox(1, 2, 3, -4)), ScreenText("4.44")),
            description = "Tela de teste",
            appPackage = "com.exemplo",
            date = "2026-12-22",
            read = emptyMap(),
            expected = quotes
        )
        assertEquals(sample, ScreenSampleCodec.decode(ScreenSampleCodec.encode(sample)))
    }

    @Test
    fun optionalFieldsMayBeMissing() {
        val sample = ScreenSample(SampleOrigin.SYNTHETIC, emptyList())
        assertEquals(sample, ScreenSampleCodec.decode(ScreenSampleCodec.encode(sample)))
    }

    @Test
    fun mistakesInTheFileAreReported() {
        assertThrows(IllegalArgumentException::class.java) {
            ScreenSampleCodec.decode("""{ "origem": "celular", "textos": [] }""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ScreenSampleCodec.decode("""{ "origem": "aparelho", "textos": [], "esperado": { "ETHANOL": [{ "normal": "40" }] } }""")
        }
    }
}
