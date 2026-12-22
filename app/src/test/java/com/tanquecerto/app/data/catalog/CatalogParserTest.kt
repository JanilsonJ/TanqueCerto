package com.tanquecerto.app.data.catalog

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogParserTest {

    @Test
    fun keepsNamesExactlyAsWritten() {
        val parsed = CatalogParser.parse("[${record(model = "HB20X", version = "1.0T - 12 V LTZ")}]").entries.single()

        assertEquals("HB20X", parsed.model)
        assertEquals("1.0T - 12 V LTZ", parsed.version)
    }

    @Test
    fun mergesOnlyRecordsThatAreEqualInEverything() {
        val json = "[${record()}, ${record()}, ${record(gasolineCity = "12.9")}]"

        assertEquals(2, CatalogParser.parse(json).entries.size)
    }

    @Test
    fun reportsEveryRejectedRecordWithItsReason() {
        val json = "[${record()}, ${record(model = " ")}, ${record(gasolineCity = "0")}, " +
            "${record(gasolineCity = "\"13.3\"")}, ${record(year = "novo")}, 7, {}]"

        val result = CatalogParser.parse(json)

        assertEquals(1, result.entries.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), result.rejected.map { it.index })
        assertTrue(result.rejected[0].reason.contains("modelo"))
        assertTrue(result.rejected[1].reason.contains("gasolina_cidade"))
        assertTrue(result.rejected[3].reason.contains("ano"))
    }

    @Test
    fun failsWhenTheTextIsNotAList() {
        assertThrows(JSONException::class.java) { CatalogParser.parse("{}") }
    }

    @Test
    fun givesConsumptionForEachUsage() {
        val entry = entry()

        assertEquals(Consumption.of(9.3, 13.3), entry.consumption(UsageProfile.CITY))
        assertEquals(Consumption.of(11.4, 16.5), entry.consumption(UsageProfile.ROAD))
        val mixed = entry.consumption(UsageProfile.MIXED)
        assertEquals(10.35, mixed[FuelType.ETHANOL]!!, 1e-9)
        assertEquals(14.9, mixed[FuelType.GASOLINE]!!, 1e-9)
    }

    private fun record(
        model: String = "Onix",
        year: String = "2024",
        version: String = "1.0 M-6",
        gasolineCity: String = "13.3"
    ) = """{"marca": "Chevrolet", "modelo": "$model", "ano": "$year", "versao": "$version",
        "etanol_cidade": 9.3, "etanol_estrada": 11.4,
        "gasolina_cidade": $gasolineCity, "gasolina_estrada": 16.5}"""
}
