package com.tanquecerto.app.domain.reading

/**
 * Junta a leitura pela ordem e a leitura pela posição. Nenhuma das duas vence por princípio:
 *
 * - Concordam, ou só uma opina: vale o que foi lido. O preço que a posição deu a outro texto não
 *   conta como opinião da ordem.
 * - Discordam sobre um rótulo: vale a posição quando só ela explica a tela, isto é, dá dono a todos
 *   os preços e preço a todos os rótulos. Senão, os dois preços seguem, e a pessoa escolhe; o que só
 *   uma das leituras viu é descartado, porque uma delas está errada nesta tela.
 */
internal class ReadingReconciler(
    private val tokens: List<Token>,
    private val sequence: List<ReadQuote>,
    private val position: PositionReading
) {
    private val positionQuotes = position.quotes.groupBy { it.label }

    fun reconcile(): List<ReadQuote> {
        val contradicted = sequence.filter(::isContradicted).toSet()
        val result = when {
            contradicted.isEmpty() -> combined()
            onlyPositionExplains() -> position.quotes
            else -> sequence.flatMap { quote ->
                when {
                    quote in contradicted -> listOf(quote) + positionQuotesOf(quote)
                    agrees(quote) -> listOf(quote)
                    else -> emptyList()
                }
            }
        }
        return result.sortedBy { it.label.index }
    }

    private fun combined(): List<ReadQuote> {
        val fromSequence = mutableListOf<ReadQuote>()
        val disputed = mutableSetOf<Token>()
        for (quote in sequence) {
            val byPosition = positionQuotesOf(quote)
            val denied = quote.sources.filter { isDenied(it, quote.label) }
            when {
                byPosition.isNotEmpty() && (denied.isNotEmpty() || sourcesOf(byPosition).containsAll(quote.sources)) ->
                    fromSequence += byPosition
                denied.isEmpty() -> fromSequence += quote
                // O rótulo perderia o único preço para outro: não dá para saber de qual dos dois ele é.
                else -> disputed += denied
            }
        }
        val labels = fromSequence.map { it.label }.toSet()
        val onlyInPosition = position.quotes.filter { it.label !in labels && it.sources.none(disputed::contains) }
        return fromSequence + onlyInPosition
    }

    private fun positionQuotesOf(quote: ReadQuote): List<ReadQuote> = positionQuotes[quote.label].orEmpty()

    private fun isContradicted(quote: ReadQuote): Boolean {
        val byPosition = sourcesOf(positionQuotesOf(quote))
        return byPosition.isNotEmpty() && !byPosition.containsAll(quote.sources) &&
            !quote.sources.containsAll(byPosition)
    }

    private fun agrees(quote: ReadQuote): Boolean = sourcesOf(positionQuotesOf(quote)) == quote.sources.toSet()

    private fun isDenied(price: Token, label: Token): Boolean = when (val owner = position.owners[price]) {
        null -> false
        is PriceOwner.Label -> owner.token !== label
        is PriceOwner.Unsure -> owner.nearest !== label
        PriceOwner.OtherText -> true
    }

    private fun onlyPositionExplains(): Boolean =
        explains(position.quotes, position.tokens) && !explains(sequence, tokens.toSet())

    /**
     * Rótulo sem preço nas duas leituras é filtro ou título e não conta. Vale o combustível, não o
     * texto: a ordem pode ter dado um preço ao "Etanol" do filtro, e não ao da lista.
     */
    private fun explains(quotes: List<ReadQuote>, seen: Set<Token>): Boolean {
        val fuels = (sequence + position.quotes).map { it.label }.filter { it in seen }.map { it.fuel }
        val claimed = sourcesOf(quotes)
        val prices = seen.filter { it.kind == TokenKind.PRICE }
        return quotes.map { it.label.fuel }.containsAll(fuels) && prices.all { it in claimed || isOfAnotherProduct(it) }
    }

    private fun isOfAnotherProduct(price: Token): Boolean = when (val owner = position.owners[price]) {
        PriceOwner.OtherText -> true
        is PriceOwner.Label -> owner.token.fuel == null
        is PriceOwner.Unsure, null -> false
    }

    private fun sourcesOf(quotes: List<ReadQuote>): Set<Token> = quotes.flatMap { it.sources }.toSet()
}
