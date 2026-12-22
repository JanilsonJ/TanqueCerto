package com.tanquecerto.app.ui.about

private const val TAPS_TO_UNLOCK = 7

/** Toques na versão. Com o registro já ligado, a chave precisa aparecer para poder ser desligada. */
internal data class Diagnostics(val taps: Int = 0, val loggingOn: Boolean = false) {
    val unlocked: Boolean get() = loggingOn || taps >= TAPS_TO_UNLOCK

    fun tap(): Diagnostics = if (unlocked) this else copy(taps = taps + 1)
}

internal sealed interface CatalogStatus {
    data object Loading : CatalogStatus

    data class Ready(val firstYear: Int, val lastYear: Int) : CatalogStatus

    data object Failed : CatalogStatus
}

/** Catálogo sem nenhum registro é falha: não há anos para mostrar. */
internal fun catalogStatus(editionYears: IntRange): CatalogStatus =
    if (editionYears.isEmpty()) CatalogStatus.Failed else CatalogStatus.Ready(editionYears.first, editionYears.last)

private val PARAGRAPH_BREAK = Regex("\n[ \t]*\n\\s*")
private val RULE = Regex("-{5,}")

/** Cabe em uma linha de 320 dp com a fonte em 200%. */
private val SHORT_RULE = "-".repeat(20)

/** Título da licença: só maiúsculas, curto e sem pontuação no fim. */
private val HEADING = Regex("""[A-Z][A-Z &]{2,39}(?<=[A-Z])""")

/**
 * Junta as linhas de cada parágrafo, quebradas em 75 colunas no arquivo, para o texto acompanhar a
 * largura da tela. Títulos e linhas de traços continuam sozinhos; as de traços são encurtadas para não
 * quebrar.
 */
internal fun reflow(text: String): String = text.replace("\r\n", "\n").trim()
    .split(PARAGRAPH_BREAK)
    .joinToString("\n\n") { paragraph ->
        val lines = paragraph.lines().map(String::trim).map { if (RULE.matches(it)) SHORT_RULE else it }
        lines.drop(1).foldIndexed(lines.first()) { index, joined, line ->
            val alone = line == SHORT_RULE || joined.substringAfterLast('\n') == SHORT_RULE ||
                (index == 0 && HEADING.matches(lines.first()))
            joined + (if (alone) "\n" else " ") + line
        }
    }
