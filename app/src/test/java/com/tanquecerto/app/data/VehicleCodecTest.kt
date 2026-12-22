package com.tanquecerto.app.data

import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class VehicleCodecTest {
    private val full = Vehicle(
        id = "a1",
        name = "Meu Onix",
        gasolineKmPerLiter = 13.3,
        ethanolKmPerLiter = 9.3,
        brand = "Chevrolet",
        model = "Onix",
        version = "10MT HB",
        tankLiters = 44,
        usage = UsageProfile.ROAD,
        body = CarBody.SEDAN,
        color = CarColor.BLUE,
        photoPath = "/data/fotos/a 1.jpg"
    )

    private fun decode(line: String, legacyTank: Int? = null): Vehicle =
        requireNotNull(VehicleCodec.decode(line, legacyTank)) { "Linha ilegível: $line" }

    @Test
    fun readsSixFieldLine() {
        val expected = Vehicle(id = "a1", name = "Meu Onix", gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3)

        assertEquals(expected, decode(LegacyLines.sixFields()))
    }

    @Test
    fun readsElevenFieldLine() {
        val line = LegacyLines.elevenFields(category = "Sedan", imageUrl = "https://exemplo.invalid/a.jpg")
        val expected = Vehicle(
            id = "a1",
            name = "Meu Onix",
            gasolineKmPerLiter = 13.3,
            ethanolKmPerLiter = 9.3,
            brand = "Chevrolet",
            model = "Onix",
            version = "1.0 MT • 2024",
            body = CarBody.SEDAN
        )

        assertEquals(11, line.split('|').size)
        assertEquals(expected, decode(line))
    }

    @Test
    fun readsTwelveFieldLineWithPhoto() {
        val path = "/data/user/0/com.tanquecerto.app/files/vehicle_images/foto ç.jpg"
        val line = LegacyLines.twelveFields(name = "Carro da Mãe | 2", category = "SUV", photoPath = path)
        val expected = Vehicle(
            id = "a1",
            name = "Carro da Mãe | 2",
            gasolineKmPerLiter = 13.3,
            ethanolKmPerLiter = 9.3,
            brand = "Chevrolet",
            model = "Onix",
            version = "1.0 MT • 2024",
            tankLiters = 44,
            body = CarBody.SUV,
            photoPath = path
        )

        assertEquals(12, line.split('|').size)
        assertEquals(expected, decode(line, legacyTank = 44))
    }

    @Test
    fun writesNineteenFieldsInContractPositions() {
        assertEquals(
            "a1|Meu+Onix|13.3|9.3||true|Chevrolet|Onix|10MT+HB||sedan|%2Fdata%2Ffotos%2Fa+1.jpg|44|road|blue||||",
            VehicleCodec.encode(full)
        )
    }

    @Test
    fun readsFifteenFieldLineAndIgnoresLegacyTank() {
        assertEquals(full, decode(VehicleCodec.encode(full), legacyTank = 60))
    }

    @Test
    fun readsFifteenFieldLineWithoutRoutes() {
        val line = VehicleCodec.encode(full).removeSuffix("||||")

        assertEquals(15, line.split('|').size)
        assertEquals(full, decode(line))
    }

    @Test
    fun ignoresFieldsBeyondTheKnownOnes() {
        assertEquals(full, decode(VehicleCodec.encode(full) + "|futuro|outro"))
    }

    @Test
    fun roundTripsAccentsSeparatorAndLineBreak() {
        val vehicle = full.copy(
            name = "Fusca \"azul\" | da vó\nJoão +100%\r",
            brand = "Citroën",
            model = "C3|Aircross",
            version = "linha\n2",
            photoPath = "/fotos/ç|ã.jpg"
        )
        val line = VehicleCodec.encode(vehicle)

        assertEquals(19, line.split('|').size)
        assertEquals(-1, line.indexOf('\n'))
        assertEquals(vehicle, decode(line))
    }

    @Test
    fun roundTripsMissingOptionalFields() {
        val vehicle = Vehicle(id = "b2", name = "Sem dados", gasolineKmPerLiter = null, ethanolKmPerLiter = null)

        assertEquals(vehicle, decode(VehicleCodec.encode(vehicle), legacyTank = 44))
    }

    @Test
    fun writesEveryBodyUsageAndColorValue() {
        fun field(vehicle: Vehicle, index: Int) = VehicleCodec.encode(vehicle).split('|')[index]

        assertEquals(
            listOf("hatch", "sedan", "suv", "picape", "perua", "minivan"),
            CarBody.entries.map { field(full.copy(body = it), 10) }
        )
        assertEquals(listOf("city", "mixed", "road"), UsageProfile.entries.map { field(full.copy(usage = it), 13) })
        assertEquals(
            listOf("white", "silver", "gray", "black", "red", "blue", "green", "brown"),
            CarColor.entries.map { field(full.copy(color = it), 14) }
        )
        CarBody.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(body = it))).body) }
        UsageProfile.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(usage = it))).usage) }
        CarColor.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(color = it))).color) }
    }

    @Test
    fun migratesEveryOldCategory() {
        val expected = mapOf(
            "car" to CarBody.HATCH,
            "Carro" to CarBody.HATCH,
            "" to CarBody.HATCH,
            "Conversível" to CarBody.HATCH,
            "Hatch" to CarBody.HATCH,
            "Sedan" to CarBody.SEDAN,
            "SUV" to CarBody.SUV,
            "Picape" to CarBody.PICKUP,
            "Utilitário" to CarBody.MINIVAN
        )

        expected.forEach { (category, body) ->
            assertEquals(category, body, decode(LegacyLines.twelveFields(category = category)).body)
        }
    }

    @Test
    fun absentTankFieldUsesLegacySettingOnlyWhenItExists() {
        assertEquals(44, decode(LegacyLines.twelveFields(), legacyTank = 44).tankLiters)
        assertNull(decode(LegacyLines.twelveFields(), legacyTank = null).tankLiters)
    }

    @Test
    fun emptyTankFieldMeansNotInformed() {
        val line = VehicleCodec.encode(full.copy(tankLiters = null))

        assertNull(decode(line, legacyTank = 44).tankLiters)
    }

    @Test
    fun absentColorAndUsageGetDefaults() {
        val vehicle = decode(LegacyLines.twelveFields())

        assertEquals(CarColor.RED, vehicle.color)
        assertNull(vehicle.usage)
    }

    @Test
    fun vehicleThatDoesNotAcceptEthanolLosesEthanolConsumption() {
        val vehicle = decode(LegacyLines.sixFields(acceptsEthanol = false, diesel = 11.0))

        assertNull(vehicle.ethanolKmPerLiter)
        assertEquals(13.3, requireNotNull(vehicle.gasolineKmPerLiter), 0.0)
    }

    @Test
    fun rejectsUnreadableLines() {
        assertNotNull(VehicleCodec.decode("id|nome|1|1||true", null))
        assertNull(VehicleCodec.decode("id|nome|1|1|", null))
        assertNull(VehicleCodec.decode("id|nome|1|1||talvez", null))
        assertNull(VehicleCodec.decode("id|nome%zz|1|1||true", null))
        assertNull(VehicleCodec.decode("id|nome|1|1||true|marca%|m|v", null))
    }

    @Test
    fun refusesIdThatWouldBreakTheLine() {
        assertThrows(IllegalArgumentException::class.java) { VehicleCodec.encode(full.copy(id = "a|b")) }
        assertThrows(IllegalArgumentException::class.java) { VehicleCodec.encode(full.copy(id = "a\nb")) }
    }
}
