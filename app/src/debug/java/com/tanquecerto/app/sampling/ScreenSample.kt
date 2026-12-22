package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.reading.ScreenBox
import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.ui.common.Formatters
import org.json.JSONArray
import org.json.JSONObject

internal typealias SampleQuotes = Map<Fuel, List<PriceQuote>>

internal enum class SampleOrigin(val code: String) {
    /** Colhida em um aparelho e anonimizada. */
    DEVICE("aparelho"),

    /** Montada à mão. */
    SYNTHETIC("sintetica")
}

/** Uma tela para testar o leitor. O formato está em `docs/colecao-de-telas.md`. */
internal data class ScreenSample(
    val origin: SampleOrigin,
    val texts: List<ScreenText>,
    val description: String? = null,
    val appPackage: String? = null,
    val date: String? = null,
    /** O que o leitor encontrou ao colher a tela. É só uma ajuda: pode estar errado. */
    val read: SampleQuotes? = null,
    /** O que uma pessoa conferiu na tela. Sem isto a amostra não testa nada. */
    val expected: SampleQuotes? = null
)

/** JSON com um texto por linha, para a amostra poder ser conferida e corrigida à mão. */
internal object ScreenSampleCodec {
    private const val ORIGIN = "origem"
    private const val DESCRIPTION = "descricao"
    private const val APP = "app"
    private const val DATE = "data"
    private const val TEXTS = "textos"
    private const val TEXT = "texto"
    private const val BOX = "caixa"
    private const val READ = "lido"
    private const val EXPECTED = "esperado"
    private const val REGULAR_PRICE = "normal"
    private const val PROMO_PRICE = "promocional"

    fun encode(sample: ScreenSample): String {
        val fields = listOfNotNull(
            ORIGIN to JSONObject.quote(sample.origin.code),
            sample.description?.let { DESCRIPTION to JSONObject.quote(it) },
            sample.appPackage?.let { APP to JSONObject.quote(it) },
            sample.date?.let { DATE to JSONObject.quote(it) },
            TEXTS to block("[", sample.texts.map(::encodeText), "]"),
            sample.read?.let { READ to encodeQuotes(it) },
            sample.expected?.let { EXPECTED to encodeQuotes(it) }
        )
        return fields.joinToString(",\n", "{\n", "\n}\n") { (name, value) -> "  \"$name\": $value" }
    }

    /** Lança exceção com o motivo se o arquivo estiver errado: ele é escrito à mão. */
    fun decode(json: String): ScreenSample {
        val root = JSONObject(json)
        val origin = root.getString(ORIGIN)
        return ScreenSample(
            origin = requireNotNull(SampleOrigin.entries.firstOrNull { it.code == origin }) { "Origem desconhecida: $origin" },
            texts = root.getJSONArray(TEXTS).objects().map(::decodeText),
            description = root.stringOrNull(DESCRIPTION),
            appPackage = root.stringOrNull(APP),
            date = root.stringOrNull(DATE),
            read = root.optJSONObject(READ)?.let(::decodeQuotes),
            expected = root.optJSONObject(EXPECTED)?.let(::decodeQuotes)
        )
    }

    private fun encodeText(text: ScreenText): String {
        val box = text.box?.let { ", \"$BOX\": [${it.left}, ${it.top}, ${it.right}, ${it.bottom}]" }.orEmpty()
        return "{ \"$TEXT\": ${JSONObject.quote(text.text)}$box }"
    }

    private fun decodeText(json: JSONObject): ScreenText {
        val box = json.optJSONArray(BOX)?.let { ScreenBox(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3)) }
        return ScreenText(json.getString(TEXT), box)
    }

    private fun encodeQuotes(quotes: SampleQuotes): String = block(
        "{",
        quotes.map { (fuel, options) -> "\"${fuel.name}\": ${options.joinToString(", ", "[", "]", transform = ::encodeQuote)}" },
        "}"
    )

    private fun encodeQuote(quote: PriceQuote): String {
        val promo = quote.promoPrice?.let { ", \"$PROMO_PRICE\": \"${Formatters.priceValue(it)}\"" }.orEmpty()
        return "{ \"$REGULAR_PRICE\": \"${Formatters.priceValue(quote.regularPrice)}\"$promo }"
    }

    /** Na ordem de [Fuel], porque a do JSON não é garantida. */
    private fun decodeQuotes(json: JSONObject): SampleQuotes = json.keys().asSequence().sortedBy(Fuel::valueOf).associate { name ->
        Fuel.valueOf(name) to json.getJSONArray(name).objects().map { quote ->
            PriceQuote(decodePrice(quote.getString(REGULAR_PRICE)), quote.stringOrNull(PROMO_PRICE)?.let(::decodePrice))
        }
    }

    private fun decodePrice(text: String): PricePerLiter =
        requireNotNull(NumberInput.parsePrice(text)) { "Preço inválido: $text" }

    private fun block(open: String, lines: List<String>, close: String): String =
        if (lines.isEmpty()) "$open$close" else lines.joinToString(",\n", "$open\n", "\n  $close") { "    $it" }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    private fun JSONObject.stringOrNull(name: String): String? = if (has(name)) getString(name) else null
}
