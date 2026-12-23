package com.tanquecerto.app.ui.common

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** A cena escurece à noite e o carro não: o contorno claro precisa separar os escuros do fundo. */
class VehicleSceneNightTest {
    private val day = colors("values")
    private val night = colors("values-night")

    @Test
    fun onlyTheSceneChangesAtNight() {
        assertEquals(day.keys.filter { it.startsWith("car_scene_") }.toSet(), night.keys)
    }

    @Test
    fun theOutlineStandsOutFromTheNightSceneAndFromTheDarkPaints() {
        val outline = day.getValue("car_outline_dark_theme")
        listOf("car_scene_sky", "car_scene_road").map(night::getValue).forEach { behind ->
            val seen = over(outline, behind)
            listOf(behind, day.getValue("car_paint_black"), day.getValue("car_paint_green")).forEach {
                val contrast = contrast(seen, rgb(it))
                assertTrue("$it: $contrast", contrast >= MIN_CONTRAST)
            }
        }
    }

    private fun colors(folder: String): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/colors_car.xml"))
            .getElementsByTagName("color")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent }
    }

    private fun rgb(color: String): List<Int> =
        color.takeLast(6).chunked(2).map { it.toInt(16) }

    /** [color] com transparência (#AARRGGBB) sobre um fundo opaco. */
    private fun over(color: String, behind: String): List<Int> {
        val alpha = color.substring(1, 3).toInt(16) / 255.0
        return rgb(color).zip(rgb(behind)) { top, bottom -> Math.round(top * alpha + bottom * (1 - alpha)).toInt() }
    }

    /** Razão de contraste do WCAG. */
    private fun contrast(first: List<Int>, second: List<Int>): Double {
        val (light, dark) = listOf(luminance(first), luminance(second)).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(rgb: List<Int>): Double {
        val (r, g, b) = rgb.map {
            val value = it / 255.0
            if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private companion object {
        /** O mínimo do WCAG para desenho. */
        const val MIN_CONTRAST = 3.0
    }
}
