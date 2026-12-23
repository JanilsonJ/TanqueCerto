package com.tanquecerto.app.domain.reading

import kotlin.math.max
import kotlin.math.min

/** Um texto com posição em que se pode confiar. */
internal class Placed(val token: Token, val box: ScreenBox)

/** Os textos visíveis e onde a tela os corta. Só existe se as posições prestam. */
internal class ScreenLayout private constructor(
    val placed: List<Placed>,
    val area: VisibleArea,
    /** Há nomes de combustível fora da tela, então cada preço da lista tem o seu nome junto dele. */
    val hidesLabels: Boolean
) {
    companion object {
        /** A partir desta fração do menor, um texto está em cima do outro, e não só encostado. */
        private const val MAX_OVERLAP = 0.3

        /**
         * Uma tela cheia tem umas poucas centenas de textos. O custo cresce com o quadrado deles, e a
         * leitura roda na thread da interface: acima disto, só a ordem é usada.
         */
        const val MAX_TEXTS = 400

        /** Quantas vezes mais alta que o texto é a caixa que o contém. */
        private const val CONTAINER_HEIGHT_RATIO = 2

        /**
         * Os textos com posição, sem as repetições da árvore: o nó com `text` e `contentDescription`, o
         * da WebView que repete o texto do filho e a descrição que cobre um cartão inteiro.
         *
         * Devolve `null` quando textos sem relação ocupam o mesmo lugar. Isso não existe em tela
         * nenhuma: é posição que ficou velha depois de rolar, ou outra tela ainda viva por baixo desta.
         * Nos dois casos não dá para saber quais são os textos errados.
         */
        fun of(tokens: List<Token>): ScreenLayout? {
            val placed = tokens.mapNotNull { token -> token.box?.let { Placed(token, it) } }
            if (placed.size > MAX_TEXTS) return null
            val repeated = mutableSetOf<Placed>()
            val partsOf = mutableMapOf<Placed, MutableList<Placed>>()
            forEachOverlap(placed) { one, other ->
                val outer = if (one.area >= other.area) one else other
                val inner = if (outer === one) other else one
                val longer = if (one.token.text.length >= other.token.text.length) one else other
                val shorter = if (longer === one) other else one
                when {
                    one.token.text == other.token.text -> repeated += outer
                    shorter.token.text in longer.token.text -> partsOf.getOrPut(longer) { mutableListOf() }.add(shorter)
                    isContainer(outer, inner) -> repeated += outer
                    else -> return null
                }
            }
            for ((whole, parts) in partsOf) {
                if (saysNothingNew(whole.token, parts.map { it.token })) repeated += whole else repeated += parts
            }
            val visible = placed.filter { it !in repeated }
            val hidesLabels = tokens.any { it.box == null && it.kind == TokenKind.LABEL }
            return ScreenLayout(visible, VisibleArea.of(tokens, visible), hidesLabels)
        }

        /** Percorre de cima para baixo, comparando só com quem ainda está na mesma altura. */
        private inline fun forEachOverlap(placed: List<Placed>, action: (Placed, Placed) -> Unit) {
            val sorted = placed.sortedBy { it.box.top }
            for ((index, one) in sorted.withIndex()) {
                for (next in index + 1 until sorted.size) {
                    val other = sorted[next]
                    if (other.box.top >= one.box.bottom) break
                    if (overlap(one.box, other.box) >= min(one.area, other.area) * MAX_OVERLAP) action(one, other)
                }
            }
        }

        private fun overlap(one: ScreenBox, other: ScreenBox): Long {
            val width = min(one.right, other.right) - max(one.left, other.left)
            val height = min(one.bottom, other.bottom) - max(one.top, other.top)
            return if (width <= 0 || height <= 0) 0 else width.toLong() * height
        }

        /** A descrição de um cartão não é texto na tela, desde que não traga um nome ou preço só dela. */
        private fun isContainer(outer: Placed, inner: Placed): Boolean {
            val saysSomething = outer.token.kind == TokenKind.LABEL || outer.token.isAmount
            return !saysSomething && outer.box.height >= inner.box.height * CONTAINER_HEIGHT_RATIO
        }

        private fun saysNothingNew(whole: Token, parts: List<Token>): Boolean =
            (whole.label == null || parts.any { it.label != null }) &&
                parts.flatMap { it.prices }.containsAll(whole.prices)

        private val Placed.area: Long get() = box.width.toLong() * box.height
    }
}
