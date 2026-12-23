package com.tanquecerto.app.domain.reading

/**
 * Onde a lista continua fora da tela. O Android corta a caixa de cada texto na borda da área que
 * rola: o que passou dela vem com a caixa invertida, e o que está em cima dela vem só com a fatia
 * visível. O nome ou o preço que faltam perto de uma borda podem existir do outro lado.
 */
internal class VisibleArea private constructor(private val edges: Map<Side, Set<Int>>) {

    /** Nada visível separa a caixa da borda deste lado: o que viria depois dela está fora da tela. */
    fun endsAfter(box: ScreenBox, side: Side, among: List<Placed>): Boolean {
        val edge = edgesOn(side, box).minOrNull() ?: return false
        return among.none { it.box !== box && side.holds(box, it.box) && side.gap(box, it.box) < edge }
    }

    /** A caixa encosta em uma borda: pode ser só uma fatia do texto. */
    fun mayCut(box: ScreenBox): Boolean = Side.entries.any { 0 in edgesOn(it, box) }

    /** Há uma borda entre os dois: [other] está em uma parte da tela que não rola junto. */
    fun separates(box: ScreenBox, other: ScreenBox, side: Side): Boolean =
        edgesOn(side, box).any { it <= side.gap(box, other) }

    /** Distâncias até as bordas de um lado, só das que a caixa ainda não passou. */
    private fun edgesOn(side: Side, box: ScreenBox): List<Int> =
        edges[side].orEmpty().map { side.distance(box, it) }.filter { it >= 0 }

    companion object {
        /** Um texto mais baixo que esta fração dos outros do mesmo tipo está cortado. */
        private const val MAX_SLICE_SHARE = 0.75

        fun of(tokens: List<Token>, placed: List<Placed>): VisibleArea {
            val edges = mutableMapOf<Side, MutableSet<Int>>()
            fun add(side: Side, edge: Int) {
                edges.getOrPut(side) { mutableSetOf() } += edge
            }
            if (placed.isNotEmpty()) {
                val middleX = median(placed.map { (it.box.left + it.box.right) / 2 })
                val middleY = median(placed.map { (it.box.top + it.box.bottom) / 2 })
                for (bounds in tokens.mapNotNull { it.bounds }) {
                    // Sem largura nem altura, não há posição nenhuma: a caixa é zero.
                    if (bounds.width == 0 && bounds.height == 0) continue
                    // Invertida, uma das medidas é a borda, e a outra é onde o texto estaria.
                    if (bounds.top >= bounds.bottom) {
                        if (bounds.bottom > middleY) add(Side.BELOW, bounds.bottom) else add(Side.ABOVE, bounds.top)
                    }
                    if (bounds.left >= bounds.right) {
                        if (bounds.right > middleX) add(Side.RIGHT, bounds.right) else add(Side.LEFT, bounds.left)
                    }
                }
            }
            slices(placed).forEach { (side, edge) -> add(side, edge) }
            return VisibleArea(edges)
        }

        /** Listas que não informam o que está fora da tela: resta a fatia, que é o último texto da lista. */
        private fun slices(placed: List<Placed>): List<Pair<Side, Int>> {
            val content = placed.filter { it.token.kind == TokenKind.LABEL || it.token.kind == TokenKind.PRICE }
            return content.groupBy { it.token.kind }.values.flatMap { sameKind ->
                val height = median(sameKind.map { it.box.height })
                sameKind.filter { it.box.height < height * MAX_SLICE_SHARE }.mapNotNull { slice ->
                    when {
                        content.all { it.box.bottom <= slice.box.bottom } -> Side.BELOW to slice.box.bottom
                        content.all { it.box.top >= slice.box.top } -> Side.ABOVE to slice.box.top
                        else -> null
                    }
                }
            }
        }

        private fun median(values: List<Int>): Int = values.sorted()[values.size / 2]
    }
}
