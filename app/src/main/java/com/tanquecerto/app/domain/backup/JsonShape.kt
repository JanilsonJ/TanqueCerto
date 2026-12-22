package com.tanquecerto.app.domain.backup

/**
 * Confere a forma do texto antes do `org.json`, que no Android desce nos níveis por recursão sem limite
 * e ainda aceita comentário, aspas simples e texto depois do fim. Fora das aspas só passa o que o JSON
 * usa, para nada esconder daqui um nível que ele veria.
 */
internal object JsonShape {
    private const val SPACES = " \t\r\n"

    /** Números, `true`, `false`, `null` e os dois-pontos. */
    private const val LITERAL_CHARS = "0123456789+-.eEtrufalsn:"

    /** `null` se dá para entregar ao `org.json`. */
    fun problemIn(text: String): BackupProblem? {
        var depth = 0
        var values = 0
        var ended = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                char in SPACES -> Unit
                ended -> return BackupProblem.Damaged
                char == '{' || char == '[' -> {
                    depth++
                    values++
                }
                char == '}' || char == ']' -> {
                    depth--
                    ended = depth == 0
                }
                char == ',' -> values++
                char == '"' -> index = closingQuote(text, index)
                char !in LITERAL_CHARS -> return BackupProblem.Damaged
            }
            if (depth !in 0..BackupLimits.MAX_DEPTH) return BackupProblem.Damaged
            if (values > BackupLimits.MAX_VALUES) return BackupProblem.TooLarge
            index++
        }
        return if (ended) null else BackupProblem.Damaged
    }

    /** O fim do texto se as aspas não fecham: o laço termina sem ter visto o fim do objeto. */
    private fun closingQuote(text: String, opening: Int): Int {
        var index = opening + 1
        while (index < text.length && text[index] != '"') index += if (text[index] == '\\') 2 else 1
        return index
    }
}
