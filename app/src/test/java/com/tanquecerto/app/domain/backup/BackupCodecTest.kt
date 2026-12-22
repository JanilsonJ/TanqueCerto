package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCodecTest {
    private fun decode(text: String) = BackupDecoder.decode(text.toByteArray(), sharedVehicleId = "novo")

    private fun file(text: String) = (decode(text) as BackupDecoding.Success).file

    private fun content(text: String) = (file(text) as BackupFile.Full).content

    private fun problem(text: String) = (decode(text) as BackupDecoding.Refused).problem

    /** O arquivo completo do exemplo, com uma alteração. */
    private fun altered(change: JSONObject.() -> Unit): String =
        JSONObject(BackupEncoder.encode(fullFile)).apply(change).toString()

    private fun JSONObject.item(list: String, index: Int = 0): JSONObject = getJSONArray(list).getJSONObject(index)

    private fun assertInvalid(section: BackupSection, position: Int?, field: String?, change: JSONObject.() -> Unit) =
        assertEquals(
            BackupProblem.InvalidValue(BackupPlace(section, position, field)),
            problem(altered(change))
        )

    @Test
    fun everythingComesBackTheSame() {
        assertEquals(fullFile, file(BackupEncoder.encode(fullFile)))
    }

    @Test
    fun emptyAppComesBackTheSame() {
        val empty = BackupFile.Full(
            origin,
            BackupContent(
                vehicles = emptyList(),
                selectedVehicleId = null,
                settings = settings.copy(buttonPosition = ButtonPosition(ButtonSide.RIGHT)),
                monitoredApps = emptySet(),
                refuels = emptyList(),
                priceReadings = emptyList()
            )
        )

        assertEquals(empty, file(BackupEncoder.encode(empty)))
    }

    /** O arquivo já exportado continua valendo: renomear um campo ou um enum quebra este teste. */
    @Test
    fun readsAFileWrittenByVersionOne() {
        val written = """
            {
              "format": "tanquecerto", "version": 1, "kind": "backup",
              "createdAtMillis": 1766401200000, "appVersion": "3.0",
              "vehicles": [
                {
                  "id": "a", "name": "Onix", "engine": "FLEX", "kmPerLiter": {"ETHANOL": 9.5, "GASOLINE": 13},
                  "brand": "", "model": "", "modelVersion": "", "tankLiters": 44, "usage": "CITY",
                  "body": "PICKUP", "color": "WHITE",
                  "cityKmPerLiter": {"ETHANOL": 8, "GASOLINE": 12}, "roadKmPerLiter": {"ETHANOL": 10, "GASOLINE": 14},
                  "gasolineReminderKm": 5000, "photoJpegBase64": "/9j/BwcH"
                },
                {
                  "id": "b", "name": "Hilux", "engine": "DIESEL", "kmPerLiter": {"DIESEL": 11.2},
                  "brand": "", "model": "", "modelVersion": "", "body": "TRAIL", "color": "BROWN"
                }
              ],
              "selectedVehicleId": "b",
              "settings": {
                "theme": "SYSTEM", "autoCollapse": true, "premiumWarningEnabled": true,
                "premiumToleranceThousandths": 150, "buttonSide": "LEFT", "buttonHeightFraction": 0.5
              },
              "monitoredApps": ["com.abc"],
              "refuels": [
                {
                  "id": "r", "vehicleId": "a", "atMillis": 1766000000000, "fuel": "REGULAR",
                  "priceThousandths": 6000, "cashbackThousandths": 100, "milliliters": 10000, "totalCents": 6000,
                  "odometerKm": 123, "fullTank": true, "missedPrevious": false,
                  "compared": {"fuel": "ETHANOL", "priceThousandths": 4000, "relativeYield": 0.7}
                }
              ],
              "priceReadings": [
                {"appPackage": "com.abc", "fuel": "DIESEL_S10", "priceThousandths": 6000, "atMillis": 1766000000000}
              ]
            }
        """.trimIndent()

        val content = content(written)

        assertEquals(listOf("a", "b"), content.vehicles.map { it.vehicle.id })
        assertEquals(photo(), content.vehicles.first().photo)
        assertEquals(Consumption.of(diesel = 11.2), content.vehicles.last().vehicle.consumption)
        assertEquals("b", content.selectedVehicleId)
        assertEquals(0.15, content.settings.premiumGasolineTolerance, 0.0)
        assertEquals(listOf(100), content.refuels.map { it.cashback?.thousandths })
        assertEquals(setOf("com.abc"), content.monitoredApps)
    }

    @Test
    fun sharedVehicleCarriesNeitherIdNorPhotoAndGetsANewId() {
        val mine = onix.copy(photoPath = "/data/user/0/com.tanquecerto.app/files/vehicle_images/x.jpg")

        val text = BackupEncoder.encode(BackupFile.SharedVehicle(origin, mine))

        val vehicle = JSONObject(text).getJSONObject("vehicle")
        assertFalse(vehicle.has("id") || vehicle.has("photoJpegBase64") || "vehicle_images" in text)
        assertEquals(BackupFile.SharedVehicle(origin, onix.copy(id = "novo")), file(text))
    }

    @Test
    fun photoPathNeverLeavesNorEntersTheApp() {
        val local = content.copy(
            vehicles = listOf(BackupVehicle(onix.copy(photoPath = "/data/x.jpg"))),
            selectedVehicleId = null,
            refuels = emptyList()
        )
        val exported = BackupEncoder.encode(BackupFile.Full(origin, local))
        assertFalse("x.jpg" in exported)

        val hostile = altered { item("vehicles").put("photoPath", "../../databases/tanquecerto_history") }
        assertNull(content(hostile).vehicles.first().vehicle.photoPath)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = altered {
            put("nota", "de outra versão")
            item("vehicles").put("portas", 4)
            item("refuels").put("posto", JSONObject().put("nome", "x"))
        }

        assertEquals(fullFile, file(text))
    }

    @Test
    fun byteOrderMarkAndSpacesAroundAreAccepted() {
        assertEquals(fullFile, file("\uFEFF\n " + BackupEncoder.encode(fullFile) + "\r\n"))
    }

    @Test
    fun fileFromAnotherAppIsNotABackup() {
        listOf("", "   ", "olá", "[1,2]", "%PDF-1.7", "{}", """{"format":"outro","version":1}""").forEach {
            assertEquals(it, BackupProblem.NotABackup, problem(it))
        }
        assertEquals(
            BackupDecoding.Refused(BackupProblem.NotABackup),
            BackupDecoder.decode(jpeg(), sharedVehicleId = "novo")
        )
    }

    @Test
    fun newerVersionHasItsOwnReasonEvenWithContentItCannotRead() {
        assertEquals(
            BackupProblem.NewerVersion,
            problem("""{"format":"tanquecerto","version":2,"kind":"frota","vehicles":{}}""")
        )
        assertInvalid(BackupSection.HEADER, null, "version") { put("version", "1") }
        assertInvalid(BackupSection.HEADER, null, "version") { put("version", 0) }
        assertInvalid(BackupSection.HEADER, null, "kind") { put("kind", "frota") }
    }

    /** Em qualquer ponto do corte. */
    @Test
    fun truncatedFileIsDamaged() {
        val whole = BackupEncoder.encode(BackupFile.SharedVehicle(origin, onix)).toByteArray()

        (1 until whole.size).forEach { size ->
            assertEquals(
                "cortado em $size",
                BackupDecoding.Refused(BackupProblem.Damaged),
                BackupDecoder.decode(whole.copyOf(size), sharedVehicleId = "novo")
            )
        }
    }

    @Test
    fun corruptedTextIsDamaged() {
        val whole = BackupEncoder.encode(fullFile)

        listOf(
            whole.replaceFirst(":", ""),
            whole + whole,
            whole + "x",
            whole.replaceFirst("{", "{/* */"),
            whole.replace('"', '\'')
        ).forEach { assertEquals(BackupProblem.Damaged, problem(it)) }

        val badLetter = whole.toByteArray().also { it[whole.indexOf("Chevrolet")] = 0xC3.toByte() }
        assertEquals(
            BackupDecoding.Refused(BackupProblem.Damaged),
            BackupDecoder.decode(badLetter, sharedVehicleId = "novo")
        )
    }

    @Test
    fun hugeFileIsRefusedBeforeBeingRead() {
        assertEquals(
            BackupDecoding.Refused(BackupProblem.TooLarge),
            BackupDecoder.decode(ByteArray(BackupLimits.MAX_FILE_BYTES + 1) { '{'.code.toByte() }, "novo")
        )
        val manyValues = "{\"format\":\"tanquecerto\",\"x\":[" + "0,".repeat(BackupLimits.MAX_VALUES) + "0]}"
        assertEquals(BackupProblem.TooLarge, problem(manyValues))
    }

    /** O `org.json` do Android desce por recursão: sem a conferência, isto derruba o app. */
    @Test
    fun deepNestingIsRefusedEvenWhenHiddenInQuotes() {
        val nested = "[".repeat(100_000)
        listOf(
            "{\"format\":\"tanquecerto\",\"x\":$nested",
            "{\"format\":\"tanquecerto\",\"x\":$nested${"]".repeat(100_000)}}",
            "{\"x\":'\"',\"y\":$nested",
            "{\"x\":\"\\\"\",\"y\":$nested"
        ).forEach { assertEquals(BackupProblem.Damaged, problem(it)) }
    }

    @Test
    fun invalidVehicleSaysWhichOneAndWhere() {
        fun invalid(field: String, change: JSONObject.() -> Unit) =
            assertInvalid(BackupSection.VEHICLE, 2, field) { item("vehicles", 1).change() }

        invalid("id") { put("id", "onix") }
        invalid("id") { put("id", "a|b") }
        invalid("id") { put("id", "a\nb") }
        invalid("id") { put("id", " ") }
        invalid("id") { remove("id") }
        invalid("name") { put("name", "x".repeat(501)) }
        invalid("name") { put("name", 12) }
        invalid("name") { put("name", JSONObject.NULL) }
        invalid("engine") { put("engine", "HYDROGEN") }
        invalid("body") { remove("body") }
        invalid("tankLiters") { put("tankLiters", 0) }
        invalid("tankLiters") { put("tankLiters", 44.5) }
        invalid("tankLiters") { put("tankLiters", "44") }
        invalid("gasolineReminderKm") { put("gasolineReminderKm", 99999999999L) }
        invalid("kmPerLiter") { put("kmPerLiter", 13) }
        invalid("kmPerLiter.GASOLINE") { getJSONObject("kmPerLiter").put("GASOLINE", -1) }
        invalid("kmPerLiter.GASOLINE") { getJSONObject("kmPerLiter").put("GASOLINE", 1e300) }
        invalid("kmPerLiter.ETHANOL") { getJSONObject("kmPerLiter").put("ETHANOL", 9) }
        invalid("photoJpegBase64") { put("photoJpegBase64", "não é base64") }
        invalid("photoJpegBase64") { put("photoJpegBase64", "AAAA") }
        assertInvalid(BackupSection.VEHICLE, 1, "cityKmPerLiter") {
            item("vehicles").getJSONObject("cityKmPerLiter").remove("ETHANOL")
        }
        assertInvalid(BackupSection.VEHICLE, 1, null) { getJSONArray("vehicles").put(0, "texto") }
    }

    /** `1e999` não cabe em número nenhum: o Android lê infinito. */
    @Test
    fun absurdNumbersAreRefused() {
        val text = BackupEncoder.encode(fullFile)

        assertEquals(
            BackupProblem.InvalidValue(BackupPlace(BackupSection.VEHICLE, 1, "kmPerLiter.ETHANOL")),
            problem(text.replace("9.35", "1e999"))
        )
        assertEquals(
            BackupProblem.InvalidValue(BackupPlace(BackupSection.REFUEL, 1, "atMillis")),
            problem(text.replace("1766000000000", "99999999999999999999999"))
        )
    }

    @Test
    fun invalidRefuelSaysWhichOneAndWhere() {
        fun invalid(field: String?, change: JSONObject.() -> Unit) =
            assertInvalid(BackupSection.REFUEL, 1, field) { item("refuels").change() }

        invalid("vehicleId") { put("vehicleId", "sumiu") }
        invalid("atMillis") { put("atMillis", 0) }
        invalid("fuel") { put("fuel", "GNV") }
        invalid("priceThousandths") { put("priceThousandths", -4000) }
        invalid("milliliters") { put("milliliters", 500_001) }
        invalid("totalCents") { put("totalCents", 1_000_001) }
        invalid("odometerKm") { put("odometerKm", -1) }
        invalid("fullTank") { put("fullTank", "true") }
        // Cada valor é possível, mas não juntos.
        invalid(null) { put("totalCents", 100) }
        invalid(null) { put("cashbackThousandths", 4_199) }
        invalid("compared") { getJSONObject("compared").put("relativeYield", 0) }
        invalid("compared.priceThousandths") { getJSONObject("compared").put("priceThousandths", 0) }
        invalid(null) { getJSONObject("compared").put("fuel", "ETHANOL") }
        assertInvalid(BackupSection.REFUEL, 2, "id") { item("refuels", 1).put("id", "r1") }
    }

    @Test
    fun invalidValueInTheOtherSectionsSaysWhere() {
        assertInvalid(BackupSection.HEADER, null, "createdAtMillis") { put("createdAtMillis", Long.MAX_VALUE) }
        assertInvalid(BackupSection.HEADER, null, "selectedVehicleId") { put("selectedVehicleId", "sumiu") }
        assertInvalid(BackupSection.HEADER, null, "refuels") { remove("refuels") }
        assertInvalid(BackupSection.HEADER, null, "vehicles") {
            put("vehicles", JSONArray(List(201) { JSONObject() }))
        }
        assertInvalid(BackupSection.SETTINGS, null, "theme") { getJSONObject("settings").put("theme", "NEON") }
        assertInvalid(BackupSection.SETTINGS, null, "premiumToleranceThousandths") {
            getJSONObject("settings").put("premiumToleranceThousandths", 1_001)
        }
        assertInvalid(BackupSection.SETTINGS, null, "buttonHeightFraction") {
            getJSONObject("settings").put("buttonHeightFraction", 1.5)
        }
        assertInvalid(BackupSection.MONITORED_APP, 2, null) { put("monitoredApps", JSONArray(listOf("a.b", "../c"))) }
        assertInvalid(BackupSection.PRICE_READING, 1, "appPackage") { item("priceReadings").put("appPackage", "") }
    }

    /** O que o app aceita guardar tem de voltar: recusar na restauração seria perder o backup. */
    @Test
    fun acceptsValuesOutsideTheFormRanges() {
        val legacy = motorcycle.copy(
            name = "",
            consumption = Consumption.of(gasoline = 95.0),
            tankLiters = 1
        )
        val old = content.copy(
            vehicles = listOf(BackupVehicle(legacy)),
            refuels = emptyList(),
            settings = settings.copy(premiumGasolineTolerance = 0.05)
        )

        val vehicles: List<Vehicle> = content(BackupEncoder.encode(BackupFile.Full(origin, old)))
            .vehicles.map { it.vehicle }

        assertEquals(listOf(legacy), vehicles)
    }

    @Test
    fun photoOutsideTheSizeOrFormatIsNotAccepted() {
        assertNull(BackupPhoto.of(byteArrayOf(1, 2, 3, 4)))
        assertNull(BackupPhoto.of(byteArrayOf()))
        assertNull(BackupPhoto.of(jpeg(BackupLimits.MAX_PHOTO_BYTES + 1)))
        assertEquals(jpeg().toList(), photo().bytes().toList())
    }
}
