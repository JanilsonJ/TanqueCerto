package com.tanquecerto.app.domain.reading

/** De quem a posição diz que é um preço. */
internal sealed interface PriceOwner {
    data class Label(val token: Token) : PriceOwner

    /** Outro texto dá nome ao valor: produto, total, desconto, posto. */
    data object OtherText : PriceOwner

    /** As posições não decidem. [nearest] é o rótulo mais perto, quando há um claramente mais perto. */
    data class Unsure(val nearest: Token?) : PriceOwner
}

/** O texto que pode dar nome a um preço em uma direção. */
internal class NameCandidate(
    /** `null` quando há mais de um rótulo à mesma vista. */
    val name: Placed?,
    /** Distância até o nome; numa pilha de preços, a do mais perto dele. */
    val gap: Int,
    /** Distância deste preço até o nome, sem descontar a pilha. */
    val distance: Int = gap,
    /** O rótulo já tem preço: este seria mais um, e a posição sozinha não basta para dizer isso. */
    val alreadyPriced: Boolean = false
)

/** Um preço e os nomes possíveis antes (à esquerda ou acima) e depois dele (à direita ou abaixo). */
internal class PriceNames(val price: Placed, val before: NameCandidate?, val after: NameCandidate?)

/**
 * Decide se os nomes vêm antes ou depois dos preços. Um preço entre dois nomes não diz de quem é; o
 * conjunto diz: numa lista em que o nome vem antes, o último nome teria de ficar sem preço para que
 * a outra direção fizesse sentido. Vale a única direção que dá nome a todo preço e preço a todo
 * rótulo, sem deixar nenhum bem mais perto do rótulo do outro lado. Se nenhuma ou as duas servem, o
 * preço fica sem dono certo.
 *
 * Um texto cortado pela borda da tela não vota: o par dele pode estar do outro lado.
 *
 * A mesma tela não põe um nome antes e outro depois: se os grupos provam direções opostas, nenhum
 * prova nada. Se provam uma só, ela também dá o dono dos preços de outros produtos.
 */
internal class NameMatcher(
    private val before: Side,
    private val after: Side,
    /** Altura do texto, para medir distâncias; `null` quando a distância não diz nada (na linha). */
    private val textHeight: Int?,
    /** O que viria deste lado do texto está fora da tela. */
    private val isCutOff: (Placed, Side) -> Boolean
) {
    private enum class Direction(val of: (PriceNames) -> NameCandidate?, val opposite: (PriceNames) -> NameCandidate?) {
        BEFORE(PriceNames::before, PriceNames::after),
        AFTER(PriceNames::after, PriceNames::before)
    }

    /**
     * Um preço longe de rótulos e de nomes na direção provada fica sem resposta. [labels] são todos os
     * rótulos que esperam preço; [siblings], os que valem ou caem juntos.
     */
    fun match(
        prices: List<PriceNames>, labels: List<Placed> = emptyList(), siblings: List<Pair<Placed, Placed>> = emptyList()
    ): Map<Placed, PriceOwner> {
        val groups = DisjointGroups<Placed>()
        for (item in prices) {
            groups.add(item.price)
            for (candidate in listOfNotNull(item.before, item.after)) {
                candidate.name?.let { groups.join(item.price, it) }
            }
        }
        siblings.forEach { (one, other) -> groups.join(one, other) }
        val labelsByGroup = groups.members().filter { it.token.kind == TokenKind.LABEL }.groupBy(groups::rootOf)
        val (withLabel, others) = prices.groupBy { groups.rootOf(it.price) }.entries
            .partition { it.key in labelsByGroup }
        val directions = withLabel.associate { (root, members) ->
            members to directionOf(members, labelsByGroup.getValue(root))
        }
        val proven = directions.values.filterNotNull().distinct().singleOrNull()
        val owners = mutableMapOf<Placed, PriceOwner>()
        for ((members, direction) in directions) {
            for (item in members) {
                when {
                    direction == null || direction != proven -> owners[item.price] = unsure(item, members)
                    // O nome ficou fora da tela: só a ordem sabe qual é.
                    itsNameIsCutOff(item, direction) -> Unit
                    else -> owners[item.price] = owner(item, members, direction)
                }
            }
        }
        if (proven != null && isLoneClue(owners, labels.filterNot { itsPriceIsCutOff(it, proven) })) {
            for (item in prices.filter { owners[it.price] is PriceOwner.Label && isAsCloseToOtherText(it, proven) }) {
                owners[item.price] = unsure(item, prices)
            }
        }
        for (item in others.flatMap { it.value }) {
            if (proven?.of(item)?.name != null) owners[item.price] = PriceOwner.OtherText
        }
        return owners
    }

    /** Só um rótulo ganhou preço e outro ficou sem: nada mais na tela confirma a direção. */
    private fun isLoneClue(owners: Map<Placed, PriceOwner>, labels: List<Placed>): Boolean =
        labels.size > 1 && owners.values.filterIsInstance<PriceOwner.Label>().distinct().size == 1

    /** Em "Etanol", "6,50" e "Café", o valor tanto pode ser do nome de cima quanto do de baixo. */
    private fun isAsCloseToOtherText(item: PriceNames, direction: Direction): Boolean {
        val chosen = direction.of(item) ?: return false
        val opposite = direction.opposite(item) ?: return false
        return opposite.name?.token?.kind == TokenKind.OTHER && opposite.gap <= chosen.gap
    }

    private fun directionOf(prices: List<PriceNames>, labels: List<Placed>): Direction? {
        val named = prices.flatMap { listOfNotNull(it.before, it.after) }
        val waiting = labels.toSet() - named.filter { it.alreadyPriced }.mapNotNull { it.name }.toSet()
        return Direction.entries.singleOrNull { direction ->
            explains(prices, waiting, direction) && prices.none { isCloserToOtherLabel(it, direction) } &&
                prices.none { isLeftForAFartherPrice(it, prices, direction) }
        }
    }

    private fun isLabel(candidate: NameCandidate?): Boolean = candidate?.name?.token?.kind == TokenKind.LABEL

    /** O preço está bem mais perto do rótulo do outro lado que do nome desta direção. */
    private fun isCloserToOtherLabel(item: PriceNames, direction: Direction): Boolean {
        val chosen = direction.of(item) ?: return false
        val opposite = direction.opposite(item) ?: return false
        return textHeight != null && opposite.name?.token?.kind == TokenKind.LABEL && !opposite.alreadyPriced &&
            opposite.gap * CLEARLY_CLOSER < chosen.gap
    }

    /** O nome deste preço estaria fora da tela, e o rótulo encostado nele ficaria com um preço mais longe. */
    private fun isLeftForAFartherPrice(item: PriceNames, prices: List<PriceNames>, direction: Direction): Boolean {
        val beside = direction.opposite(item) ?: return false
        return textHeight != null && isLabel(beside) && !beside.alreadyPriced && itsNameIsCutOff(item, direction) &&
            prices.mapNotNull(direction.of).any { it.name === beside.name && it.gap > beside.gap }
    }

    /** O que está fora da tela não conta: nem o nome de um preço, nem o preço de um rótulo. */
    private fun explains(prices: List<PriceNames>, waiting: Set<Placed>, direction: Direction): Boolean {
        val names = prices.filterNot { itsNameIsCutOff(it, direction) }.map { direction.of(it)?.name ?: return false }
        return names.isNotEmpty() && names.containsAll(waiting.filterNot { itsPriceIsCutOff(it, direction) })
    }

    private fun itsNameIsCutOff(item: PriceNames, direction: Direction): Boolean =
        direction.of(item) == null && isCutOff(item.price, if (direction == Direction.BEFORE) before else after)

    private fun itsPriceIsCutOff(label: Placed, direction: Direction): Boolean =
        isCutOff(label, if (direction == Direction.BEFORE) after else before)

    private fun owner(item: PriceNames, prices: List<PriceNames>, direction: Direction): PriceOwner {
        val chosen = direction.of(item)
        val opposite = direction.opposite(item)
        val name = chosen?.name ?: return unsure(item, prices)
        // Colado no texto do outro lado e longe do escolhido: os sinais se contradizem.
        val isFar = textHeight != null && chosen.gap > textHeight &&
            opposite != null && opposite.gap * CLEARLY_CLOSER < chosen.gap
        return when {
            isFar -> unsure(item, prices)
            name.token.kind != TokenKind.LABEL -> PriceOwner.OtherText
            chosen.alreadyPriced -> PriceOwner.Unsure(name.token)
            else -> PriceOwner.Label(name.token)
        }
    }

    /** [prices] são os do mesmo grupo: um rótulo com outro preço bem mais perto, do outro lado, é daquele. */
    private fun unsure(item: PriceNames, prices: List<PriceNames>): PriceOwner {
        val (nearest, other) = listOf(item.before, item.after).sortedBy { it?.gap ?: Int.MAX_VALUE }
        val rivals = prices.mapNotNull { if (nearest === item.before) it.after else it.before }
        val isClear = nearest != null && (other == null || nearest.gap * CLEARLY_CLOSER < other.gap) &&
            rivals.none { it.name === nearest.name && it.gap * CLEARLY_CLOSER < nearest.gap }
        return PriceOwner.Unsure(nearest?.name?.token?.takeIf { isClear && it.kind == TokenKind.LABEL })
    }

    companion object {
        /** Quantas vezes mais perto um texto precisa estar para a diferença valer como sinal. */
        const val CLEARLY_CLOSER = 1.5
    }
}

/** Conjuntos que se juntam quando dois elementos se relacionam. */
private class DisjointGroups<T> {
    private val parents = mutableMapOf<T, T>()

    fun add(item: T) {
        parents.putIfAbsent(item, item)
    }

    fun join(one: T, other: T) {
        add(one)
        add(other)
        parents[rootOf(one)] = rootOf(other)
    }

    fun members(): Set<T> = parents.keys

    fun rootOf(item: T): T {
        var root = item
        while (true) {
            val parent = parents.getValue(root)
            if (parent == root) break
            root = parent
        }
        // Encurta o caminho para as próximas buscas.
        var current = item
        while (current != root) current = parents.put(current, root) ?: root
        return root
    }
}
