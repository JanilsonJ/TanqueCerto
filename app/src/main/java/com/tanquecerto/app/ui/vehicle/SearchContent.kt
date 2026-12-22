package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.LoadedCatalog
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.data.catalog.words
import java.io.Serializable

/** Acima disso, a lista de modelos e anos pede que a pessoa refine a busca. */
internal const val MAX_RESULTS = 50

private val YEAR_WORD = Regex("(19|20)\\d\\d")

data class SearchInput(
    val query: String,
    val brand: String? = null,
    val model: String? = null,
    val year: String? = null,
    val filter: Transmission? = null
) : Serializable

val VehicleDraft.searchInput: SearchInput
    get() = SearchInput(query, browseBrand, browseModel, browseYear, filter)

data class ModelYear(val brand: String, val model: String, val year: String)

data class VersionGroup(val car: ModelYear, val entries: List<CatalogEntry>)

/** O que o passo 1 lista. */
sealed interface SearchContent {
    data class Brands(val brands: List<String>) : SearchContent
    data class Models(val brand: String, val models: List<String>) : SearchContent
    data class Years(val brand: String, val model: String, val years: List<String>) : SearchContent
    data class Results(val cars: List<ModelYear>, val truncated: Boolean) : SearchContent
    data class Versions(
        val groups: List<VersionGroup>,
        /** Só quando há manual e automático na lista. */
        val canFilter: Boolean,
        val filter: Transmission?
    ) : SearchContent
    data class NoResult(val query: String, val editions: IntRange) : SearchContent
}

fun searchContent(loaded: LoadedCatalog, input: SearchInput): SearchContent {
    val catalog = loaded.catalog
    val brand = input.brand
    val model = input.model
    val year = input.year
    if (brand != null) {
        return when {
            model == null -> SearchContent.Models(brand, catalog.models(brand))
            year == null -> SearchContent.Years(brand, model, catalog.years(brand, model))
            else -> versions(
                listOf(VersionGroup(ModelYear(brand, model, year), catalog.versions(brand, model, year))),
                input.filter
            )
        }
    }
    val typed = words(input.query)
    if (typed.isEmpty()) return SearchContent.Brands(catalog.brands())
    val found = loaded.search.search(input.query)
    if (found.isEmpty()) return SearchContent.NoResult(input.query.trim(), catalog.editionYears)
    val groups = found.groupBy { ModelYear(it.brand, it.model, it.year) }
    // Com o ano e o modelo digitados já dá para escolher a versão; "chevrolet 2024" ainda não.
    val names = typed.filterNot(YEAR_WORD::matches).map { it.replace("-", "") }
    val namesModel = found.any { entry ->
        val modelWords = words(entry.model).map { it.replace("-", "") }
        names.any { name -> modelWords.any { it.startsWith(name) } }
    }
    val namesYear = typed.any(YEAR_WORD::matches)
    return if (groups.size == 1 || (namesYear && namesModel)) {
        versions(groups.map { (car, entries) -> VersionGroup(car, entries) }, input.filter)
    } else {
        SearchContent.Results(groups.keys.take(MAX_RESULTS), truncated = groups.size > MAX_RESULTS)
    }
}

/** Versão sem câmbio identificado só aparece em "Todos". */
private fun versions(groups: List<VersionGroup>, wanted: Transmission?): SearchContent.Versions {
    val transmissions = groups.flatMap { it.entries }.associateWith { VersionDetails.parse(it.version).transmission }
    val canFilter = transmissions.values.filterNotNull().distinct().size == Transmission.entries.size
    val filter = wanted.takeIf { canFilter }
    val shown = if (filter == null) {
        groups
    } else {
        groups.map { group -> group.copy(entries = group.entries.filter { transmissions[it] == filter }) }
            .filter { it.entries.isNotEmpty() }
    }
    return SearchContent.Versions(shown, canFilter, filter)
}
