package com.tanquecerto.app.domain.reading

/**
 * Junta a leitura pela ordem e a leitura pela posição, um rótulo de cada vez. Nenhuma das duas vence
 * por princípio:
 *
 * - Concordam, ou só uma opina: vale o que foi lido. O preço que a posição deu a outro texto não
 *   conta como opinião da ordem.
 * - Discordam sobre um rótulo: vale a posição quando só ela explica a tela, isto é, dá dono a todos
 *   os preços e preço a todos os rótulos. Senão, os dois preços seguem, e a pessoa escolhe.
 *
 * Fora da tela só a ordem opina. Se ela já discordou da posição onde dava para conferir, não vale
 * onde não dá.
 */
internal class ReadingReconciler(
    private val tokens: List<Token>,
    private val sequence: List<ReadQuote>,
    private val position: PositionReading
) {
    private val positionQuotes = position.quotes.groupBy { it.label }

    fun reconcile(): List<ReadQuote> {
        val isOrderDoubtful = sequence.any(::isContradicted)
        val trustsPosition = isOrderDoubtful && onlyPositionExplains()
        val result = mutableListOf<ReadQuote>()
        val disputed = mutableSetOf<Token>()
        for (quote in sequence) {
            val byPosition = positionQuotesOf(quote)
            val denied = quote.sources.filter { isDenied(it, quote.label) }
            when {
                isContradicted(quote) -> result += if (trustsPosition) byPosition else listOf(quote) + byPosition
                byPosition.isNotEmpty() && (denied.isNotEmpty() || sourcesOf(byPosition).containsAll(quote.sources)) ->
                    result += byPosition
                // O rótulo perderia o único preço para outro: não dá para saber de qual dos dois ele é.
                denied.isNotEmpty() -> if (!trustsPosition) disputed += denied
                else -> result += if (isOrderDoubtful) byPosition else listOf(quote)
            }
        }
        val labels = result.map { it.label }.toSet()
        val taken = sourcesOf(result) + disputed
        result += position.quotes.filter { it.label !in labels && it.sources.none(taken::contains) }
        return result.sortedBy { it.label.index }
    }

    private fun positionQuotesOf(quote: ReadQuote): List<ReadQuote> = positionQuotes[quote.label].orEmpty()

    private fun isContradicted(quote: ReadQuote): Boolean {
        val byPosition = sourcesOf(positionQuotesOf(quote))
        return byPosition.isNotEmpty() && !byPosition.containsAll(quote.sources) &&
            !quote.sources.containsAll(byPosition)
    }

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
        val fuels = (sequence.filter { seen.containsAll(it.sources) } + position.quotes)
            .map { it.label }.filter { it in seen }.map { it.fuel }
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
