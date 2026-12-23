package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel

/**
 * Lê só pela ordem da árvore: cada rótulo abre uma cotação, que recebe os preços que vierem depois
 * dele. É a leitura que resta quando as posições não prestam.
 */
internal object SequenceReader {
    fun read(tokens: List<Token>): List<ReadQuote> {
        val readable = if (namesComeAfterPrices(tokens)) tokens.filter { it.isFromList } else tokens
        return SequenceReading(readable).run()
    }

    /**
     * Preço logo antes do primeiro rótulo e nenhum depois do último, ou só o de outro texto: a tela
     * põe o nome depois do preço, e a ordem daria a cada combustível o preço do seguinte.
     */
    private fun namesComeAfterPrices(tokens: List<Token>): Boolean {
        val relevant = tokens.filter { it.kind != TokenKind.PRICE_WORDS && !it.isFromList }
        val firstLabel = relevant.indexOfFirst { it.kind == TokenKind.LABEL }
        if (firstLabel < 1 || relevant[firstLabel - 1].kind != TokenKind.PRICE) return false
        val last = relevant.indexOfLast { it.kind == TokenKind.LABEL }
        val next = relevant.drop(last + 1).firstOrNull { it.kind != TokenKind.FRESHNESS }
        return relevant[last].prices.isEmpty() && next?.kind != TokenKind.PRICE
    }
}

private class SequenceReading(private val tokens: List<Token>) {
    private val quotes = mutableListOf<ReadQuote>()
    private var open: ReadQuote? = null

    /** Nome sem preço no texto: o próximo texto pode ser só o qualificador dele. */
    private var unfinishedName: String? = null
    private var skipNextPrice = false

    /**
     * Rótulos seguidos sem preço entre eles. De tipos diferentes, indicam cabeçalho de tabela ou
     * filtros: não dá para saber de quem são os preços que vierem em seguida. Os dois diesel também;
     * já "Gasolina" e "Aditivada" seguidas costumam ser um nome só.
     */
    private val unpricedLabels = mutableSetOf<Fuel>()

    private val isHeader: Boolean
        get() = unpricedLabels.map { it.type }.distinct().size > 1 || unpricedLabels.containsAll(EngineType.DIESEL.fuels)

    fun run(): List<ReadQuote> {
        tokens.forEachIndexed { index, token ->
            if (!isQualifier(token)) take(token, tokens.getOrNull(index - 1), tokens.getOrNull(index + 1))
        }
        close()
        return quotes
    }

    /**
     * "Comum" depois de "Etanol" não é gasolina: é parte do nome. Já "Aditivada" depois de "Gasolina"
     * diz sozinha o que o nome inteiro diria, e segue como rótulo.
     */
    private fun isQualifier(token: Token): Boolean {
        val name = unfinishedName?.let { FuelNames.qualified(it, token.text) }
        val label = name?.let(FuelNames::labelOf)
        unfinishedName = name?.takeIf { !meansTheSame(label, token.label) }
        // "Diesel" e "S10" seguidos são um nome só, e não os dois diesel de um cabeçalho.
        if (name != null && token.fuel == Fuel.DIESEL_S10) unpricedLabels -= Fuel.DIESEL
        if (label is FuelLabel.Known && label.isAdditive) open = open?.additive()
        // "Gasolina" e "Grid": o nome inteiro é de outro combustível, e nenhum dos dois textos o diz.
        if (unfinishedName != null && label is FuelLabel.Known && label.fuel != open?.label?.fuel) open = null
        return unfinishedName != null
    }

    private fun meansTheSame(one: FuelLabel?, other: FuelLabel?): Boolean =
        if (one is FuelLabel.Known && other is FuelLabel.Known) one.fuel == other.fuel else one == other

    private fun take(token: Token, previous: Token?, next: Token?) {
        when (token.kind) {
            TokenKind.LABEL -> openLabel(token)
            TokenKind.MENTION -> openDiscarded(token)
            TokenKind.PRICE -> addPrice(token, next)
            // "R$" ou "Promocional" soltos fazem parte do preço e não encerram a cotação.
            TokenKind.PRICE_WORDS -> Unit
            TokenKind.DISCOUNT -> skipDiscount(token, previous)
            TokenKind.OTHER_AMOUNT -> {
                if (token.label == null) passText() else close()
                skipNextPrice = !token.hasNumber
            }
            // "Desconto por litro" e "R$ 0,20": o valor anunciado já veio, e o preço ainda não.
            TokenKind.AMOUNT -> if (skipNextPrice) skipNextPrice = false else passText()
            TokenKind.FRESHNESS, TokenKind.OTHER -> passText()
        }
    }

    private fun openLabel(token: Token) {
        val fuel = token.fuel ?: return openDiscarded(token)
        close()
        skipNextPrice = false
        // Um combustível repetido começa uma lista nova depois dos filtros.
        if (fuel in unpricedLabels) unpricedLabels.clear()
        if (token.isFromList) {
            unpricedLabels.clear()
            if (token.prices.isNotEmpty()) quotes += ReadQuote(token, listOf(token))
        } else if (token.prices.isEmpty()) {
            unpricedLabels.add(fuel)
            unfinishedName = token.text
            open = ReadQuote(token, emptyList())
        } else {
            unpricedLabels.clear()
            open = ReadQuote(token, listOf(token))
        }
    }

    private fun openDiscarded(token: Token) {
        close()
        unpricedLabels.clear()
        if (!token.hasNumber) unfinishedName = token.text
    }

    private fun addPrice(token: Token, next: Token?) {
        val nextIsPrice = next?.kind == TokenKind.PRICE || next?.kind == TokenKind.AMOUNT
        when {
            skipNextPrice -> skipNextPrice = false
            isHeader && nextIsPrice -> open = null
            else -> open = open?.let { if (it.isFull) it else it.with(token) }
        }
        unpricedLabels.clear()
    }

    private fun skipDiscount(token: Token, previous: Token?) {
        if (token.label != null) close()
        if (token.completesPreviousAmount && previous?.kind == TokenKind.PRICE) {
            open = open?.without(previous)
        } else {
            skipNextPrice = !token.hasNumber
        }
    }

    /**
     * Antes do primeiro preço, textos como "atualizado hoje" são tolerados, menos depois de um
     * cabeçalho.
     */
    private fun passText() {
        if (open?.sources?.isNotEmpty() == true || isHeader) close() else unpricedLabels.clear()
    }

    private fun close() {
        open?.takeIf { it.sources.isNotEmpty() }?.let(quotes::add)
        open = null
    }
}
