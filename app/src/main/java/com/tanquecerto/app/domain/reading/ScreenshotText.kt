package com.tanquecerto.app.domain.reading

/**
 * Prepara as linhas de um print para o leitor da tela. Os algarismos nunca são mexidos: só o que o
 * reconhecimento troca em volta deles ("RS 5,69", "5,59/IL"). Preço incompleto, como "6,9", continua
 * incompleto, e o leitor o descarta.
 */
internal object ScreenshotText {
    /** "RS 5,69", "R$5,69" e "2$ 5,69", só na frente de um valor. */
    private val currency = Regex("(?<![\\p{L}\\d])(?:[Rr][Ss$]|2\\$)\\s*(?=\\d{1,3}[.,]\\d)")

    /** "5,59/IL", "5,59/1L" e "5,59|L". */
    private val slashedUnit = Regex("(?<=\\d[.,]\\d{2,3})\\s*[/|]\\s*[Il1|]?[Ll](?![\\p{L}\\d])")

    /**
     * "5.59IL" e "3,87 L", sem a barra: só com "R$" antes, porque "8,45 L" sozinho é volume. O "1L"
     * colado fica de fora: em "5,591L" o 1 pode ser o terceiro algarismo.
     */
    private val bareUnit = Regex("(?<=R\\$ \\d{1,2}[.,]\\d{2,3})(?:\\s*[Il|]|\\s+1?)[Ll](?![\\p{L}\\d])")

    /** A unidade que desceu para a linha do nome: "IL · Gasolina". */
    private val leadingUnit = Regex("^\\s*[/|Il1]{1,2}[Ll][\\s·•.-]+(?=\\p{L})")

    /** "GAS 5,28", em "GAS 5,28 ETA 4,33". */
    private val namedPrice = Regex("\\p{L}[\\p{L} .]*(?:R\\$ )?\\d{1,2}[.,]\\d{2,3}(?:/L)?(?![.,]?\\d)")

    /** As linhas sem posição ficam de fora: sem ela, não há como saber a que preço pertencem. */
    fun prepare(lines: List<ScreenText>): List<ScreenText> {
        val pieces = lines.filter { it.box?.isEmpty == false }
            .flatMap { split(it.copy(text = repaired(it.text))) }
        return inReadingOrder(pieces)
    }

    private fun repaired(line: String): String = line
        .replace(leadingUnit, "")
        .replace(currency, Regex.escapeReplacement("R$ "))
        .replace(slashedUnit, "/L")
        .replace(bareUnit, "/L")

    /**
     * Separa a linha que lista vários combustíveis, cada um com o seu preço. Quando há mais nela, como em
     * "Média GAS 5,29 ETA 4,21", nenhum valor é certo, e a linha sai: inteira, ela daria a um combustível
     * os preços de todos.
     */
    private fun split(line: ScreenText): List<ScreenText> {
        val box = line.box ?: return emptyList()
        val pieces = namedPrice.findAll(line.text)
            .map { ScreenText(it.value, box.slice(it.range, line.text.length)) }
            .toList()
        val fuels = Tokenizer.tokenize(pieces).count { it.kind == TokenKind.LABEL }
        return when {
            fuels <= 1 -> listOf(line)
            fuels == pieces.size && namedPrice.replace(line.text, "").isBlank() -> pieces
            else -> emptyList()
        }
    }

    /** O pedaço da caixa destes caracteres, como se todos tivessem a mesma largura. */
    private fun ScreenBox.slice(range: IntRange, length: Int) = copy(
        left = left + width * range.first / length,
        right = left + width * (range.last + 1) / length
    )

    /** O reconhecimento devolve blocos em qualquer ordem: aqui, linha a linha, da esquerda para a direita. */
    private fun inReadingOrder(texts: List<ScreenText>): List<ScreenText> {
        val rows = mutableListOf<MutableList<ScreenText>>()
        texts.sortedBy { it.box?.top }.forEach { text ->
            val row = rows.lastOrNull()?.takeIf { sameRow(it.first(), text) }
            if (row == null) rows += mutableListOf(text) else row += text
        }
        return rows.flatMap { row -> row.sortedBy { it.box?.left } }
    }

    private fun sameRow(one: ScreenText, other: ScreenText): Boolean =
        one.box != null && other.box != null && one.box.sharesRowWith(other.box)
}
