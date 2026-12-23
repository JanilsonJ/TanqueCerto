package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.FuelType

/** O que as posições dizem. Um preço sem dono em [owners] é um sobre o qual elas não opinam. */
internal class PositionReading(
    val quotes: List<ReadQuote>,
    val owners: Map<Token, PriceOwner>,
    /** Os textos com posição usada nesta leitura. */
    val tokens: Set<Token>,
    /** Um rótulo tem, na linha, um valor que não cabe em preço por litro. */
    val showsPaidAmounts: Boolean
)

/**
 * Lê pela posição. Cada preço procura o nome na própria linha, à esquerda ou à direita, e só então
 * na coluna, acima ou abaixo. O texto que dá nome a um preço é o primeiro sem outro no meio, seja ele
 * um combustível ou não: é assim que o preço do café não vira o da gasolina.
 */
internal object PositionReader {
    /** `null` quando não há rótulo e preço separados para relacionar. */
    fun read(layout: ScreenLayout): PositionReading? {
        val hasLabel = layout.placed.any { it.token.kind == TokenKind.LABEL }
        val prices = layout.placed.filter { it.token.kind == TokenKind.PRICE }
        return if (hasLabel && prices.isNotEmpty()) Reading(layout, prices).run() else null
    }
}

private class Reading(private val layout: ScreenLayout, private val prices: List<Placed>) {
    private val placed = layout.placed

    /** Toda distância é medida em alturas de texto: a mesma tela muda de tamanho com a fonte. */
    private val textHeight = prices.filterNot { layout.area.mayCut(it.box) }.ifEmpty { prices }
        .map { it.box.height }.sorted().let { it[it.size / 2] }
    private val names = placed.filter { givesName(it.token) }
    private val labels = names.filter { it.token.kind == TokenKind.LABEL }
    private val content = names + prices
    private val owners = mutableMapOf<Placed, PriceOwner>()

    /** O que a linha já resolveu: os preços com rótulo e os rótulos com preço. */
    private var rowPriced = emptySet<Placed>()
    private var rowLabels = emptySet<Token>()

    private val unowned: List<Placed> get() = prices.filter { it !in owners }

    fun run(): PositionReading {
        takeOtherAmounts()
        owners += NameMatcher(Side.LEFT, Side.RIGHT, textHeight = null, ::isCutOff).match(unowned.map(::rowNames))
        closeRows()
        doubtRowsNextToUnpricedLabels()
        closeRows()
        val byColumn = unowned
        owners += NameMatcher(Side.ABOVE, Side.BELOW, textHeight, ::isCutOff)
            .match(columnNames(byColumn), labels.filter { !hasRowPrice(it) }, siblings())
        markPricesOfOtherTexts()
        return PositionReading(
            quotes = labels.flatMap { quotesOf(it, byColumn.toSet()) },
            owners = owners.mapKeys { (price, _) -> price.token },
            tokens = placed.map { it.token }.toSet(),
            showsPaidAmounts = placed.any(::isPaidForFuel)
        )
    }

    /** O que sobra é transparente: "R$", "há 7 dias" e outros valores não separam nome e preço. */
    private fun givesName(token: Token): Boolean = when (token.kind) {
        TokenKind.LABEL, TokenKind.MENTION, TokenKind.OTHER -> true
        TokenKind.OTHER_AMOUNT -> token.hasNumber
        TokenKind.PRICE, TokenKind.AMOUNT, TokenKind.PRICE_WORDS, TokenKind.DISCOUNT, TokenKind.FRESHNESS -> false
    }

    /** "Total", "Desconto por litro" e "Atualizado às" ficam com o valor vizinho, e só com ele. */
    private fun takeOtherAmounts() {
        val announcing = placed.filter {
            !it.token.hasNumber && (it.token.kind == TokenKind.DISCOUNT || it.token.kind == TokenKind.OTHER_AMOUNT)
        }
        val candidates = names + placed.filter { it.token.isAmount }
        for (text in announcing) {
            val sides = if (text.token.completesPreviousAmount) {
                listOf(Side.LEFT, Side.ABOVE)
            } else {
                listOf(Side.RIGHT, Side.BELOW)
            }
            val value = sides.firstNotNullOfOrNull { side ->
                side.nearest(text.box, candidates)
                    .minByOrNull { side.gap(text.box, it.box) }
                    ?.takeIf { it.token.isAmount }
                    ?.takeIf { side == Side.LEFT || side == Side.RIGHT || side.gap(text.box, it.box) <= textHeight }
            }
            if (value != null && value in prices) owners[value] = PriceOwner.OtherText
        }
    }

    /**
     * Entre um preço e a borda, só um nome ou um preço que já tem o seu contam: o normal e o promocional
     * empilhados perdem juntos o nome que rolou para fora.
     */
    private fun isCutOff(text: Placed, side: Side): Boolean {
        val between = if (text.token.kind == TokenKind.PRICE) names + rowPriced else content
        return layout.area.mayCut(text.box) || layout.area.endsAfter(text.box, side, between)
    }

    /**
     * Os filtros e títulos fixos não dão nome aos preços de uma lista que rola por baixo deles. O
     * cabeçalho fixo de uma tabela dá, e aí nenhum nome de combustível rola com os preços.
     */
    private fun reachable(side: Side, price: Placed, texts: List<Placed>): List<Placed> =
        if (layout.hidesLabels) texts.filterNot { layout.area.separates(price.box, it.box, side) } else texts

    // Linha

    private fun rowNames(price: Placed) =
        PriceNames(price, before = nameOn(Side.LEFT, price, names), after = nameOn(Side.RIGHT, price, names))

    /** Um rótulo ganha dos textos empilhados com ele: "Etanol" sobre "há 7 dias", com o preço ao lado. */
    private fun nameOn(side: Side, price: Placed, among: List<Placed>): NameCandidate? {
        val visible = side.nearest(price.box, reachable(side, price, among))
        val visibleLabels = visible.filter { it.token.kind == TokenKind.LABEL }
        val nearest = visibleLabels.ifEmpty { visible }.minByOrNull { side.gap(price.box, it.box) } ?: return null
        return NameCandidate(nearest.takeIf { visibleLabels.size <= 1 }, side.gap(price.box, nearest.box))
    }

    /**
     * Em cartões desencontrados, a linha de um preço cruza o nome do cartão vizinho. O sinal é um
     * rótulo sem preço colado acima ou abaixo do preço, ou um preço solto colado no nome: aí a linha só
     * vale se a ordem confirmar.
     */
    private fun doubtRowsNextToUnpricedLabels() {
        val unpriced = labels.filter { !hasRowPrice(it) }
        val loose = prices.filter { it !in rowPriced }
        for (price in rowPriced) {
            val owner = owners[price] as? PriceOwner.Label ?: continue
            val label = labels.first { it.token === owner.token }
            if (hasInTheColumn(price, unpriced) || hasInTheColumn(label, loose)) {
                owners[price] = PriceOwner.Unsure(owner.token)
            }
        }
    }

    private fun hasInTheColumn(text: Placed, others: List<Placed>): Boolean =
        listOf(Side.ABOVE, Side.BELOW).any { side ->
            side.nearest(text.box, others).any { side.gap(text.box, it.box) <= textHeight }
        }

    private fun hasRowPrice(label: Placed): Boolean =
        label.token.prices.isNotEmpty() || label.token in rowLabels

    private fun closeRows() {
        val byLabel = owners.filterValues { it is PriceOwner.Label }
        rowPriced = byLabel.keys
        rowLabels = byLabel.values.filterIsInstance<PriceOwner.Label>().map { it.token }.toSet()
    }

    // Coluna

    private fun columnNames(prices: List<Placed>): List<PriceNames> {
        val above = headers(prices, Side.ABOVE)
        val below = headers(prices, Side.BELOW)
        return lines(prices).flatMap { line ->
            val before = line.map { headerName(above[it], below[it]) ?: columnName(Side.ABOVE, it, prices) }
            val after = line.map { headerName(below[it], above[it]) ?: columnName(Side.BELOW, it, prices) }
            val pairedBefore = namesOfPairs(line, before)
            val pairedAfter = namesOfPairs(line, after)
            line.indices.map { PriceNames(line[it], pairedBefore[it], pairedAfter[it]) }
        }
    }

    /**
     * O segundo preço de um par passa do fim do próprio nome e pode cair sob o nome de outra linha.
     * Colado no primeiro, segue o dele; afastado, um nome mais longe que o do vizinho não serve.
     */
    private fun namesOfPairs(line: List<Placed>, own: List<NameCandidate?>): List<NameCandidate?> {
        val closest = own.filterNotNull().minByOrNull { it.distance }
        val names = mutableListOf<NameCandidate?>()
        for ((index, candidate) in own.withIndex()) {
            val isFirst = index == 0 || line[index].box.left - line[index - 1].box.right > textHeight
            val previous = if (isFirst) null else names[index - 1]
            names += when {
                candidate == null || (previous != null && previous.distance < candidate.distance) -> previous
                closest != null && isInAnotherLine(candidate, closest) ->
                    NameCandidate(null, candidate.gap, candidate.distance)
                else -> candidate
            }
        }
        return names
    }

    private fun isInAnotherLine(candidate: NameCandidate, closest: NameCandidate): Boolean =
        candidate.distance - closest.distance > textHeight

    private fun columnName(side: Side, price: Placed, prices: List<Placed>): NameCandidate? {
        val visible = side.nearest(price.box, reachable(side, price, names + rowPriced))
        val visibleLabels = visible.filter { it.token.kind == TokenKind.LABEL || it in rowPriced }
        val nearest = visibleLabels.ifEmpty { visible }.minByOrNull { side.gap(price.box, it.box) } ?: return null
        val gap = gapFromRun(side, price, nearest, prices)
        val distance = side.gap(price.box, nearest.box)
        if (gap > textHeight * MAX_COLUMN_GAP) return null
        val label = when {
            visibleLabels.isEmpty() -> labelOfSubtitle(side, price, nearest, gap)
                ?: return NameCandidate(nearest, gap, distance)
            visibleLabels.size > 1 -> return NameCandidate(null, gap, distance)
            nearest in rowPriced -> labels.first { owners[nearest] == PriceOwner.Label(it.token) }
            else -> nearest
        }
        val lineName = textOnTheLeft(price)?.takeIf { it.box.sharesColumnWith(label.box) }
        return when {
            lineName != null -> NameCandidate(lineName, gap = 0)
            hasRowPrice(label) -> NameCandidate(label, gap, distance, alreadyPriced = true).takeIf { gap <= textHeight }
            else -> NameCandidate(label, gap, distance)
        }
    }

    /** O nome da linha: em "Gasolina" sobre "Café 4,50", o preço é do café. */
    private fun textOnTheLeft(price: Placed): Placed? = Side.LEFT.nearest(price.box, names).firstOrNull()

    /** "Gasolina" com um texto colado embaixo continua sendo o nome do preço que vier depois. */
    private fun labelOfSubtitle(side: Side, price: Placed, text: Placed, gap: Int): Placed? {
        val behind = side.nearest(text.box, names).singleOrNull() ?: return null
        val isAttached = side.gap(text.box, behind.box) * NameMatcher.CLEARLY_CLOSER <= gap
        return behind.takeIf {
            isAttached && it.token.kind == TokenKind.LABEL && side.holds(price.box, it.box)
        }
    }

    /** Distância até o nome, contada do primeiro preço da pilha: o normal e o promocional vão juntos. */
    private fun gapFromRun(side: Side, price: Placed, name: Placed, prices: List<Placed>): Int {
        val whole = side.gap(price.box, name.box)
        return prices
            .filter { it !== price && side.holds(price.box, it.box) }
            .map { side.gap(it.box, name.box) }
            .filter { it >= 0 }
            .minOrNull()?.coerceAtMost(whole) ?: whole
    }

    /** [gap] é a distância da pilha de preços até o cabeçalho. */
    private class Header(val name: NameCandidate, val gap: Int)

    /** Em uma lista ou grade, os nomes do cartão seguinte também parecem um cabeçalho: vale o mais perto. */
    private fun headerName(header: Header?, opposite: Header?): NameCandidate? = header?.name?.takeUnless {
        opposite != null && opposite.gap * NameMatcher.CLEARLY_CLOSER < header.gap
    }

    /**
     * Cabeçalho de tabela: cada preço da linha cai na coluna de um combustível diferente, e os
     * combustíveis estão na mesma linha. Só aí um nome de posto entre os dois não atrapalha.
     */
    private fun headers(prices: List<Placed>, side: Side): Map<Placed, Header> {
        val unpriced = labels.filter { !hasRowPrice(it) }
        return lines(prices).flatMap { line -> headersOf(line, side, unpriced, prices) }.toMap()
    }

    private fun headersOf(
        line: List<Placed>, side: Side, labels: List<Placed>, prices: List<Placed>
    ): List<Pair<Placed, Header>> {
        val headers = line.map { price ->
            side.nearest(price.box, reachable(side, price, labels)).singleOrNull() ?: return emptyList()
        }
        val isHeader = headers.size > 1 && headers.distinct().size == headers.size &&
            headers.all { it.box.sharesRowWith(headers.first().box) }
        if (!isHeader) return emptyList()
        val gaps = line.indices.map { gapFromRun(side, line[it], headers[it], prices) }
        if (gaps.any { it > textHeight * MAX_COLUMN_GAP }) return emptyList()
        val isPlausible = ethanolIsCheapest(line, headers)
        return line.indices.map {
            val distance = side.gap(line[it].box, headers[it].box)
            line[it] to Header(NameCandidate(headers[it].takeIf { isPlausible }, gap = 0, distance), gaps[it])
        }
    }

    /** O litro do etanol custa menos que o da gasolina; o contrário é coluna trocada ou outro valor. */
    private fun ethanolIsCheapest(line: List<Placed>, headers: List<Placed>): Boolean {
        val byType = line.indices.groupBy(
            { (headers[it].token.label as? FuelLabel.Known)?.fuel?.type }, { line[it].token.prices.min() }
        )
        val ethanol = byType[FuelType.ETHANOL]?.max() ?: return true
        val gasoline = byType[FuelType.GASOLINE]?.min() ?: return true
        return ethanol < gasoline
    }

    /** Rótulos lado a lado formam um cabeçalho ou uma fila de cartões: se um não fecha, nenhum fecha. */
    private fun siblings(): List<Pair<Placed, Placed>> {
        val unpriced = labels.filter { !hasRowPrice(it) }
        return unpriced.flatMap { label -> Side.RIGHT.nearest(label.box, unpriced).map { label to it } }
    }

    private fun markPricesOfOtherTexts() {
        for (price in unowned) {
            val above = Side.ABOVE.nearest(price.box, names).firstOrNull()
            val isUnderText = above != null && Side.ABOVE.gap(price.box, above.box) <= textHeight
            // Nenhum rótulo está alinhado com o preço, e um texto qualquer está: o valor é dele.
            val isBesideText = Side.RIGHT.nearest(price.box, names).any { it.token.kind == TokenKind.OTHER }
            if (textOnTheLeft(price) != null || isUnderText || isBesideText) owners[price] = PriceOwner.OtherText
        }
    }

    // Cotações

    private fun quotesOf(label: Placed, byColumn: Set<Placed>): List<ReadQuote> {
        if (label.token.fuel == null) return emptyList()
        val own = prices.filter { !label.token.isFromList && owners[it] == PriceOwner.Label(label.token) }
        val (column, row) = own.partition { it in byColumn }
        val rowSources = listOf(label).filter { it.token.prices.isNotEmpty() } + row
        val groups = listOf(rowSources) + columnGroups(column)
        return groups.filter { it.isNotEmpty() }.map { group -> ReadQuote(label.token, group.map { it.token }) }
    }

    /**
     * Até duas linhas de preço sem nome próprio são o normal e o promocional. Com o nome de um posto
     * em cada linha, ou com mais linhas, cada uma é uma oferta.
     */
    private fun columnGroups(prices: List<Placed>): List<List<Placed>> {
        val lines = lines(prices)
        val areOffers = lines.size > 2 || lines.any { textOnTheLeft(it.first()) != null }
        return if (areOffers) lines else listOf(lines.flatten())
    }

    private fun lines(prices: List<Placed>): List<List<Placed>> {
        val lines = mutableListOf<MutableList<Placed>>()
        for (price in prices.sortedBy { it.box.top }) {
            val line = lines.lastOrNull()?.takeIf { it.first().box.sharesRowWith(price.box) }
            if (line != null) line += price else lines += mutableListOf(price)
        }
        return lines.map { line -> line.sortedBy { it.box.left } }
    }

    private fun isPaidForFuel(value: Placed): Boolean =
        value.token.kind == TokenKind.AMOUNT && value.token.exceedsPriceRange &&
            Side.LEFT.nearest(value.box, names + prices).any { it.token.isKnownFuel }

    private companion object {
        /** Mais longe que isto, na vertical, um nome já não é daquele preço. */
        const val MAX_COLUMN_GAP = 4
    }
}
