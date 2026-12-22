package com.tanquecerto.app.data.catalog

import org.json.JSONArray
import org.json.JSONObject

data class RejectedRecord(val index: Int, val reason: String)

data class CatalogParseResult(val entries: List<CatalogEntry>, val rejected: List<RejectedRecord>)

object CatalogParser {
    /**
     * Lê o arquivo do catálogo. Nomes saem exatamente como estão escritos e só registros iguais em
     * tudo viram um. Registro inválido vai para [CatalogParseResult.rejected]; um texto que não é
     * uma lista JSON lança `JSONException`.
     */
    fun parse(json: String): CatalogParseResult {
        val array = JSONArray(json)
        val entries = LinkedHashSet<CatalogEntry>()
        val rejected = mutableListOf<RejectedRecord>()
        for (index in 0 until array.length()) {
            try {
                val record = array.opt(index) as? JSONObject ?: throw InvalidRecord("registro não é um objeto")
                entries += entryOf(record)
            } catch (error: InvalidRecord) {
                rejected += RejectedRecord(index, error.reason)
            }
        }
        return CatalogParseResult(entries.toList(), rejected)
    }

    private fun entryOf(record: JSONObject) = CatalogEntry(
        brand = record.text("marca"),
        model = record.text("modelo"),
        year = record.year("ano"),
        version = record.text("versao"),
        ethanolCity = record.consumption("etanol_cidade"),
        ethanolRoad = record.consumption("etanol_estrada"),
        gasolineCity = record.consumption("gasolina_cidade"),
        gasolineRoad = record.consumption("gasolina_estrada")
    )

    private fun JSONObject.text(key: String): String =
        (opt(key) as? String)?.trim()?.takeIf(String::isNotEmpty)
            ?: throw InvalidRecord("campo '$key' ausente, vazio ou que não é texto")

    private fun JSONObject.year(key: String): String =
        text(key).takeIf(YEAR::matches) ?: throw InvalidRecord("campo '$key' não é um ano")

    private fun JSONObject.consumption(key: String): Double =
        (opt(key) as? Number)?.toDouble()?.takeIf { it.isFinite() && it > 0 }
            ?: throw InvalidRecord("campo '$key' ausente ou que não é um número positivo")

    private class InvalidRecord(val reason: String) : Exception(reason)

    private val YEAR = Regex("""\d{4}(/\d{4})?""")
}
