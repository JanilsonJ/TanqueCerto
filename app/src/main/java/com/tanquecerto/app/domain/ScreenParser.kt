package com.tanquecerto.app.domain

import java.text.Normalizer
import java.util.Locale

/**
 * Lê preços dos textos da tela, na ordem em que aparecem. Cada rótulo de combustível abre uma
 * cotação; na dúvida o preço é descartado, porque ler errado é pior que não ler.
 */
object ScreenParser {
    private const val MAX_PRICES_PER_QUOTE = 2

    /**
     * Um segundo valor abaixo desta fração do maior não é preço promocional: é o tamanho do
     * desconto ou do cashback. Nos postos lidos, o promocional fica acima de 80% do normal.
     */
    private const val MIN_PROMO_RATIO = 0.7

    private val diacritics = Regex("\\p{M}+")
    private val spaces = Regex("\\s+")

    private val unsupported = Regex("\\bgnv\\b|gas natural|diesel|\\bs-?(10|500)\\b|\\barla\\b|querosene")

    /** Produtos e programas que usam nome de combustível sem ser um. */
    private val notFuel = Regex("\\b(gel|clube)\\b")
    private val ethanol = Regex("\\b(etanol|alcool)\\b")
    private val premium = Regex("\\b(adit(iv(ad[ao])?)?|premium)\\b")
    private val gasoline = Regex("gasolina")

    /** Nomes comerciais de gasolina aditivada ou premium usados pelas redes. */
    private val brandedPremium = Regex("\\b(v-?power|podium|dt clean)\\b|gasolina grid\\b")

    /** Texto de desconto: o valor que ele anuncia não é o preço do litro. */
    private val discount = Regex("\\b(desconto|cashback|cupom|ganhe|economize|economia)\\b")
    private val regular = Regex("\\b(comum|regular)\\b")

    /** Palavras que, logo abaixo de "Etanol", só o qualificam. "Aditivada" é sempre gasolina. */
    private val ethanolQualifiers = setOf("comum", "regular", "aditivado", "hidratado")

    /** O mesmo para diesel e GNV, que são descartados junto com o qualificador. */
    private val unsupportedQualifiers = setOf("comum", "regular", "aditivado", "s10", "s500", "s-10", "s-500")

    private val price = Regex("(?<![\\d.,])\\d+[.,]\\d{2,3}(?![.,]?\\d)")
    private val currencyOrUnit = Regex("\\br\\$|/\\s*(litro|lt|l)\\b")

    /** Sinal colado no valor indica desconto ou diferença, não preço. */
    private val signedAmount = Regex("(?<![\\p{L}\\p{N}])[-−–](?=r\\$|\\d)")
    private val wordSeparators = Regex("[^\\p{L}\\p{N}%+]+")

    private val priceWords = setOf(
        "litro", "o", "por", "de", "a", "partir", "preco", "normal", "promocional", "no", "app",
        "vista", "pix", "dinheiro", "debito", "credito", "cartao", "em"
    )
    private val labelWords = setOf(
        "etanol", "alcool", "hidratado", "gasolina", "comum", "regular", "c", "tipo",
        "adit", "aditiv", "aditivada", "aditivado", "premium",
        "v", "power", "vpower", "podium", "grid", "dt", "clean"
    )

    private sealed interface Label {
        data class Supported(val fuel: Fuel) : Label

        /** Combustível fora da comparação, ou mais de um no mesmo texto: nada a seguir é confiável. */
        data object Discard : Label
    }

    private class OpenQuote(val fuel: Fuel) {
        val prices = mutableListOf<PricePerLiter>()

        fun add(value: PricePerLiter) {
            if (prices.size < MAX_PRICES_PER_QUOTE && value !in prices) prices += value
        }

        fun toQuote(): PriceQuote? {
            val highest = prices.maxOrNull() ?: return null
            val promo = prices.minOrNull()?.takeIf {
                it < highest && it.thousandths >= highest.thousandths * MIN_PROMO_RATIO
            }
            return PriceQuote(highest, promo)
        }
    }

    fun parse(lines: List<String>): ScreenReading {
        val quotes = mutableMapOf<Fuel, MutableList<PriceQuote>>()
        var open: OpenQuote? = null
        var pendingQualifiers = emptySet<String>()
        var skipNextPrice = false
        // Rótulos seguidos sem preço entre eles. Etanol e gasolina juntos indicam cabeçalho de
        // tabela ou filtros: não dá para saber de quem são os preços que vierem em seguida.
        val unpricedLabels = mutableSetOf<Fuel>()

        fun isHeader() = Fuel.ETHANOL in unpricedLabels && unpricedLabels.size > 1

        fun close() {
            open?.let { current ->
                current.toQuote()?.let { quotes.getOrPut(current.fuel) { mutableListOf() }.add(it) }
            }
            open = null
        }

        val texts = lines.map(::normalize).filter(String::isNotEmpty)
        texts.forEachIndexed { index, text ->
            if (text in pendingQualifiers) return@forEachIndexed
            pendingQualifiers = emptySet()

            val label = labelOf(text)
            val isPriceText = isPriceText(text, hasLabel = label != null)
            val numbers = price.findAll(text).map { it.value }.toList()
            val prices = if (isPriceText) numbers.mapNotNull(NumberInput::parsePrice) else emptyList()

            when {
                !isPriceText && discount.containsMatchIn(text) -> {
                    if (label != null) close()
                    skipNextPrice = numbers.isEmpty()
                }
                label is Label.Supported -> {
                    close()
                    skipNextPrice = false
                    // Um combustível repetido começa uma lista nova depois dos filtros.
                    if (!unpricedLabels.add(label.fuel)) {
                        unpricedLabels.clear()
                        unpricedLabels.add(label.fuel)
                    }
                    open = OpenQuote(label.fuel).also { quote -> prices.forEach(quote::add) }
                    if (prices.isNotEmpty()) unpricedLabels.clear()
                    if (label.fuel == Fuel.ETHANOL && prices.isEmpty()) pendingQualifiers = ethanolQualifiers
                }
                label is Label.Discard -> {
                    close()
                    unpricedLabels.clear()
                    if (numbers.isEmpty()) pendingQualifiers = unsupportedQualifiers
                }
                prices.isNotEmpty() -> {
                    val nextIsPrice = texts.getOrNull(index + 1)?.let(::isBarePrice) == true
                    when {
                        skipNextPrice -> skipNextPrice = false
                        isHeader() && nextIsPrice -> open = null
                        else -> prices.forEach { open?.add(it) }
                    }
                    unpricedLabels.clear()
                }
                // "R$" ou "Promocional" soltos fazem parte do preço e não encerram a cotação.
                isPriceText && numbers.isEmpty() -> Unit
                // Antes do primeiro preço, textos como "atualizado hoje" são tolerados, menos
                // depois de um cabeçalho.
                open?.prices?.isNotEmpty() == true || isHeader() -> close()
                else -> unpricedLabels.clear()
            }
        }
        close()

        // O mesmo nó pode entregar `text` e `contentDescription` iguais.
        return ScreenReading(quotes.mapValues { (_, list) -> list.distinct() })
    }

    private fun isBarePrice(text: String): Boolean =
        price.containsMatchIn(text) && isPriceText(text, hasLabel = false)

    /** NFKD também troca o espaço inseparável por espaço e o "9" sobrescrito do preço por "9". */
    private fun normalize(line: String): String =
        Normalizer.normalize(line, Normalizer.Form.NFKD)
            .replace(diacritics, "")
            .lowercase(Locale.ROOT)
            .replace(spaces, " ")
            .trim()

    private fun labelOf(text: String): Label? {
        if (unsupported.containsMatchIn(text) || notFuel.containsMatchIn(text)) return Label.Discard
        val isEthanol = ethanol.containsMatchIn(text)
        val isGasoline = gasoline.containsMatchIn(text)
        val isPremium = premium.containsMatchIn(text) || brandedPremium.containsMatchIn(text)
        val isRegular = regular.containsMatchIn(text)
        return when {
            isEthanol && isGasoline -> Label.Discard
            isEthanol -> Label.Supported(Fuel.ETHANOL)
            isPremium && isRegular -> Label.Discard
            isPremium -> Label.Supported(Fuel.PREMIUM)
            isGasoline || isRegular -> Label.Supported(Fuel.REGULAR)
            else -> null
        }
    }

    /** Verdadeiro quando, tirando número, rótulo e palavras de preço, não sobra nada. */
    private fun isPriceText(text: String, hasLabel: Boolean): Boolean {
        if (signedAmount.containsMatchIn(text)) return false
        return text.replace(price, " ")
            .replace(currencyOrUnit, " ")
            .split(wordSeparators)
            .all { it.isEmpty() || it in priceWords || (hasLabel && it in labelWords) }
    }
}
