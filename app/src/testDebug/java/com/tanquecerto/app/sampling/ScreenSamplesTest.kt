package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenParser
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
        val quotes = ScreenParser.parse(sample.texts.map { it.copy(box = null) }).quotes
        for ((fuel, found) in quotes) {
            val seen = prices(sample.expected?.get(fuel).orEmpty())
            assertTrue("$name: $fuel lido como $found", seen.containsAll(prices(found)))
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
        private const val DIRECTORY = "src/test/resources/screens"

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun files(): List<String> = File(DIRECTORY).list { _, name -> name.endsWith(".json") }.orEmpty().sorted()
            .also { check(it.isNotEmpty()) { "Nenhuma amostra em $DIRECTORY" } }
    }
}
