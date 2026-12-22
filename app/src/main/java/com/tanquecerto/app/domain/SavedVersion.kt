package com.tanquecerto.app.domain

/**
 * A versão de um carro que veio da tabela, como é guardada no campo de versão: "10MT HB • 2024".
 * A edição fica junto do nome porque o arquivo não tem campo próprio para ela.
 */
data class SavedVersion(
    /** O texto da versão na tabela. */
    val name: String,
    /** A edição: "2024" ou "2021/2022". */
    val year: String
) {
    fun stored(): String = name + SEPARATOR + year

    /** O nome sem a edição que algumas linhas da tabela antiga já traziam: aparece uma vez só. */
    val label: String
        get() = name.replace(TRAILING_EDITION, "")

    companion object {
        private const val SEPARATOR = " • "
        private val EDITION = Regex("""\d{4}(/\d{4})?""")
        private val TRAILING_EDITION = Regex("""\s*•\s*\d{4}(/\d{4})?$""")

        /** `null` quando o texto não traz a edição: carro digitado à mão. */
        fun parse(version: String): SavedVersion? {
            val year = version.substringAfterLast(SEPARATOR, "")
            return if (EDITION.matches(year)) SavedVersion(version.substringBeforeLast(SEPARATOR), year) else null
        }
    }
}
