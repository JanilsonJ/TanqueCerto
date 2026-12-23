package com.tanquecerto.app.domain

import com.tanquecerto.app.domain.reading.OffscreenQuotes
import com.tanquecerto.app.domain.reading.PositionReader
import com.tanquecerto.app.domain.reading.PurchaseScreen
import com.tanquecerto.app.domain.reading.ReadQuote
import com.tanquecerto.app.domain.reading.ReadingReconciler
import com.tanquecerto.app.domain.reading.ScreenLayout
import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.domain.reading.SequenceReader
import com.tanquecerto.app.domain.reading.TextJoiner
import com.tanquecerto.app.domain.reading.Token
import com.tanquecerto.app.domain.reading.Tokenizer

/**
 * Lê os preços dos textos da tela, que chegam na ordem da árvore e, quando há, com a posição. Na
 * dúvida o preço é descartado, porque ler errado é pior que não ler. As regras estão em
 * `docs/redesign/dominio-e-dados.md`; os passos, em `domain/reading`.
 */
object ScreenParser {
    private val nothing = ScreenReading(emptyMap())

    /**
     * A tela é lida duas vezes. Na primeira, o diesel é só mais um produto a descartar: assim, nada
     * que um posto escreva sobre ele muda o que lê quem tem carro flex. A segunda conhece todos os
     * combustíveis e só responde pelo diesel.
     */
    fun parse(texts: List<ScreenText>): ScreenReading {
        val tokens = Tokenizer.tokenize(TextJoiner.join(texts))
        val flex = read(tokens.map { it.reading(EngineType.FLEX.fuelTypes) }) ?: return nothing
        val diesel = if (tokens.any { it.fuel?.type == FuelType.DIESEL }) read(tokens).orEmpty() else emptyMap()
        return ScreenReading(flex + diesel.filterKeys { it.type == FuelType.DIESEL })
    }

    /** `null` quando os valores da tela, no conjunto, não podem ser preços do litro. */
    private fun read(tokens: List<Token>): Map<Fuel, List<PriceQuote>>? {
        val position = ScreenLayout.of(tokens)?.let(PositionReader::read)
        if (PurchaseScreen.isShownBy(tokens, position)) return null

        val sequence = SequenceReader.read(tokens)
        val quotes = if (position == null) {
            sequence
        } else {
            OffscreenQuotes.select(ReadingReconciler(tokens, sequence, position).reconcile())
        }
        return pricesByFuel(quotes).takeIf { byFuel ->
            byFuel.values.all(ReadQuote::arePlausibleTogether) && !isEthanolDearer(byFuel)
        }
    }

    private fun pricesByFuel(quotes: List<ReadQuote>): Map<Fuel, List<PriceQuote>> =
        quotes.mapNotNull { quote -> quote.label.fuel?.let { it to quote } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, found) ->
                // O diesel aditivado só responde pelo diesel onde não há o comum: não é outra oferta dele.
                val offers = found.filterNot { it.isAdditive }.ifEmpty { found }
                // Sem repetir: o mesmo nó pode entregar `text` e `contentDescription` iguais.
                offers.mapNotNull(ReadQuote::toPriceQuote).distinct()
            }
            .filterValues { it.isNotEmpty() }

    /** O litro do etanol custa menos que o da gasolina. Se todo etanol lido custa mais, os preços estão trocados. */
    private fun isEthanolDearer(quotes: Map<Fuel, List<PriceQuote>>): Boolean {
        val byType = quotes.entries.groupBy({ it.key.type }, { it.value }).mapValues { it.value.flatten() }
        val cheapestEthanol = byType[FuelType.ETHANOL]?.minOf { it.regularPrice } ?: return false
        val dearestGasoline = byType[FuelType.GASOLINE]?.maxOf { it.regularPrice } ?: return false
        return cheapestEthanol >= dearestGasoline
    }
}
