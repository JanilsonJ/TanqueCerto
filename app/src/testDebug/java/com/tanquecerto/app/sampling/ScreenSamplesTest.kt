package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenParser
import com.tanquecerto.app.domain.reading.ScreenText
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Cada arquivo de `src/test/resources/screens` é um teste. Para acrescentar um, basta pôr o arquivo. */
@RunWith(Parameterized::class)
class ScreenSamplesTest(private val name: String) {
    private val sample = ScreenSampleCodec.decode(File(DIRECTORY, name).readText())

    @Test
    fun readsWhatAPersonSaw() {
        assertNotNull("$name não tem \"esperado\": confira a tela e preencha", sample.expected)
        assertEquals(sample.expected, ScreenParser.parse(sample.texts).quotes)
    }

    /** Sem posições, a leitura pode ficar incompleta, mas não pode dar a um combustível o preço de outro. */
    @Test
    fun withoutPositionsNothingWrongIsRead() {
        // O que está fora da tela não está em "esperado".
        val visible = sample.texts.filter { it.box?.isEmpty != true }
        val quotes = ScreenParser.parse(visible.map { it.copy(box = null) }).quotes
        for ((fuel, found) in quotes) {
            val seen = prices(sample.expected?.get(fuel).orEmpty())
            assertTrue("$name: $fuel lido como $found", seen.containsAll(prices(found)))
        }
    }

    /** Para quem não usa diesel, ele é um produto qualquer da tela, como o GNV. */
    @Test
    fun dieselDoesNotChangeTheOtherFuels() {
        val withoutDiesel = sample.texts.map { it.copy(text = it.text.replace(dieselName, "GNV")) }
        for (texts in listOf<(List<ScreenText>) -> List<ScreenText>>({ it }, { all -> all.map { it.copy(box = null) } })) {
            assertEquals(
                ScreenParser.parse(texts(withoutDiesel)).quotes,
                ScreenParser.parse(texts(sample.texts)).quotes.filterKeys { it.type != FuelType.DIESEL }
            )
        }
    }

    private fun prices(quotes: List<PriceQuote>) = quotes.flatMap { listOfNotNull(it.regularPrice, it.promoPrice) }

    /** A última barreira antes do repositório: o que o anonimizador tiraria não pode estar no arquivo. */
    @Test
    fun hasNothingToAnonymize() {
        assertEquals(sample.texts, SampleAnonymizer.anonymize(sample.texts))
    }

    @Test
    fun syntheticSamplesSayWhatTheyImitate() {
        assertTrue(name, sample.origin == SampleOrigin.DEVICE || !sample.description.isNullOrBlank())
    }

    companion object {
        private val dieselName = Regex("(oleo )?(diesel|d\\.) s-?\\d+", RegexOption.IGNORE_CASE)
        private const val DIRECTORY = "src/test/resources/screens"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun files(): List<String> = File(DIRECTORY).list { _, name -> name.endsWith(".json") }.orEmpty().sorted()
            .also { check(it.isNotEmpty()) { "Nenhuma amostra em $DIRECTORY" } }
    }
}
