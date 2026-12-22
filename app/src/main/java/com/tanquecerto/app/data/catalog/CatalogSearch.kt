package com.tanquecerto.app.data.catalog

import java.text.Normalizer
import java.util.Locale

private val DIACRITICS = Regex("""\p{Mn}+""")
private val SEPARATORS = Regex("""[\s/(),"]+""")

/** As palavras como a busca as compara: sem acento e em minúsculas. O hífen fica. */
internal fun words(text: String): List<String> =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase(Locale.ROOT)
        .split(SEPARATORS)
        .filter(String::isNotEmpty)

/**
 * Busca por marca, modelo, versão e ano, sem distinguir acento, maiúsculas ou hífen. Toda palavra
 * digitada precisa ser o começo de alguma palavra do registro. O índice é montado na construção.
 */
class CatalogSearch(catalog: Catalog) {
    private val index: List<IndexedEntry> = catalog.entries
        .sortedWith(
            Comparator<CatalogEntry> { a, b -> newestYearFirst.compare(a.year, b.year) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.version }
                .thenBy { it.brand }
                .thenBy { it.model }
        )
        .map(::indexed)

    /** Modelo digitado por inteiro primeiro, depois o ano mais novo, depois a versão. */
    fun search(query: String): List<CatalogEntry> {
        val typed = words(query).map { it.replace("-", "") }.filter(String::isNotEmpty)
        if (typed.isEmpty()) return emptyList()
        val runs = contiguousRuns(typed)
        return index
            .filter { item -> typed.all { word -> item.words.any { it.startsWith(word) } } }
            // A ordenação é estável: ano e versão continuam na ordem do índice.
            .sortedByDescending { if (it.model in runs) it.model.length else 0 }
            .map { it.entry }
    }

    private fun indexed(entry: CatalogEntry): IndexedEntry {
        val source = words("${entry.brand} ${entry.model} ${entry.version} ${entry.year}")
        val indexed = mutableSetOf<String>()
        for (word in source) {
            indexed += word.replace("-", "")
            indexed += word.split('-')
        }
        indexed += BRAND_ALIASES[entry.brand].orEmpty()
        indexed.remove("")
        return IndexedEntry(entry, indexed.toTypedArray(), words(entry.model).joinToString("").replace("-", ""))
    }

    private fun contiguousRuns(words: List<String>): Set<String> = buildSet {
        for (start in words.indices) {
            var run = ""
            for (end in start until words.size) {
                run += words[end]
                add(run)
            }
        }
    }

    private class IndexedEntry(val entry: CatalogEntry, val words: Array<String>, val model: String)

    private companion object {
        val BRAND_ALIASES = mapOf("Volkswagen" to listOf("vw"))
    }
}

private val SPACED_HYPHEN = Regex("""\s*-\s*""")
private val SPACES = Regex("""\s+""")

/** Grafia comum de um modelo: sem acento, caixa e espaços em volta do hífen. */
internal fun nameKey(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(DIACRITICS, "")
    .replace(SPACED_HYPHEN, "-")
    .replace(SPACES, " ")
    .trim()

/** A tabela antiga também escrevia "VW". */
internal fun brandKey(brand: String): String = nameKey(brand).let { if (it == "vw") "volkswagen" else it }

/**
 * Grafia comum de uma versão. O " E-H" do fim saiu da tabela nova; na antiga, nenhuma versão se
 * diferenciava de outra só por ele.
 */
internal fun versionKey(version: String): String = nameKey(version).removeSuffix(" e-h")

/** Hífen invisível e travessões que a tabela antiga usava no lugar do hífen. */
private val ODD_HYPHENS = Regex("[\\u00AD\\u2010-\\u2015]")

/** "(MY19)", "(2017)", "(modelo 2017)" e "MY 22/23". */
private val YEAR_MARK = Regex("""\((?:my|modelo )? ?\d{2,4}(?:/\d{2,4})?\)|\bmy ?\d\d(?:/\d\d)?\b""")

/** Marcas de direção ("E-H", "H", "M/E"), que tinham vazado para a versão. */
private val STEERING = Regex(""" (?:e-h|h|m/e)(?= |$)""")

private val WORD_BREAKS = Regex("""[\s-]+""")

/**
 * Modelo e versão como um texto só, sem o que as correções da tabela tiraram ou mudaram de lugar
 * (ver docs/inmetro-pbev-data.md).
 */
internal fun fullNameKey(text: String): String = nameKey(text.replace(ODD_HYPHENS, "-"))
    .replace(YEAR_MARK, " ")
    .replace(STEERING, " ")
    .split(WORD_BREAKS)
    .filter(String::isNotEmpty)
    .joinToString(" ")

