package com.tanquecerto.app.ui.apps

import com.tanquecerto.app.ui.settings.MonitoredApps
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

data class InstalledApp(val packageName: String, val label: String)

enum class AppSection { FUEL, OTHER }

sealed interface AppRow {
    data class Heading(val section: AppSection) : AppRow

    /** @param alwaysActive app PostoAki: o widget aparece nele sem escolha, então não há chave. */
    data class App(
        val app: InstalledApp,
        val alwaysActive: Boolean,
        val checked: Boolean,
        val first: Boolean,
        val last: Boolean
    ) : AppRow

    data object Footer : AppRow
}

/** A lista de "Onde o widget aparece". Vazia quando a busca não acha nada. */
fun appRows(apps: List<InstalledApp>, selected: Set<String>, query: String): List<AppRow> {
    val wanted = fold(query.trim())
    val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"))
    val (fuel, other) = apps
        .filter { wanted in fold(it.label) }
        .sortedWith(
            compareByDescending<InstalledApp> { MonitoredApps.isPostoAki(it.packageName) }
                .thenComparing({ it.label }, collator::compare)
        )
        .partition(::isFuelApp)

    fun section(section: AppSection, members: List<InstalledApp>): List<AppRow> {
        if (members.isEmpty()) return emptyList()
        return listOf(AppRow.Heading(section)) + members.mapIndexed { index, app ->
            val alwaysActive = MonitoredApps.isPostoAki(app.packageName)
            AppRow.App(
                app = app,
                alwaysActive = alwaysActive,
                checked = !alwaysActive && app.packageName in selected,
                first = index == 0,
                last = index == members.lastIndex
            )
        }
    }

    val rows = section(AppSection.FUEL, fuel) + section(AppSection.OTHER, other)
    return if (rows.isEmpty()) rows else rows + AppRow.Footer
}

/**
 * Deduzido pelo nome, palavra a palavra, para "Meu Imposto" não passar por posto. Só muda a seção em
 * que o app aparece: quem liga o widget é a pessoa.
 */
fun isFuelApp(app: InstalledApp): Boolean =
    MonitoredApps.isPostoAki(app.packageName) ||
        app.label.split(WORD_BREAK).any { word ->
            val folded = fold(word)
            FUEL_WORDS.any(folded::startsWith)
        }

/** Sem acento e sem diferença de maiúsculas. */
private fun fold(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase(Locale.ROOT)

private val ACCENTS = Regex("\\p{Mn}+")

// Separa também "AutoPosto" em duas palavras.
private val WORD_BREAK = Regex("[^\\p{L}]+|(?<=\\p{Ll})(?=\\p{Lu})")

private val FUEL_WORDS = listOf(
    "posto", "autoposto", "combust", "etanol", "gasolina", "abastec", "fuel", "shell", "petrobras", "ipiranga"
)
