package com.tanquecerto.app.data

import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.ConsumptionPair
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Um carro por linha, em campos separados por `|`. A posição de cada campo é contrato:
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

    fun encode(vehicle: Vehicle): String {
        // O id vai sem codificação: um separador nele embaralharia a linha inteira.
        require(SEPARATOR !in vehicle.id && '\n' !in vehicle.id) { "Id de carro com separador" }
        return listOf(
            vehicle.id,
            escape(vehicle.name),
            vehicle.gasolineKmPerLiter?.toString().orEmpty(),
            vehicle.ethanolKmPerLiter?.toString().orEmpty(),
            "", // diesel, reservado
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
            vehicle.city?.gasolineKmPerLiter?.toString().orEmpty(),
            vehicle.city?.ethanolKmPerLiter?.toString().orEmpty(),
            vehicle.road?.gasolineKmPerLiter?.toString().orEmpty(),
            vehicle.road?.ethanolKmPerLiter?.toString().orEmpty()
        ).joinToString(SEPARATOR.toString())
    }

    /**
     * Devolve `null` para linha ilegível; quem chama deve preservá-la. [legacyTankLiters] é o
     * antigo ajuste global, usado só quando a linha é anterior ao campo de tanque.
     */
    fun decode(line: String, legacyTankLiters: Int?): Vehicle? {
        val fields = line.split(SEPARATOR)
        if (fields.size < MINIMUM_FIELDS) return null
        val acceptsEthanol = fields[ACCEPTS_ETHANOL].toBooleanStrictOrNull() ?: return null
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
            gasolineKmPerLiter = fields[GASOLINE].toDoubleOrNull(),
            ethanolKmPerLiter = fields[ETHANOL].toDoubleOrNull().takeIf { acceptsEthanol },
            brand = brand,
            model = model,
            version = version,
            // Campo ausente herda o ajuste antigo; presente e vazio é "não informado".
            tankLiters = if (tankField == null) legacyTankLiters else tankField.toIntOrNull()?.takeIf { it > 0 },
            usage = fields.getOrNull(USAGE)?.let { value -> UsageProfile.entries.firstOrNull { usageValue(it) == value } },
            body = bodyOf(category),
            color = fields.getOrNull(COLOR)?.let { value -> CarColor.entries.firstOrNull { colorValue(it) == value } }
                ?: CarColor.RED,
            photoPath = photoPath.ifBlank { null },
            city = pairOf(fields, CITY_GASOLINE, CITY_ETHANOL),
            road = pairOf(fields, ROAD_GASOLINE, ROAD_ETHANOL)
        )
    }

    /** `null` se faltar um dos dois: meio par não serve para comparar. */
    private fun pairOf(fields: List<String>, gasoline: Int, ethanol: Int): ConsumptionPair? {
        val gasolineValue = fields.getOrNull(gasoline)?.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        val ethanolValue = fields.getOrNull(ethanol)?.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return ConsumptionPair(ethanolValue, gasolineValue)
    }

    /** Aceita também a categoria em texto livre das versões anteriores. */
    private fun bodyOf(category: String): CarBody {
        val normalized = category.trim().lowercase()
        if (normalized == "utilitário") return CarBody.MINIVAN
        return CarBody.entries.firstOrNull { bodyValue(it) == normalized } ?: CarBody.HATCH
    }

    private fun bodyValue(body: CarBody): String = when (body) {
        CarBody.HATCH -> "hatch"
        CarBody.SEDAN -> "sedan"
        CarBody.SUV -> "suv"
        CarBody.PICKUP -> "picape"
        CarBody.WAGON -> "perua"
        CarBody.MINIVAN -> "minivan"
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
