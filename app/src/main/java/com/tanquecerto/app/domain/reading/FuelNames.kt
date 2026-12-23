package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel

/** O que um texto com nome de combustível quer dizer. */
internal sealed interface FuelLabel {
    /**
     * [isAdditive] só no diesel: nas gasolinas a aditivada é outro [Fuel], e no etanol não há distinção.
     * [isHighOctane] é a gasolina premium, que o app trata como aditivada, mas que tem outro preço.
     */
    data class Known(
        val fuel: Fuel, val isAdditive: Boolean = false, val isHighOctane: Boolean = false
    ) : FuelLabel

    /** Combustível reconhecido que o app não lê: os preços dele são dele, e são descartados. */
    data object Unsupported : FuelLabel

    /** Mais de um combustível, ou um produto com nome parecido: não dá nome a preço nenhum. */
    data object Unclear : FuelLabel
}

/** Variação de um combustível. */
private class FuelGrade(val names: Regex, val fuel: Fuel)

private class FuelFamily(
    val names: Regex,
    /** Sem variação no texto. Nulo é descartado. */
    val fuel: Fuel?,
    val grades: List<FuelGrade> = emptyList(),
    /** Nomes da versão aditivada, quando ela não é um combustível à parte. */
    val additive: Regex? = null,
    val highOctane: Regex? = null,
    /** Textos que, colados no nome, só o qualificam. */
    val qualifiers: Set<String> = emptySet(),
    /** Palavras que podem estar no mesmo texto do nome sem mudar o que ele diz. */
    val words: Set<String> = emptySet(),
    /** Abreviação curta demais para valer sozinha: ver [FuelNames.shortNameOf]. */
    val shortName: String? = null
)

/**
 * Nomes de combustível usados pelos apps. Os textos chegam normalizados por [normalized].
 */
internal object FuelNames {
    /** Produtos e programas que usam nome de combustível sem ser um. */
    private val lookalikes = Regex("\\b(gel|clube)\\b")

    private val ethanol = FuelFamily(
        names = Regex("\\b(etanol|alcool)\\b"),
        fuel = Fuel.ETHANOL,
        // "Aditivada" fica de fora: é sempre gasolina.
        qualifiers = setOf("comum", "regular", "aditivado", "hidratado"),
        words = setOf("etanol", "alcool", "hidratado", "comum", "regular", "aditivado"),
        shortName = "eta"
    )

    private val ethanolShortName = Regex("\\beta\\b")

    private val gasoline = FuelFamily(
        names = Regex("gasolina"),
        fuel = Fuel.REGULAR,
        grades = listOf(
            // Inclui os nomes comerciais da aditivada e da premium.
            FuelGrade(
                Regex(
                    "\\b(adi|adt|adit(iv(ad[ao])?)?|premium|podium|dt clean|v-?power|octapro|ipimax pro)\\b" +
                        "|gasolina (grid|ipimax)\\b|\\bipimax gasolina\\b"
                ),
                Fuel.PREMIUM
            ),
            FuelGrade(Regex("\\b(comum|regular)\\b"), Fuel.REGULAR)
        ),
        highOctane = Regex("\\b(premium|podium|racing|octapro|ipimax pro)\\b"),
        qualifiers = setOf("c", "comum", "regular", "aditivada", "premium", "podium", "grid", "ipimax", "octapro"),
        words = setOf(
            "gasolina", "gas", "g", "c", "tipo", "comum", "regular", "adi", "adt", "adit", "aditiv",
            "aditivada", "aditivado", "premium", "podium", "v", "power", "vpower", "grid", "dt", "clean",
            "ipimax", "octapro", "pro", "racing"
        ),
        shortName = "gas"
    )

    private val diesel = FuelFamily(
        names = Regex("\\bdiesel\\b|\\bs[- ]?(10|500)\\b"),
        fuel = Fuel.DIESEL,
        grades = listOf(
            FuelGrade(Regex("\\bs[- ]?10\\b"), Fuel.DIESEL_S10),
            FuelGrade(Regex("\\bs[- ]?500\\b"), Fuel.DIESEL)
        ),
        additive = Regex("\\b(adi|adt|adit(iv(ad[ao])?)?|premium|grid|podium|v-?power|evolux|ipimax)\\b"),
        qualifiers = setOf("comum", "regular", "aditivado", "s10", "s500", "s-10", "s-500"),
        words = setOf("diesel", "oleo", "d", "b", "s", "s10", "s500", "10", "500", "comum", "aditivado")
    )

    private val bareDieselGrade = Regex("\\bs[- ]?(10|500)\\b")
    private val dieselWord = Regex("\\bdiesel\\b")

    private val others = FuelFamily(
        names = Regex("\\bgnv\\b|gas natural|biodiesel|\\barla\\b|querosene"),
        fuel = null,
        words = setOf("gnv", "gas", "natural", "biodiesel", "arla", "querosene")
    )

    private val families = listOf(ethanol, gasoline, diesel, others)

    /** O nome de cada família, sem as variações que valem por ele. */
    private val familyNames = listOf(ethanol.names, gasoline.names, dieselWord, others.names)

    /** Marcas que acompanham o nome do combustível. */
    private val brands = setOf("shell", "petrobras", "ipiranga", "ale", "evolux", "original")

    val words: Set<String> = families.flatMap { it.words }.toSet() + brands + families.mapNotNull { it.shortName }

    private val word = Regex("[\\p{L}\\p{N}]+")

    /** Onde começa o nome de combustível de [text]. `null` em "clube" ou "gel", que só parecem um. */
    fun startIn(text: String): Int? = word.findAll(text).firstOrNull { it.value in words }?.range?.first

    /** "comum etanol": no meio de uma lista, a variação pode ser do combustível anterior. */
    fun hasGradeBeforeName(text: String): Boolean {
        val name = familyNames.mapNotNull { it.find(text)?.range?.first }.minOrNull() ?: return false
        return labelOf(text.substring(0, name)) != null
    }

    fun labelOf(text: String): FuelLabel? {
        if (lookalikes.containsMatchIn(text)) return FuelLabel.Unclear
        val named = families.filter { it.names.containsMatchIn(text) }
        if (named.size > 1) return FuelLabel.Unclear
        val family = named.singleOrNull()
        // "Aditivada" e "Comum" sozinhas são gasolina: só ela é vendida pelo nome da variação.
        val grades = (family ?: gasoline).grades.filter { it.names.containsMatchIn(text) }
        return when {
            family == null && grades.isEmpty() -> null
            grades.size > 1 -> FuelLabel.Unclear
            // "ETA ADT" é etanol: a variação sozinha diria gasolina.
            family == null && ethanolShortName.containsMatchIn(text) -> FuelLabel.Unclear
            else -> labelFor(
                fuel = if (grades.isEmpty()) family?.fuel else grades.single().fuel,
                isAdditive = family?.additive?.containsMatchIn(text) == true,
                isHighOctane = (family ?: gasoline).highOctane?.containsMatchIn(text) == true
            )
        }
    }

    /** O texto traz o nome de um combustível, e não só uma variação ("Comum", "S10"). */
    fun namesFuel(text: String): Boolean =
        families.any { it.names.containsMatchIn(text) } && !isBareDieselGrade(text)

    /** "S10" sem a palavra diesel, que também é o nome de uma picape e de um celular. */
    fun isBareDieselGrade(text: String): Boolean =
        bareDieselGrade.containsMatchIn(text) && !dieselWord.containsMatchIn(text)

    /** O nome completo quando [next] só qualifica [name] ("Etanol" + "Comum"); `null` quando não. */
    fun qualified(name: String, next: String): String? {
        val family = families.firstOrNull { it.names.containsMatchIn(name) } ?: return null
        if (next !in family.qualifiers) return null
        return "$name $next".takeIf { labelOf(it) != FuelLabel.Unclear }
    }

    /**
     * Combustível de "GAS" e "ETA". Quem chama só confia nelas quando as duas aparecem na mesma tela:
     * sozinha, "GAS" também é o gás natural ou o de cozinha.
     */
    fun shortNameOf(words: List<String>): FuelLabel? =
        families.firstOrNull { it.shortName != null && words == listOf(it.shortName) }?.let { labelFor(it.fuel) }

    /** "GAS ADT": a variação mostra que "GAS", nesta tela, é gasolina. */
    fun isGradeOfShortName(text: String): Boolean =
        labelOf(text) is FuelLabel.Known && word.findAll(text).any { it.value == gasoline.shortName }

    private fun labelFor(fuel: Fuel?, isAdditive: Boolean = false, isHighOctane: Boolean = false): FuelLabel =
        fuel?.let { FuelLabel.Known(it, isAdditive, isHighOctane) } ?: FuelLabel.Unsupported
}
