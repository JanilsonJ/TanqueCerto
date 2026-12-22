package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.reading.PositionReader
import com.tanquecerto.app.domain.reading.PurchaseScreen
import com.tanquecerto.app.domain.reading.ReadQuote
import com.tanquecerto.app.domain.reading.ReadingReconciler
import com.tanquecerto.app.domain.reading.ScreenLayout
import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.domain.reading.SequenceReader
import com.tanquecerto.app.domain.reading.TextJoiner
import com.tanquecerto.app.domain.reading.Tokenizer

/**
 * Lê os preços dos textos da tela, que chegam na ordem da árvore e, quando há, com a posição. Na
 * dúvida o preço é descartado, porque ler errado é pior que não ler. As regras estão em
 * `docs/redesign/dominio-e-dados.md`; os passos, em `domain/reading`.
 */
object ScreenParser {
    private val nothing = ScreenReading(emptyMap())

    fun parse(texts: List<ScreenText>): ScreenReading {
        val tokens = Tokenizer.tokenize(TextJoiner.join(texts))
        val position = ScreenLayout.of(tokens)?.let(PositionReader::read)
        if (PurchaseScreen.isShownBy(tokens, position)) return nothing

        val sequence = SequenceReader.read(tokens)
        val quotes = if (position == null) sequence else ReadingReconciler(tokens, sequence, position).reconcile()
        return toReading(quotes)
    }

    private fun toReading(quotes: List<ReadQuote>): ScreenReading {
        val byFuel = linkedMapOf<Fuel, MutableSet<PriceQuote>>()
        for (quote in quotes) {
            val fuel = quote.label.fuel ?: continue
            // Conjunto: o mesmo nó pode entregar `text` e `contentDescription` iguais.
            quote.toPriceQuote()?.let { byFuel.getOrPut(fuel) { linkedSetOf() }.add(it) }
        }
        return if (byFuel.values.all(ReadQuote::arePlausibleTogether) && !isEthanolDearer(byFuel)) {
            ScreenReading(byFuel.mapValues { (_, found) -> found.toList() })
        } else {
            nothing
        }
    }

    /** O litro do etanol custa menos que o da gasolina. Se todo etanol lido custa mais, os preços estão trocados. */
    private fun isEthanolDearer(quotes: Map<Fuel, Set<PriceQuote>>): Boolean {
        val byType = quotes.entries.groupBy({ it.key.type }, { it.value }).mapValues { it.value.flatten() }
        val cheapestEthanol = byType[FuelType.ETHANOL]?.minOf { it.regularPrice } ?: return false
        val dearestGasoline = byType[FuelType.GASOLINE]?.maxOf { it.regularPrice } ?: return false
        return cheapestEthanol >= dearestGasoline
    }
}
