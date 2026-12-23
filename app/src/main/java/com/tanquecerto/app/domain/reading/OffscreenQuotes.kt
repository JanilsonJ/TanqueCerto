package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel

/**
 * Decide o que fazer com os preços fora da tela. Quem está vendo um posto vai pagar o preço dele:
 * os outros postos da lista não viram opção. Mas o posto pode continuar abaixo da dobra.
 *
 * - Tipo de combustível sem nenhum preço visível: valem os de fora, todos.
 * - Tipo com preço visível: só entra o combustível que continua o único posto da tela, isto é, o que
 *   vem antes de algum combustível se repetir.
 */
internal object OffscreenQuotes {
    fun select(quotes: List<ReadQuote>): List<ReadQuote> {
        val visible = quotes.filter(::isVisible)
        if (visible.isEmpty()) return quotes
        val seenTypes = visible.map { it.label.fuel?.type }.toSet()
        val kept = visible.toSet() + restOfTheStation(quotes, visible)
        return quotes.filter { it in kept || it.label.fuel?.type !in seenTypes }
    }

    private fun isVisible(quote: ReadQuote) = (quote.sources + quote.label).all { it.box != null }

    private fun restOfTheStation(quotes: List<ReadQuote>, visible: List<ReadQuote>): Set<ReadQuote> {
        val offers = visible.map { it.label.fuel to it.toPriceQuote() }.distinct()
        val fuels = offers.map { it.first }.toSet()
        if (offers.size > fuels.size) return emptySet()
        val before = quotes.takeWhile { it !== visible.first() }.asReversed()
        val after = quotes.takeLastWhile { it !== visible.last() }
        return (untilAFuelRepeats(before, fuels) + untilAFuelRepeats(after, fuels)).toSet()
    }

    private fun untilAFuelRepeats(quotes: List<ReadQuote>, fuels: Set<Fuel?>): List<ReadQuote> {
        val seen = fuels.toMutableSet()
        return quotes.takeWhile { seen.add(it.label.fuel) }
    }
}
