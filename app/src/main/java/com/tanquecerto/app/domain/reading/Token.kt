package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter

internal enum class TokenKind {
    /** Dá nome a preços. Pode trazer os próprios preços no mesmo texto. */
    LABEL,

    /** Fala de combustível sem dar nome a um preço: "Histórico · Gasolina", "Etanol ou gasolina?". */
    MENTION,

    /** Só um ou mais preços, com ou sem "R$", "/L" e palavras de preço. */
    PRICE,

    /** Só um valor, como [PRICE], mas que não é preço por litro: fora da faixa, ou uma hora. */
    AMOUNT,

    /** "R$", "Promocional", "o litro": parte de um preço que veio em pedaços. */
    PRICE_WORDS,

    /** Desconto, cupom ou cashback. */
    DISCOUNT,

    /** Anuncia um valor que não é preço por litro: total, saldo, média, distância, horário. */
    OTHER_AMOUNT,

    /** "Há 7 dias", "Atualizado hoje": acompanha o preço sem mudar de quem ele é. */
    FRESHNESS,

    OTHER
}

/** Um texto da tela já interpretado. A igualdade é por identidade: textos iguais são aparições diferentes. */
internal class Token(
    /** Ordem na árvore. */
    val index: Int,
    /** Texto normalizado. */
    val text: String,
    /** Como o Android informou, mesmo que não preste. */
    val bounds: ScreenBox?,
    val kind: TokenKind,
    val label: FuelLabel?,
    val prices: List<PricePerLiter>,
    val hasNumber: Boolean,
    /** Traz um valor acima de qualquer preço por litro. */
    val exceedsPriceRange: Boolean,
    /** Tirado de um texto que lista vários combustíveis: já tem os preços dele, e não recebe outros. */
    val isFromList: Boolean = false,
    /** Os combustíveis que interessam a esta leitura. Os rótulos dos outros valem como os do GNV. */
    private val read: Collection<FuelType> = FuelType.entries
) {
    /** `null` fora da tela e quando a posição não é conhecida. */
    val box: ScreenBox? get() = bounds?.takeUnless(ScreenBox::isEmpty)

    /** Só nos rótulos de combustível que esta leitura aceita. */
    val fuel: Fuel?
        get() = if (kind == TokenKind.LABEL) (label as? FuelLabel.Known)?.fuel?.takeIf { it.type in read } else null

    /** Dá nome a preços de um combustível que o app conhece, aceito ou não nesta leitura. */
    val isKnownFuel: Boolean get() = kind == TokenKind.LABEL && label is FuelLabel.Known

    val isAdditive: Boolean get() = (label as? FuelLabel.Known)?.isAdditive == true

    /** O mesmo texto, em uma leitura que só aceita [types]. */
    fun reading(types: Collection<FuelType>) =
        Token(index, text, bounds, kind, label, prices, hasNumber, exceedsPriceRange, isFromList, types)

    /** Um valor sozinho no texto, seja ou não de preço por litro. */
    val isAmount: Boolean get() = kind == TokenKind.PRICE || kind == TokenKind.AMOUNT

    /** Um valor cujo nome está no texto anterior: "de desconto" depois de "R$ 2,00". */
    val completesPreviousAmount: Boolean
        get() = kind == TokenKind.DISCOUNT && !hasNumber && text.startsWith("de ")
}
