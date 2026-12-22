package com.tanquecerto.app.data.catalog

import java.io.File
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guarda o arquivo que vai no APK. */
class CatalogFileTest {

    @Test
    fun rejectsNothing() {
        assertEquals(emptyList<RejectedRecord>(), result.rejected)
        assertTrue(result.entries.size > 5000)
    }

    @Test
    fun hasNoDuplicatedBrand() {
        assertEquals(emptyList<List<String>>(), sameWhenFolded(catalog.brands()))
    }

    @Test
    fun brandsUseTheirProperNames() {
        assertEquals(
            listOf(
                "Audi", "BMW", "CAOA Chery", "Chery", "Chevrolet", "Citroën", "Fiat", "Ford", "GWM",
                "Honda", "Hyundai", "JAC", "Jaguar", "Jeep", "Kia", "Land Rover", "Mercedes-Benz",
                "Mitsubishi", "Nissan", "Peugeot", "RAM", "Renault", "Toyota", "Volkswagen"
            ),
            catalog.brands()
        )
    }

    @Test
    fun hasNoDuplicatedModelWithinABrand() {
        val duplicated = catalog.brands().flatMap { sameWhenFolded(catalog.models(it)) }
        assertEquals(emptyList<List<String>>(), duplicated)
    }

    @Test
    fun noModelStartsWithAnEngineSize() {
        val wrong = models().filter { Regex("""^\d\.?\d[ A-Z]*(MT|AT|L|-)|^\d\.\d""").containsMatchIn(it) }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun noModelCarriesASuffixFromTheTable() {
        val wrong = models().filter { Regex("""[()*]|\bMY ?\d""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        assertEquals(emptyList<String>(), wrong)
    }

    // Regra: cada palavra começa em maiúscula ou dígito. Só siglas ficam inteiras em maiúsculas,
    // códigos com dígito (HB20X, SW4) passam direto e as minúsculas são grafias da fabricante.
    @Test
    fun modelNamesFollowTheCasingRule() {
        val wrong = models().filter { model ->
            model.split(' ').any { word ->
                val shouting = word.length > 1 && word.none(Char::isDigit) && word.none(Char::isLowerCase)
                val lowerStart = word.first().isLowerCase()
                (shouting && word !in ACRONYMS) || (lowerStart && word !in LOWERCASE_NAMES)
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun keepsTheSpellingOfKnownModels() {
        val models = models().toSet()
        listOf("HB20X", "T-Cross", "HR-V", "EcoSport", "up!", "ix35", "C3 Aircross", "Dobló").forEach {
            assertTrue("faltou $it", it in models)
        }
    }

    @Test
    fun noTextCarriesSoftHyphens() {
        assertTrue(result.entries.none { '\u00ad' in "${it.model} ${it.version}" })
    }

    @Test
    fun ethanolToGasolineRatioIsPlausible() {
        val wrong = result.entries.filter {
            it.ethanolCity / it.gasolineCity !in RATIO_RANGE || it.ethanolRoad / it.gasolineRoad !in RATIO_RANGE
        }
        assertEquals(emptyList<CatalogEntry>(), wrong)
    }

    @Test
    fun consumptionIsPlausible() {
        val wrong = result.entries.filter { entry ->
            listOf(entry.ethanolCity, entry.ethanolRoad, entry.gasolineCity, entry.gasolineRoad)
                .any { it !in CONSUMPTION_RANGE }
        }
        assertEquals(emptyList<CatalogEntry>(), wrong)
    }

    @Test
    fun versionDetailsCoverAlmostEveryRecord() {
        val details = result.entries.map { VersionDetails.parse(it.version) }
        val total = details.size.toDouble()
        assertTrue(details.count { it.transmission != null } / total >= 0.97)
        assertTrue(details.count { it.engineLiters != null } / total >= 0.99)
    }

    private fun models() = catalog.brands().flatMap(catalog::models)

    private fun sameWhenFolded(names: List<String>): List<List<String>> = names
        .groupBy { name ->
            Normalizer.normalize(name, Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() || it in "+!" }
        }
        .values.filter { it.size > 1 }

    private companion object {
        val result = CatalogParser.parse(File("src/main/assets/inmetro_veiculos.json").readText())
        val catalog = Catalog(result.entries)
        val RATIO_RANGE = 0.55..0.85
        val CONSUMPTION_RANGE = 3.0..30.0
        val ACRONYMS = setOf("ASX", "BR", "CD", "CE", "CR-V", "CS", "FF", "HB", "HR-V", "NB", "QQ", "RS", "SD", "SW", "TSI", "WR-V")
        val LOWERCASE_NAMES = setOf("i20", "i30", "ix35", "up!")
    }
}
