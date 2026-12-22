package com.tanquecerto.app.data.catalog

import java.text.Collator
import java.util.Locale

/** Catálogo em memória, navegável por marca, modelo, ano e versão. */
class Catalog(val entries: List<CatalogEntry>) {
    private val byBrand: Map<String, List<CatalogEntry>> = entries.groupBy { it.brand }

    /** Primeira e última edição da tabela presentes; vazio quando o catálogo não tem registros. */
    val editionYears: IntRange = entries.map { it.editionYear }.let { years ->
        if (years.isEmpty()) IntRange.EMPTY else years.min()..years.max()
    }

    fun brands(): List<String> = byBrand.keys.sortedWith(nameOrder())

    fun models(brand: String): List<String> =
        byBrand[brand].orEmpty().map { it.model }.distinct().sortedWith(nameOrder())

    /** Do mais novo para o mais antigo. */
    fun years(brand: String, model: String): List<String> =
        ofModel(brand, model).map { it.year }.distinct().sortedWith(newestYearFirst)

    fun versions(brand: String, model: String, year: String): List<CatalogEntry> {
        val names = nameOrder()
        return ofModel(brand, model).filter { it.year == year }.sortedWith { a, b -> names.compare(a.version, b.version) }
    }

    private fun ofModel(brand: String, model: String): List<CatalogEntry> =
        byBrand[brand].orEmpty().filter { it.model == model }

    // Collator não é seguro entre threads, por isso um por chamada.
    private fun nameOrder(): Comparator<Any> = Collator.getInstance(Locale.forLanguageTag("pt-BR"))
}

internal val CatalogEntry.editionYear: Int get() = year.substringBefore('/').toInt()

/** "2022" vem antes de "2021/2022", que vem antes de "2021". */
internal val newestYearFirst: Comparator<String> =
    compareByDescending<String> { it.substringAfter('/').toInt() }
        .thenByDescending { it.substringBefore('/').toInt() }
