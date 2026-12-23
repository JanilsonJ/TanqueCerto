package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenParser

private const val TEXT_HEIGHT = 20
private const val LETTER_WIDTH = 10

/** Um texto com a caixa do tamanho dele, para desenhar telas nos testes. */
internal fun at(
    text: String, left: Int, top: Int, width: Int = text.length * LETTER_WIDTH, height: Int = TEXT_HEIGHT
) = ScreenText(text, ScreenBox(left, top, left + width, top + height))

/** A parte da caixa que cabe em [area], como o Android informa: fora dela, sai invertida. */
internal fun ScreenText.clippedTo(area: ScreenBox): ScreenText = copy(
    box = box?.let {
        ScreenBox(
            maxOf(it.left, area.left), maxOf(it.top, area.top), minOf(it.right, area.right), minOf(it.bottom, area.bottom)
        )
    }
)

internal fun read(vararg texts: ScreenText): Map<Fuel, List<PriceQuote>> = ScreenParser.parse(texts.toList()).quotes

internal fun readInOrder(vararg texts: ScreenText) = read(*texts.map { it.copy(box = null) }.toTypedArray())

internal fun quote(regular: Int, promo: Int? = null) = PriceQuote(PricePerLiter(regular), promo?.let(::PricePerLiter))
