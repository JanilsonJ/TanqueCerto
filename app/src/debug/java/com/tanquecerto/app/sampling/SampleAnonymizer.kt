package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.domain.reading.TextJoiner
import com.tanquecerto.app.domain.reading.Token
import com.tanquecerto.app.domain.reading.TokenKind
import com.tanquecerto.app.domain.reading.Tokenizer
import com.tanquecerto.app.domain.reading.normalized

/**
 * Tira de uma tela tudo que não serve para testar o leitor. Fica o que ele entende: combustíveis,
 * palavras de preço, unidades e números com cara de preço do litro. O resto vira `aaa`, e os outros
 * números viram noves (ou zeros, se menores que R$ 1), para a tela continuar com a mesma forma.
 *
 * É uma lista do que fica, não do que sai: um dado pessoal desconhecido não passa por ela. O que ela
 * não reconhece é um valor pessoal entre R$ 1 e R$ 15 sem nada ao lado que o identifique.
 */
internal object SampleAnonymizer {
    private const val MASKED_WORD = "aaa"

    /** Mais pedaços que isto não formam um preço: "R$ 4", ",09" e "9". */
    private const val MAX_PRICE_PIECES = 4

    private val wordOrNumber = Regex("\\d+(?:[.,]\\d+)+|[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*")
    private val units = setOf("km", "m", "l", "lt", "litros", "h", "min", "dia", "dias", "mes", "meses", "semana")

    fun anonymize(texts: List<ScreenText>): List<ScreenText> {
        val readable = texts.filter { normalized(it.text).isNotEmpty() }
        val tokens = Tokenizer.tokenize(readable)
        val pieces = pricePieces(readable)
        return readable.mapIndexed { index, source ->
            val token = tokens[index]
            val keepsNumbers = index in pieces || (token.prices.isNotEmpty() && !isNamedAsOtherAmount(tokens, index))
            source.copy(text = mask(source.text, token, keepsNumbers))
        }
    }

    private fun mask(text: String, token: Token, keepsNumbers: Boolean): String {
        // Abaixo da faixa de preço, um nove levaria o valor para dentro dela.
        val digit = if (token.kind == TokenKind.AMOUNT && !token.exceedsPriceRange) '0' else '9'
        return wordOrNumber.replace(text) { match ->
            val word = normalized(match.value)
            when {
                word.first().isDigit() && word.none(Char::isLetter) ->
                    if (keepsNumbers || isFuelGrade(word, token)) match.value else maskDigits(match.value, digit)
                word in Tokenizer.vocabulary || word in units -> match.value
                else -> MASKED_WORD
            }
        }
    }

    private fun maskDigits(number: String, digit: Char): String =
        number.map { if (it.isLetterOrDigit()) digit else it }.joinToString("")

    /** O "10" de "Diesel S-10". */
    private fun isFuelGrade(number: String, token: Token) = token.label != null && number in Tokenizer.vocabulary

    /** "Saldo" e "R$ 12,50" em textos separados. */
    private fun isNamedAsOtherAmount(tokens: List<Token>, index: Int): Boolean {
        val name = tokens.subList(0, index).lastOrNull { it.kind != TokenKind.PRICE_WORDS } ?: return false
        return name.kind == TokenKind.OTHER_AMOUNT && !name.hasNumber
    }

    /** Índices dos textos que só juntos formam um preço. */
    private fun pricePieces(texts: List<ScreenText>): Set<Int> = texts.indices.flatMap { start ->
        val longest = minOf(MAX_PRICE_PIECES, texts.size - start)
        val length = (longest downTo 2).firstOrNull { isOnePrice(texts.subList(start, start + it)) } ?: 0
        start until start + length
    }.toSet()

    private fun isOnePrice(pieces: List<ScreenText>): Boolean {
        val joined = TextJoiner.join(pieces).singleOrNull() ?: return false
        return Tokenizer.tokenize(listOf(joined)).single().kind == TokenKind.PRICE
    }
}
