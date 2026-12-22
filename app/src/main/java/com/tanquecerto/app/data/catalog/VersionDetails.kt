package com.tanquecerto.app.data.catalog

enum class Transmission { MANUAL, AUTOMATIC }

data class VersionTitle(val name: String, val turbo: Boolean)

/** O que o texto da versão permite afirmar; o que não for reconhecido fica `null`. */
data class VersionDetails(
    val transmission: Transmission?,
    /** Só para câmbios com marchas; CVT e híbridos ficam `null`. */
    val gears: Int?,
    val engineLiters: Double?
) {
    companion object {
        fun parse(version: String): VersionDetails {
            // A notação com número ("A-6") é o campo de câmbio da tabela e vale mais que palavras soltas.
            val coded = CODED.findAll(version).lastOrNull()
            val code = (coded?.groupValues?.get(1) ?: WORD.findAll(version).lastOrNull()?.value
                ?: SINGLE_LETTER.find(version)?.groupValues?.get(1))?.uppercase()
            val transmission = when (code) {
                null -> null
                "M", "MT", "MANUAL" -> Transmission.MANUAL
                else -> Transmission.AUTOMATIC
            }
            val gears = coded?.takeIf { code != "CVT" }?.groupValues?.get(2)?.toInt()?.takeIf { it in GEAR_RANGE }
            val engine = ENGINE.find(version)?.value?.toDouble()
            return VersionDetails(transmission, gears, engine)
        }

        /**
         * O nome da versão sem o motor e o câmbio do fim, que a tela mostra por extenso. Só corta
         * quando reconhece o fim inteiro: nada que diferencie duas versões pode sumir.
         */
        fun title(version: String): VersionTitle {
            val match = TECHNICAL_TAIL.matchEntire(version) ?: return VersionTitle(version, turbo = false)
            val (name, engineTurbo, looseTurbo) = match.destructured
            return VersionTitle(name, engineTurbo.isNotEmpty() || looseTurbo.isNotEmpty())
        }

        private val TECHNICAL_TAIL = Regex(
            """(.*\S)\s+[0-6]\.\d(T)?\s*-\s*\d{1,2}\s*V(\s+T)?(?:\s+(?:MTA|DCT|CVT|DHT|BVA|MT|AT|A|M)(?:\s*-\s*\d{1,2})?)?""",
            RegexOption.IGNORE_CASE
        )
        private val CODED = Regex(
            """(?<![A-Za-z])(MTA|DCT|CVT|BVA|MT|AT|A|M)(?: ?- ?| )?(\d{1,2})(?![\dA-Za-z.])""",
            RegexOption.IGNORE_CASE
        )
        private val WORD = Regex(
            """(?<![\p{L}\d])(MTA|DCT|CVT|DHT|BVA|MT|AT|AUTOM[AÁ]TIC[OA]|AUTO|MANUAL)(?![\p{L}\d])""",
            RegexOption.IGNORE_CASE
        )
        private val SINGLE_LETTER = Regex(""" ([AM])$""")
        private val ENGINE = Regex("""(?<![\d.])[0-6]\.\d(?![\d.])""")
        private val GEAR_RANGE = 3..10
    }
}
