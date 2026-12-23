package com.tanquecerto.app.domain.reading

/**
 * Um texto só com vários combustíveis, como "GAS 5,28 ETA 4,33": a linha de um print ou a descrição de
 * um cartão inteiro. Lido como um rótulo, daria a um combustível os preços dos outros. A regra é a
 * mesma para a tela e para o print: cada nome seguido dos preços dele, e nada mais no texto.
 *
 * Os textos chegam normalizados por [normalized].
 */
internal object FuelListText {
    /** O normal e o promocional. */
    private const val MAX_PRICES = 2

    /** O próprio texto, quando traz um combustível só; vazio, quando não dá para saber de quem é cada preço. */
    fun split(source: ScreenText): List<ScreenText> {
        val text = source.text
        val prices = Tokenizer.price.findAll(text).map { it.range }.toList()
        if (prices.isEmpty()) return listOf(source)
        val gaps = prices.mapIndexed { index, price ->
            val start = if (index == 0) 0 else prices[index - 1].last + 1
            start to text.substring(start, price.first)
        }
        val names = gaps.filter { (_, gap) -> Tokenizer.labelIn(gap) != null }
        val last = Tokenizer.labelIn(text.substring(prices.last().last + 1))
        val isOnePair = names.size == 1 && names.single() === gaps.first() &&
            (last == null || Tokenizer.labelIn(text) == Tokenizer.labelIn(gaps.first().second))
        return when {
            names.isEmpty() || isOnePair -> listOf(source)
            last != null || names.first() !== gaps.first() -> emptyList()
            names.drop(1).any { (_, gap) -> FuelNames.hasGradeBeforeName(gap) } -> emptyList()
            else -> {
                val starts = listOf(0) + names.drop(1).map { (start, gap) ->
                    start + (FuelNames.startIn(gap) ?: return emptyList())
                }
                val ends = starts.drop(1) + text.length
                val pieces = starts.zip(ends).map { (start, end) -> source.slice(start, end) }
                if (pieces.all(::isPair)) pieces else emptyList()
            }
        }
    }

    /**
     * Os nós de dentro do cartão trazem os mesmos nomes e preços que a descrição dele: ela não diz nada
     * novo, e são eles que têm posição de verdade.
     */
    fun isRepeatedInside(card: ScreenText, pieces: List<ScreenText>, texts: List<ScreenText>): Boolean {
        val box = card.box?.takeUnless { it.isEmpty } ?: return false
        val inside = texts.filter { it.box != null && !it.box.isEmpty && it.box != box && box.contains(it.box) }
            .flatMap(::split)
        val labels = inside.map { Tokenizer.labelIn(it.text) }.toSet()
        val prices = inside.flatMap { pricesOf(it.text) }.toSet()
        return pieces.all { Tokenizer.labelIn(it.text) in labels && prices.containsAll(pricesOf(it.text)) }
    }

    private fun isPair(piece: ScreenText): Boolean =
        Tokenizer.labelIn(piece.text) != FuelLabel.Unclear && Tokenizer.isPriceText(piece.text, hasLabel = true) &&
            pricesOf(piece.text).size <= MAX_PRICES

    private fun pricesOf(text: String): List<String> = Tokenizer.price.findAll(text).map { it.value }.toList()

    /** Com o pedaço da caixa destes caracteres, como se todos tivessem a mesma largura. */
    private fun ScreenText.slice(start: Int, end: Int) = ScreenText(
        text.substring(start, end).trim(),
        box?.let {
            if (it.isEmpty) it else it.copy(
                left = it.left + it.width * start / text.length, right = it.left + it.width * end / text.length
            )
        }
    )

    private fun ScreenBox.contains(other: ScreenBox): Boolean =
        other.left >= left && other.right <= right && other.top >= top && other.bottom <= bottom
}
