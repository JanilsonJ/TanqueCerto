package com.tanquecerto.app.data

import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Um veículo por linha, em campos separados por `|`. A posição de cada campo é contrato:
 * campo novo entra sempre no fim, e os reservados continuam no lugar.
 */
object VehicleCodec {
    private const val SEPARATOR = '|'

    /** Formato mais antigo gravado pelo app: id, nome, gasolina, etanol, diesel e aceita etanol. */
    private const val MINIMUM_FIELDS = 6

    private const val ID = 0
    private const val NAME = 1
    private const val GASOLINE = 2
    private const val ETHANOL = 3
    private const val DIESEL = 4
    private const val ACCEPTS_ETHANOL = 5
    private const val BRAND = 6
    private const val MODEL = 7
    private const val VERSION = 8
    private const val BODY = 10
    private const val PHOTO = 11
    private const val TANK = 12
    private const val USAGE = 13
    private const val COLOR = 14
    private const val CITY_GASOLINE = 15
    private const val CITY_ETHANOL = 16
    private const val ROAD_GASOLINE = 17
    private const val ROAD_ETHANOL = 18
    private const val ENGINE = 19
    private const val GASOLINE_REMINDER = 20
    private const val CITY_DIESEL = 21
    private const val ROAD_DIESEL = 22

    fun encode(vehicle: Vehicle): String {
        // O id vai sem codificação: um separador nele embaralharia a linha inteira.
        require(SEPARATOR !in vehicle.id && '\n' !in vehicle.id) { "Id de veículo com separador" }
        return listOf(
            vehicle.id,
            escape(vehicle.name),
            number(vehicle.consumption, FuelType.GASOLINE),
            number(vehicle.consumption, FuelType.ETHANOL),
            number(vehicle.consumption, FuelType.DIESEL),
            "true", // aceita etanol, reservado: a versão anterior exige um booleano aqui
            escape(vehicle.brand),
            escape(vehicle.model),
            escape(vehicle.version),
            "", // link da imagem, reservado
            bodyValue(vehicle.body),
            escape(vehicle.photoPath.orEmpty()),
            vehicle.tankLiters?.toString().orEmpty(),
            vehicle.usage?.let(::usageValue).orEmpty(),
            colorValue(vehicle.color),
            number(vehicle.city, FuelType.GASOLINE),
            number(vehicle.city, FuelType.ETHANOL),
            number(vehicle.road, FuelType.GASOLINE),
            number(vehicle.road, FuelType.ETHANOL),
            engineValue(vehicle.engine),
            vehicle.gasolineReminderKm?.toString().orEmpty(),
            number(vehicle.city, FuelType.DIESEL),
            number(vehicle.road, FuelType.DIESEL)
        ).joinToString(SEPARATOR.toString())
    }

    /** Existe mesmo na linha que [decode] não entende. */
    fun idOf(line: String): String = line.substringBefore(SEPARATOR)

    /**
     * Devolve `null` para linha ilegível; quem chama deve preservá-la. [legacyTankLiters] é o
     * antigo ajuste global, usado só quando a linha é anterior ao campo de tanque.
     */
    fun decode(line: String, legacyTankLiters: Int?): Vehicle? {
        val fields = line.split(SEPARATOR)
        if (fields.size < MINIMUM_FIELDS) return null
        val acceptsEthanol = fields[ACCEPTS_ETHANOL].toBooleanStrictOrNull() ?: return null
        val engine = engineOf(fields.getOrNull(ENGINE)) ?: return null
        val name = unescape(fields[NAME]) ?: return null
        val brand = unescape(fields.getOrNull(BRAND).orEmpty()) ?: return null
        val model = unescape(fields.getOrNull(MODEL).orEmpty()) ?: return null
        val version = unescape(fields.getOrNull(VERSION).orEmpty()) ?: return null
        val category = unescape(fields.getOrNull(BODY).orEmpty()) ?: return null
        val photoPath = unescape(fields.getOrNull(PHOTO).orEmpty()) ?: return null
        val tankField = fields.getOrNull(TANK)
        return Vehicle(
            id = fields[ID],
            name = name,
            engine = engine,
            consumption = consumptionOf(
                fields, engine, GASOLINE, ETHANOL.takeIf { acceptsEthanol }, DIESEL
            ),
            brand = brand,
            model = model,
            version = version,
            // Campo ausente herda o ajuste antigo; presente e vazio é "não informado".
            tankLiters = if (tankField == null) legacyTankLiters else positiveInt(tankField),
            usage = fields.getOrNull(USAGE)?.let { value -> UsageProfile.entries.firstOrNull { usageValue(it) == value } },
            body = bodyOf(category),
            color = fields.getOrNull(COLOR)?.let { value -> CarColor.entries.firstOrNull { colorValue(it) == value } }
                ?: CarColor.RED,
            photoPath = photoPath.ifBlank { null },
            // Meio par não serve para comparar.
            city = consumptionOf(fields, engine, CITY_GASOLINE, CITY_ETHANOL, CITY_DIESEL)
                .takeIf { it.covers(engine) },
            road = consumptionOf(fields, engine, ROAD_GASOLINE, ROAD_ETHANOL, ROAD_DIESEL)
                .takeIf { it.covers(engine) },
            gasolineReminderKm = fields.getOrNull(GASOLINE_REMINDER)?.let(::positiveInt)
        )
    }

    /**
     * Lê só o que o motor aceita: linhas antigas podem ter consumo de diesel em carro flex, que o app
     * sempre ignorou.
     */
    private fun consumptionOf(
        fields: List<String>,
        engine: EngineType,
        gasoline: Int,
        ethanol: Int?,
        diesel: Int
    ): Consumption = Consumption(
        engine.fuelTypes.mapNotNull { type ->
            val position = when (type) {
                FuelType.GASOLINE -> gasoline
                FuelType.ETHANOL -> ethanol
                FuelType.DIESEL -> diesel
            }
            position?.let(fields::getOrNull)?.toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }?.let { type to it }
        }.toMap()
    )

    private fun number(consumption: Consumption?, type: FuelType): String =
        consumption?.get(type)?.toString().orEmpty()

    private fun positiveInt(text: String): Int? = text.toIntOrNull()?.takeIf { it > 0 }

    /** Motor ausente é flex, o único que existia. Um valor desconhecido torna a linha ilegível. */
    private fun engineOf(value: String?): EngineType? =
        if (value.isNullOrEmpty()) EngineType.FLEX else EngineType.entries.firstOrNull { engineValue(it) == value }

    private fun engineValue(engine: EngineType): String = when (engine) {
        EngineType.FLEX -> "flex"
        EngineType.GASOLINE -> "gasoline"
        EngineType.DIESEL -> "diesel"
    }

    /** Aceita também a categoria em texto livre das versões anteriores. */
    private fun bodyOf(category: String): VehicleBody {
        val normalized = category.trim().lowercase()
        if (normalized == "utilitário") return VehicleBody.MINIVAN
        return VehicleBody.entries.firstOrNull { bodyValue(it) == normalized } ?: VehicleBody.HATCH
    }

    private fun bodyValue(body: VehicleBody): String = when (body) {
        VehicleBody.HATCH -> "hatch"
        VehicleBody.SEDAN -> "sedan"
        VehicleBody.SUV -> "suv"
        VehicleBody.PICKUP -> "picape"
        VehicleBody.WAGON -> "perua"
        VehicleBody.MINIVAN -> "minivan"
        VehicleBody.STREET -> "street"
        VehicleBody.SCOOTER -> "scooter"
        VehicleBody.TRAIL -> "trail"
    }

    private fun usageValue(usage: UsageProfile): String = when (usage) {
        UsageProfile.CITY -> "city"
        UsageProfile.MIXED -> "mixed"
        UsageProfile.ROAD -> "road"
    }

    private fun colorValue(color: CarColor): String = when (color) {
        CarColor.WHITE -> "white"
        CarColor.SILVER -> "silver"
        CarColor.GRAY -> "gray"
        CarColor.BLACK -> "black"
        CarColor.RED -> "red"
        CarColor.BLUE -> "blue"
        CarColor.GREEN -> "green"
        CarColor.BROWN -> "brown"
    }

    private fun escape(text: String): String = URLEncoder.encode(text, StandardCharsets.UTF_8.name())

    private fun unescape(text: String): String? = try {
        URLDecoder.decode(text, StandardCharsets.UTF_8.name())
    } catch (_: IllegalArgumentException) {
        // Sequência "%" inválida: a linha é ilegível, e a loja registra e preserva.
        null
    }
}
