package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import java.text.Normalizer
import java.util.Locale

private val diacritics = Regex("\\p{M}+")
private val spaces = Regex("\\s+")

/** NFKD também troca o espaço inseparável por espaço e o "9" sobrescrito do preço por "9". */
internal fun normalized(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKD)
        .replace(diacritics, "")
        .lowercase(Locale.ROOT)
        .replace(spaces, " ")
        .trim()

/** Diz o que é cada texto. A relação entre eles, na ordem ou na posição, é assunto dos leitores. */
internal object Tokenizer {
    /** Um rótulo tolera marca ou complemento desconhecido; mais que isso é uma frase. */
    private const val MAX_UNKNOWN_LABEL_WORDS = 2

    val price = Regex("(?<![\\d.,])\\d+[.,]\\d{2,3}(?![.,]?\\d)")
    private val currencyOrUnit = Regex("\\br\\$|/\\s*(litro|lt|l)\\b|\\bvalor do litro\\b")

    /** Sinal na frente do valor indica desconto, crédito ou diferença, não preço. */
    private val signedAmount = Regex("^[-−–+] ?(?=r\\$|\\d)|(?<![\\p{L}\\p{N}])[-−–](?=r\\$|\\d)")
    private val wordSeparators = Regex("[^\\p{L}\\p{N}%+]+")

    private val priceWords = setOf(
        "litro", "o", "por", "de", "da", "do", "a", "partir", "preco", "precos", "normal", "promocional",
        "promo", "no", "app", "bomba", "vista", "pix", "dinheiro", "debito", "credito", "cartao", "em", "ou", "e"
    )
    private val discountWords = setOf(
        "desconto", "descontos", "cashback", "cupom", "cupons", "ganhe", "economize", "economiza", "economia"
    )
    private val otherAmountWords = setOf(
        "total", "subtotal", "saldo", "taxa", "troco", "parcela", "distancia", "diferenca", "trajeto",
        "media", "medio", "minimo", "maximo", "tipico", "custo", "consumo", "tanque", "valor", "alvo"
    )
    private val freshnessWords = setOf("atualizado", "atualizada", "hoje", "ontem", "agora", "ha", "atras")

    /** Palavras que o leitor entende. O resto de uma tela não influi na leitura, só ocupa lugar. */
    val vocabulary: Set<String> =
        FuelNames.words + priceWords + discountWords + otherAmountWords + freshnessWords + PurchaseScreen.words +
            setOf("r", "lt", "l", "seu", "meu", "as", "das", "ate", "desde", "abastecido", "abastecida", "pago")

    private val discount = Regex("\\b(${discountWords.joinToString("|")})\\b")

    /** O nome do valor vem no começo ("Total", "Preço médio") ou deixa a frase aberta ("Atualizado às"). */
    private val otherAmount = Regex(
        "^((seu|meu|preco|valor) )?(${otherAmountWords.joinToString("|")})\\b" +
            "|\\b(as|das|ate|desde|abastecid[oa]|pago|alvo)$"
    )
    private val freshness = Regex("^(atualizad[oa]|hoje|ontem|agora)\\b|\\bha \\d+ |\\batras$")

    /** Sem "R$" e com ponto, "8.45" tanto pode ser preço quanto hora. */
    private val clockTime = Regex("([01]?\\d|2[0-3])\\.[0-5]\\d")

    private class Source(val text: ScreenText, val isFromList: Boolean = false, val isUnclear: Boolean = false)

    fun tokenize(texts: List<ScreenText>): List<Token> {
        val sources = sourcesOf(texts.map { it.copy(text = normalized(it.text)) }.filter { it.text.isNotEmpty() })
        val readable = sources.map { it.text }
        val shortNames = trustedShortNames(readable)
        val clockTimes = clockTimes(readable)
        val labels = sources.map {
            if (it.isUnclear) FuelLabel.Unclear else FuelNames.labelOf(it.text.text) ?: shortNames[it.text.text]
        }
        val trustsBareDiesel = isAboutFuel(readable, labels)
        return sources.mapIndexed { index, source ->
            val text = source.text
            val label = labels[index]
            // "S10" sem contexto descarta o que vier depois, mas não diz que é diesel.
            val isDoubtful = label is FuelLabel.Known && !trustsBareDiesel && FuelNames.isBareDieselGrade(text.text)
            val trusted = if (isDoubtful) FuelLabel.Unsupported else label
            token(index, text, trusted, isClockTime = text.text in clockTimes, source.isFromList)
        }
    }

    private fun sourcesOf(texts: List<ScreenText>): List<Source> = texts.flatMap { text ->
        val pieces = FuelListText.split(text)
        when {
            pieces.isEmpty() -> listOf(Source(text, isUnclear = true))
            pieces.size == 1 -> listOf(Source(text))
            FuelListText.isRepeatedInside(text, pieces, texts) -> emptyList()
            else -> pieces.map { Source(it, isFromList = true) }
        }
    }

    /** Como [FuelNames.labelOf], aceitando também "GAS" e "ETA" sozinhos. */
    fun labelIn(text: String): FuelLabel? = FuelNames.labelOf(text) ?: FuelNames.shortNameOf(meaningfulWords(text))

    /**
     * Outro combustível pelo nome, ou duas variações diferentes ("S10" e "S500", "S10" e "Aditivada").
     * "Comum" não conta: pode ser só o resto do nome do S10.
     */
    private fun isAboutFuel(texts: List<ScreenText>, labels: List<FuelLabel?>): Boolean {
        val fuels = labels.mapNotNull { (it as? FuelLabel.Known)?.fuel }.toSet() - Fuel.REGULAR
        return fuels.size > 1 || texts.any { FuelNames.namesFuel(it.text) }
    }

    /** "GAS" e "ETA" só valem quando a tela usa as abreviações dos dois combustíveis, ou "GAS ADT". */
    private fun trustedShortNames(texts: List<ScreenText>): Map<String, FuelLabel> {
        val found = texts.mapNotNull { text ->
            FuelNames.shortNameOf(meaningfulWords(text.text))?.let { text.text to it }
        }.toMap()
        val isTrusted = found.values.distinct().size > 1 || texts.any { FuelNames.isGradeOfShortName(it.text) }
        return if (isTrusted) found else emptyMap()
    }

    /** Se os preços da tela usam vírgula, um "8.45" solto no meio deles é hora. */
    private fun clockTimes(texts: List<ScreenText>): Set<String> {
        val prices = texts.map { it.text }.filter { isPriceText(it, hasLabel = false) && price.containsMatchIn(it) }
        return if (prices.any { ',' in it }) prices.filter(clockTime::matches).toSet() else emptySet()
    }

    private fun token(
        index: Int, source: ScreenText, label: FuelLabel?, isClockTime: Boolean, isFromList: Boolean
    ): Token {
        val text = source.text
        val isPriceText = !isClockTime && isPriceText(text, hasLabel = label != null)
        val numbers = price.findAll(text).map { it.value }.toList()
        val prices = if (isPriceText) numbers.mapNotNull(NumberInput::parsePrice) else emptyList()
        val kind = when {
            isClockTime -> TokenKind.AMOUNT
            !isPriceText && discount.containsMatchIn(text) -> TokenKind.DISCOUNT
            !isPriceText && otherAmount.containsMatchIn(text) -> TokenKind.OTHER_AMOUNT
            label != null -> if (isMention(text, label)) TokenKind.MENTION else TokenKind.LABEL
            prices.isNotEmpty() -> TokenKind.PRICE
            isPriceText -> if (numbers.isEmpty()) TokenKind.PRICE_WORDS else TokenKind.AMOUNT
            freshness.containsMatchIn(text) -> TokenKind.FRESHNESS
            else -> TokenKind.OTHER
        }
        val exceeds = isPriceText && numbers.any(::isAbovePriceRange)
        return Token(index, text, source.box, kind, label, prices, numbers.isNotEmpty(), exceeds, isFromList)
    }

    private fun isAbovePriceRange(number: String): Boolean {
        val thousandths = number.replace(',', '.').toBigDecimal().movePointRight(3)
        return thousandths > NumberInput.PRICE_RANGE.endInclusive.thousandths.toBigDecimal()
    }

    /** Um rótulo começa pelo combustível; "Posto de gasolina" e "Histórico · Gasolina" só falam dele. */
    private fun isMention(text: String, label: FuelLabel): Boolean {
        if (label == FuelLabel.Unclear) return true
        val words = words(text)
        val unknown = words.count { !isKnownInLabel(it) }
        return !isKnownInLabel(words.first()) || unknown > MAX_UNKNOWN_LABEL_WORDS
    }

    private fun isKnownInLabel(word: String) = word in FuelNames.words || word in priceWords

    private fun words(text: String): List<String> = withoutPrices(text).split(wordSeparators).filter(String::isNotEmpty)

    private fun meaningfulWords(text: String): List<String> = words(text).filter { it !in priceWords }

    /** Verdadeiro quando, tirando número, rótulo e palavras de preço, não sobra nada. */
    fun isPriceText(text: String, hasLabel: Boolean): Boolean =
        !signedAmount.containsMatchIn(text) &&
            words(text).all { it in priceWords || (hasLabel && it in FuelNames.words) }

    private fun withoutPrices(text: String): String = text.replace(price, " ").replace(currencyOrUnit, " ")
}
