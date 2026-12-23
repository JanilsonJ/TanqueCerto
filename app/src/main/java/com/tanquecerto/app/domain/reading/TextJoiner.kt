package com.tanquecerto.app.domain.reading

import kotlin.math.max
import kotlin.math.min

/**
 * Junta textos que a tela mostra como um só e a árvore entrega em pedaços: "4," + "09" + "9" e
 * "Gasolina" + "Aditivada". Só com a posição: sem ela, "4," e "09" vizinhos na árvore podem ser
 * qualquer coisa, e o preço fica sem leitura.
 */
internal object TextJoiner {
    /** Espaço entre dois pedaços do mesmo número, em fração da altura do texto. */
    private const val MAX_FRAGMENT_GAP = 0.25

    /** Espaço entre duas palavras do mesmo nome, na linha ou de uma linha para a outra. */
    private const val MAX_WORD_GAP = 0.5

    private val priceStart = Regex("(r\\$ ?)?\\d{1,2}([.,]\\d{0,2})?")
    private val growingPrice = Regex("(r\\$ ?)?\\d{1,2}[.,]\\d{0,3}")
    private val wholePrice = Regex("(r\\$ ?)?\\d{1,2}[.,]\\d{2,3}")

    fun join(texts: List<ScreenText>): List<ScreenText> {
        val joined = mutableListOf<ScreenText>()
        var next = 0
        while (next < texts.size) {
            val run = priceRun(texts, next) ?: nameRun(texts, next)
            joined += run?.text ?: texts[next]
            next += run?.length ?: 1
        }
        return joined
    }

    private class Run(val text: ScreenText, val length: Int)

    /** O maior trecho a partir de [start] que forma um preço inteiro. */
    private fun priceRun(texts: List<ScreenText>, start: Int): Run? {
        val first = texts[start]
        var text = normalized(first.text)
        var box = first.box ?: return null
        if (!priceStart.matches(text)) return null
        var best: Run? = null
        var last: ScreenBox = box
        for (index in start + 1 until texts.size) {
            val piece = texts[index]
            val pieceBox = piece.box ?: break
            val digits = normalized(piece.text)
            // Sem a vírgula em um dos dois, "1" e "4,09" virariam 14,09, e "4" e "09" não são preço.
            if (',' !in text && '.' !in text && digits.firstOrNull()?.isDigit() == true) break
            text += digits
            if (!growingPrice.matches(text) || !isRightAfter(last, pieceBox, MAX_FRAGMENT_GAP)) break
            box = box.union(pieceBox)
            last = pieceBox
            if (wholePrice.matches(text)) best = Run(ScreenText(text, box), index - start + 1)
        }
        return best
    }

    private fun nameRun(texts: List<ScreenText>, start: Int): Run? {
        var name = normalized(texts[start].text)
        var box = texts[start].box ?: return null
        var length = 1
        while (start + length < texts.size) {
            val next = texts[start + length]
            val nextBox = next.box ?: break
            val whole = FuelNames.qualified(name, normalized(next.text)) ?: break
            if (!isSameName(box, nextBox, texts)) break
            name = whole
            box = box.union(nextBox)
            length++
        }
        return if (length > 1) Run(ScreenText(name, box), length) else null
    }

    private fun isSameName(name: ScreenBox, next: ScreenBox, texts: List<ScreenText>): Boolean {
        if (isRightAfter(name, next, MAX_WORD_GAP)) return true
        val gap = next.top - name.bottom
        val isRightBelow = name.sharesColumnWith(next) && gap >= 0 && gap <= min(name.height, next.height) * MAX_WORD_GAP
        // Em uma lista de combustíveis, "Etanol" e "Comum" também ficam um sobre o outro, mas cada
        // um tem o seu preço na linha.
        return isRightBelow && texts.none { text ->
            text.box != null && text.box.sharesRowWith(name) != text.box.sharesRowWith(next) &&
                Tokenizer.price.containsMatchIn(text.text)
        }
    }

    private fun isRightAfter(box: ScreenBox, next: ScreenBox, maxGap: Double): Boolean {
        // O terceiro dígito do preço costuma ser menor: a referência é o texto maior.
        val tolerance = max(box.height, next.height) * maxGap
        return box.sharesRowWith(next) && next.left - box.right in -tolerance.toInt()..tolerance.toInt()
    }

    private fun ScreenBox.union(other: ScreenBox) = ScreenBox(
        min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom)
    )
}
