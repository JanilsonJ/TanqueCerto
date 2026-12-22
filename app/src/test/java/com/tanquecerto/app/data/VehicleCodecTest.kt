package com.tanquecerto.app.data

import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class VehicleCodecTest {
    private val full = Vehicle(
        id = "a1",
        name = "Meu Onix",
        engine = EngineType.FLEX,
        consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3),
        brand = "Chevrolet",
        model = "Onix",
        version = "10MT HB",
        tankLiters = 44,
        usage = UsageProfile.ROAD,
        body = VehicleBody.SEDAN,
        color = CarColor.BLUE,
        photoPath = "/data/fotos/a 1.jpg"
    )

    private fun decode(line: String, legacyTank: Int? = null): Vehicle =
        requireNotNull(VehicleCodec.decode(line, legacyTank)) { "Linha ilegível: $line" }

    /** A linha como uma versão anterior, com menos campos, a gravava. */
    private fun firstFields(vehicle: Vehicle, count: Int) =
        VehicleCodec.encode(vehicle).split('|').take(count).joinToString("|")

    @Test
    fun readsSixFieldLine() {
        val expected = Vehicle(id = "a1", name = "Meu Onix", engine = EngineType.FLEX, consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3))

        assertEquals(expected, decode(LegacyLines.sixFields()))
    }

    @Test
    fun readsElevenFieldLine() {
        val line = LegacyLines.elevenFields(category = "Sedan", imageUrl = "https://exemplo.invalid/a.jpg")
        val expected = Vehicle(
            id = "a1",
            name = "Meu Onix",
            engine = EngineType.FLEX,
            consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3),
            brand = "Chevrolet",
            model = "Onix",
            version = "1.0 MT • 2024",
            body = VehicleBody.SEDAN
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
            engine = EngineType.FLEX,
            consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3),
            brand = "Chevrolet",
            model = "Onix",
            version = "1.0 MT • 2024",
            tankLiters = 44,
            body = VehicleBody.SUV,
            photoPath = path
        )

        assertEquals(12, line.split('|').size)
        assertEquals(expected, decode(line, legacyTank = 44))
    }

    @Test
    fun writesEveryFieldInItsContractPosition() {
        assertEquals(
            "a1|Meu+Onix|13.3|9.3||true|Chevrolet|Onix|10MT+HB||sedan|%2Fdata%2Ffotos%2Fa+1.jpg|44|road|blue|||||flex|||",
            VehicleCodec.encode(full)
        )
        val diesel = full.copy(
            engine = EngineType.DIESEL,
            consumption = Consumption.of(diesel = 10.5),
            city = Consumption.of(diesel = 9.5),
            road = Consumption.of(diesel = 12.0)
        )
        assertEquals(
            "a1|Meu+Onix|||10.5|true|Chevrolet|Onix|10MT+HB||sedan|%2Fdata%2Ffotos%2Fa+1.jpg|44|road|blue|||||" +
                "diesel||9.5|12.0",
            VehicleCodec.encode(diesel)
        )
        assertEquals(diesel, decode(VehicleCodec.encode(diesel)))
    }

    @Test
    fun presentTankFieldIgnoresTheLegacySetting() {
        assertEquals(full, decode(VehicleCodec.encode(full), legacyTank = 60))
    }

    @Test
    fun readsFifteenFieldLineWithoutRoutes() {
        val line = firstFields(full, 15)

        assertEquals(15, line.split('|').size)
        assertEquals(full, decode(line))
    }

    @Test
    fun readsNineteenFieldLineWithRoutes() {
        val vehicle = full.copy(
            city = Consumption.of(ethanol = 9.3, gasoline = 13.3),
            road = Consumption.of(ethanol = 11.3, gasoline = 16.3)
        )
        val line = firstFields(vehicle, 19)

        assertEquals(19, line.split('|').size)
        assertEquals(vehicle, decode(line))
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

        assertEquals(23, line.split('|').size)
        assertEquals(-1, line.indexOf('\n'))
        assertEquals(vehicle, decode(line))
    }

    @Test
    fun roundTripsMissingOptionalFields() {
        val vehicle = Vehicle(id = "b2", name = "Sem dados", engine = EngineType.FLEX, consumption = Consumption())

        assertEquals(vehicle, decode(VehicleCodec.encode(vehicle), legacyTank = 44))
    }

    @Test
    fun writesEveryBodyUsageAndColorValue() {
        fun field(vehicle: Vehicle, index: Int) = VehicleCodec.encode(vehicle).split('|')[index]

        assertEquals(
            listOf("hatch", "sedan", "suv", "picape", "perua", "minivan", "street", "scooter", "trail"),
            VehicleBody.entries.map { field(full.copy(body = it), 10) }
        )
        assertEquals(listOf("city", "mixed", "road"), UsageProfile.entries.map { field(full.copy(usage = it), 13) })
        assertEquals(
            listOf("white", "silver", "gray", "black", "red", "blue", "green", "brown"),
            CarColor.entries.map { field(full.copy(color = it), 14) }
        )
        VehicleBody.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(body = it))).body) }
        UsageProfile.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(usage = it))).usage) }
        CarColor.entries.forEach { assertEquals(it, decode(VehicleCodec.encode(full.copy(color = it))).color) }
    }

    @Test
    fun migratesEveryOldCategory() {
        val expected = mapOf(
            "car" to VehicleBody.HATCH,
            "Carro" to VehicleBody.HATCH,
            "" to VehicleBody.HATCH,
            "Conversível" to VehicleBody.HATCH,
            "Hatch" to VehicleBody.HATCH,
            "Sedan" to VehicleBody.SEDAN,
            "SUV" to VehicleBody.SUV,
            "Picape" to VehicleBody.PICKUP,
            "Utilitário" to VehicleBody.MINIVAN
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

        assertNull(vehicle.kmPerLiter(FuelType.ETHANOL))
        assertEquals(13.3, requireNotNull(vehicle.kmPerLiter(FuelType.GASOLINE)), 0.0)
    }

    /** O app sempre ignorou este campo em carro flex; um valor nele não faz o carro virar diesel. */
    @Test
    fun dieselConsumptionInAnOldLineDoesNotChangeTheEngine() {
        val withDiesel = decode(LegacyLines.sixFields(diesel = 11.0))

        assertEquals(decode(LegacyLines.sixFields()), withDiesel)
        assertEquals(EngineType.FLEX, withDiesel.engine)
    }

    @Test
    fun roundTripsMotorcycleWithOneFuelAndReminder() {
        val biz = Vehicle(
            id = "b1", name = "Biz", engine = EngineType.GASOLINE, consumption = Consumption.of(gasoline = 52.0),
            tankLiters = 5, body = VehicleBody.SCOOTER,
            city = Consumption.of(gasoline = 52.0), road = Consumption.of(gasoline = 58.0)
        )
        val flex = full.copy(gasolineReminderKm = 5_000)

        assertEquals(biz, decode(VehicleCodec.encode(biz)))
        assertEquals(flex, decode(VehicleCodec.encode(flex)))
    }

    @Test
    fun halfARouteIsDiscarded() {
        val vehicle = full.copy(city = Consumption.of(ethanol = 9.3), road = Consumption.of(gasoline = 16.3))

        assertEquals(full, decode(VehicleCodec.encode(vehicle)))
    }

    @Test
    fun rejectsUnreadableLines() {
        assertNotNull(VehicleCodec.decode("id|nome|1|1||true", null))
        assertNull(VehicleCodec.decode("id|nome|1|1|", null))
        assertNull(VehicleCodec.decode("id|nome|1|1||talvez", null))
        assertNull(VehicleCodec.decode("id|nome%zz|1|1||true", null))
        assertNull(VehicleCodec.decode("id|nome|1|1||true|marca%|m|v", null))
        // Motor que esta versão não conhece: adivinhar seria comparar errado.
        assertNull(VehicleCodec.decode(VehicleCodec.encode(full).replace("|flex|", "|gnv|"), null))
    }

    @Test
    fun refusesIdThatWouldBreakTheLine() {
        assertThrows(IllegalArgumentException::class.java) { VehicleCodec.encode(full.copy(id = "a|b")) }
        assertThrows(IllegalArgumentException::class.java) { VehicleCodec.encode(full.copy(id = "a\nb")) }
    }
}
