package com.tanquecerto.app.domain.reading

import com.tanquecerto.app.domain.Fuel

/** O que um texto com nome de combustível quer dizer. */
internal sealed interface FuelLabel {
    data class Known(val fuel: Fuel) : FuelLabel

    /** Combustível reconhecido e fora da comparação: os preços dele são dele, e são descartados. */
    data object Unsupported : FuelLabel

    /** Mais de um combustível, ou um produto com nome parecido: não dá nome a preço nenhum. */
    data object Unclear : FuelLabel
}

/** Variação de um combustível. [fuel] nulo é descartado. */
private class FuelGrade(val names: Regex, val fuel: Fuel?)

private class FuelFamily(
    val names: Regex,
    /** Sem variação no texto. Nulo é descartado. */
    val fuel: Fuel?,
    val grades: List<FuelGrade> = emptyList(),
    /** Textos que, colados no nome, só o qualificam. */
    val qualifiers: Set<String> = emptySet(),
    /** Palavras que podem estar no mesmo texto do nome sem mudar o que ele diz. */
    val words: Set<String> = emptySet(),
    /** Abreviação curta demais para valer sozinha: ver [FuelNames.shortNameOf]. */
    val shortName: String? = null
)

/**
 * Nomes de combustível usados pelos apps. Os textos chegam normalizados por [normalized]. Para ler
 * mais um combustível, basta trocar o `null` dele nesta tabela.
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

    private val gasoline = FuelFamily(
        names = Regex("gasolina"),
        fuel = Fuel.REGULAR,
        grades = listOf(
            // Inclui os nomes comerciais da aditivada e da premium.
            FuelGrade(
                Regex(
                    "\\b(adi|adt|adit(iv(ad[ao])?)?|premium|podium|dt clean|v-?power)\\b|gasolina grid\\b"
                ),
                Fuel.PREMIUM
            ),
            FuelGrade(Regex("\\b(comum|regular)\\b"), Fuel.REGULAR)
        ),
        qualifiers = setOf("c", "comum", "regular", "aditivada", "premium", "podium", "grid"),
        words = setOf(
            "gasolina", "gas", "g", "c", "tipo", "comum", "regular", "adi", "adt", "adit", "aditiv",
            "aditivada", "aditivado", "premium", "podium", "v", "power", "vpower", "grid", "dt", "clean"
        ),
        shortName = "gas"
    )

    private val diesel = FuelFamily(
        names = Regex("\\bdiesel\\b|\\bs[- ]?(10|500)\\b"),
        fuel = null,
        grades = listOf(
            FuelGrade(Regex("\\bs[- ]?10\\b"), fuel = null),
            FuelGrade(Regex("\\bs[- ]?500\\b"), fuel = null)
        ),
        qualifiers = setOf("comum", "regular", "aditivado", "s10", "s500", "s-10", "s-500"),
        words = setOf("diesel", "oleo", "d", "b", "s", "s10", "s500", "10", "500", "comum", "aditivado")
    )

    private val others = FuelFamily(
        names = Regex("\\bgnv\\b|gas natural|biodiesel|\\barla\\b|querosene"),
        fuel = null,
        words = setOf("gnv", "gas", "natural", "biodiesel", "arla", "querosene")
    )

    private val families = listOf(ethanol, gasoline, diesel, others)

    /** Marcas que acompanham o nome do combustível. */
    private val brands = setOf("shell", "petrobras", "ipiranga", "ale", "ipimax", "octapro", "evolux", "original")

    val words: Set<String> = families.flatMap { it.words }.toSet() + brands + families.mapNotNull { it.shortName }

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
            else -> labelFor(if (grades.isEmpty()) family?.fuel else grades.single().fuel)
        }
    }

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

    private fun labelFor(fuel: Fuel?): FuelLabel = fuel?.let(FuelLabel::Known) ?: FuelLabel.Unsupported
}
