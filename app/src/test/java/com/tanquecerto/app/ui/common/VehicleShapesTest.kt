package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.VehicleKind
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

/** Os desenhos dos carros precisam continuar iguais aos do design. */
class VehicleShapesTest {

    private val design =
        JSONObject(File("src/test/resources/design_tokens.json").readText())
            .getJSONObject("desenhosDoCarro")

    private val bodyKeys = mapOf(
        VehicleBody.HATCH to "hatch",
        VehicleBody.SEDAN to "sedan",
        VehicleBody.SUV to "suv",
        VehicleBody.PICKUP to "picape",
        VehicleBody.WAGON to "perua",
        VehicleBody.MINIVAN to "minivan"
    )

    private val colorKeys = mapOf(
        CarColor.WHITE to "branco",
        CarColor.SILVER to "prata",
        CarColor.GRAY to "cinza",
        CarColor.BLACK to "preto",
        CarColor.RED to "vermelho",
        CarColor.BLUE to "azul",
        CarColor.GREEN to "verde",
        CarColor.BROWN to "marrom"
    )

    private val resources: Map<String, String> by lazy {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/colors_car.xml"))
            .getElementsByTagName("color")
        (0 until nodes.length).map { nodes.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.uppercase() }
    }

    @Test
    fun usesTheDesignViewBox() {
        val viewBox = "0 0 ${VEHICLE_VIEWPORT_WIDTH.toInt()} ${VEHICLE_VIEWPORT_HEIGHT.toInt()}"
        assertEquals(viewBox, design.getString("viewBox"))
    }

    @Test
    fun copiesEveryBody() {
        val bodies = design.getJSONObject("carrocerias")
        assertEquals(bodies.keys().asSequence().toSet(), bodyKeys.values.toSet())
        val carBodies = VehicleBody.entries.filter { it.kind == VehicleKind.CAR }
        assertEquals(carBodies.toSet(), bodyKeys.keys)
        carBodies.forEach { body ->
            val json = bodies.getJSONObject(bodyKeys.getValue(body))
            val expected = carShape(
                body = json.getString("carroceria"),
                windows = json.getString("vidros"),
                lowerBand = json.getString("faixaInferior"),
                headlightX = json.getDouble("farolX").toFloat(),
                tailLightX = json.getDouble("lanternaX").toFloat()
            )
            assertEquals(body.name, expected, body.shape)
        }
    }

    @Test
    fun everyBodyHasItsOwnDrawing() {
        assertEquals(VehicleBody.entries.size, VehicleBody.entries.map { it.shape }.distinct().size)
    }

    /** A sombra da cena é uma só: quem não pisa na mesma linha dos carros flutua ou afunda. */
    @Test
    fun everyVehicleStandsOnTheSameGround() {
        val ground = CarParts.WHEEL_Y + CarParts.WHEEL_RADIUS
        VehicleBody.entries.forEach { body ->
            val tires = body.shape.layers.filter { it.part == VehiclePart.TIRE }
            assertEquals(body.name, 2, tires.size)
            tires.forEach { tire ->
                val (_, centerY, radius) = numbers(tire.path)
                assertEquals(body.name, ground, centerY + radius + (tire.stroke ?: 0f) / 2, GROUND_TOLERANCE)
            }
        }
    }

    @Test
    fun copiesThePartsSharedByAllBodies() {
        assertEquals(design.getString("porta").substringBefore(" ("), CarParts.DOOR)
        assertEquals(
            listOf(CarParts.HEADLIGHT_Y, CarParts.HEADLIGHT_WIDTH, CarParts.HEADLIGHT_HEIGHT, CarParts.LIGHT_RADIUS),
            rectNumbers(design.getString("farol"))
        )
        assertEquals(
            listOf(CarParts.TAIL_LIGHT_Y, CarParts.TAIL_LIGHT_WIDTH, CarParts.TAIL_LIGHT_HEIGHT, CarParts.LIGHT_RADIUS),
            rectNumbers(design.getString("lanterna"))
        )
        val wheels = design.getString("rodas")
        assertEquals(
            listOf(
                CarParts.FRONT_WHEEL_X, CarParts.WHEEL_Y, CarParts.REAR_WHEEL_X, CarParts.WHEEL_Y,
                CarParts.WHEEL_RADIUS, CarParts.HUB_RADIUS
            ),
            numbers(wheels.replace(HEX, ""))
        )
    }

    @Test
    fun copiesThePartColors() {
        assertEquals(hexColors("farol"), listOf(resources.getValue("car_headlight")))
        assertEquals(hexColors("lanterna"), listOf(resources.getValue("car_tail_light")))
        assertEquals(hexColors("rodas"), listOf(resources.getValue("car_tire"), resources.getValue("car_hub")))
    }

    /** Cores com transparência: o design as escreve como "#RRGGBB a NN%" ou "preta a NN%". */
    @Test
    fun copiesTheTranslucentColorsAndStrokes() {
        val door = design.getString("porta").substringAfter(" (")
        assertEquals(translucent(door), resources.getValue("car_door"))
        assertEquals(numberAfterColor(door), CarParts.DOOR_STROKE)

        val (outline, darkOutline) = design.getString("contorno").split(";")
        assertEquals(translucent(outline), resources.getValue("car_outline"))
        assertEquals(numberAfterColor(outline), OUTLINE_STROKE)
        assertEquals(translucent(darkOutline), resources.getValue("car_outline_dark_theme"))
        assertEquals(numberAfterColor(darkOutline), CarParts.DARK_THEME_OUTLINE_STROKE)

        val layers = design.getJSONArray("ordemDasCamadas")
        val band = (0 until layers.length()).map(layers::getString).single { it.startsWith("faixa") }
        assertEquals(argb(percent(band), "000000"), resources.getValue("car_lower_band"))
    }
    @Test
    fun copiesEveryPaintColor() {
        val colors = design.getJSONObject("cores")
        assertEquals(colors.keys().asSequence().toSet(), colorKeys.values.toSet())
        CarColor.entries.forEach { color ->
            assertEquals(
                color.name,
                colors.getJSONObject(colorKeys.getValue(color)).getString("cor"),
                resources.getValue("car_paint_${color.name.lowercase()}")
            )
        }
    }

    @Test
    fun copiesTheGlassColors() {
        assertEquals(design.getString("vidroPadrao"), resources.getValue("car_glass"))
        assertEquals(design.getString("vidroDoCarroPreto"), resources.getValue("car_glass_on_black"))
    }

    private fun hexColors(key: String): List<String> =
        HEX.findAll(design.getString(key)).map { it.value.uppercase() }.toList()

    private fun percent(text: String): Int = Regex("""a (\d+)%""").find(text)!!.groupValues[1].toInt()

    private fun argb(percent: Int, rgb: String): String =
        "#%02X%s".format(Math.round(percent * 255 / 100.0), rgb.uppercase())

    private fun translucent(text: String): String =
        argb(percent(text), HEX.find(text)!!.value.removePrefix("#"))

    /** A largura do traço é o primeiro número depois da transparência. */
    private fun numberAfterColor(text: String): Float = numbers(text.substringAfter("%")).first()

    private fun numbers(text: String): List<Float> =
        Regex("""\d+(\.\d+)?""").findAll(text).map { it.value.toFloat() }.toList()

    private fun rectNumbers(text: String): List<Float> =
        listOf("y", "w", "h", "rx").map { name ->
            Regex("""\b$name=([\d.]+)""").find(text)!!.groupValues[1].toFloat()
        }

    private companion object {
        const val GROUND_TOLERANCE = 0.15f
        val HEX = Regex("#[0-9A-Fa-f]{6}")
    }
}
