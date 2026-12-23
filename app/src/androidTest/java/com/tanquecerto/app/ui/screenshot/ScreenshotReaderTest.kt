package com.tanquecerto.app.ui.screenshot

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import java.io.File
import java.io.InputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * O caminho inteiro de um print no aparelho: abrir, reconhecer e tirar os preços. As imagens são
 * desenhadas aqui, com postos e valores inventados.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotReaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "print_de_teste.png")

    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun listWithThePriceBesideTheName() {
        val image = drawn {
            text("Posto do Lago", 60f, 300f, 60f)
            text("Etanol", 60f, 480f)
            text("R$ 4,09", 760f, 480f)
            text("Gasolina comum", 60f, 620f)
            text("R$ 5,99", 760f, 620f)
            text("Gasolina aditivada", 60f, 760f)
            text("R$ 6,29", 760f, 760f)
        }

        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(4090), Fuel.REGULAR to listOf(5990), Fuel.PREMIUM to listOf(6290)),
            pricesOf(image)
        )
    }

    @Test
    fun columnsWithTheNameAboveThePrice() {
        val image = drawn {
            text("Escolha o combustível", 200f, 300f)
            text("Etanol", 80f, 500f, 40f)
            text("R$ 3,999", 80f, 570f)
            text("Gasolina", 420f, 500f, 40f)
            text("R$ 5,899", 420f, 570f)
            text("Diesel S10", 780f, 500f, 40f)
            text("R$ 6,199", 780f, 570f)
        }

        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(3999), Fuel.REGULAR to listOf(5899), Fuel.DIESEL_S10 to listOf(6199)),
            pricesOf(image)
        )
    }

    @Test
    fun darkThemeWithTheUnitAfterThePrice() {
        val image = drawn(background = Color.rgb(12, 20, 22), ink = Color.WHITE) {
            text("Etanol", 60f, 480f)
            text("R$ 4,19/L", 700f, 480f)
            text("Gasolina", 60f, 620f)
            text("R$ 6,09/L", 700f, 620f)
        }

        assertEquals(mapOf(Fuel.ETHANOL to listOf(4190), Fuel.REGULAR to listOf(6090)), pricesOf(image))
    }

    @Test
    fun severalStationsKeepEveryPriceForThePersonToChoose() {
        val image = drawn {
            text("Posto do Lago", 60f, 300f, 60f)
            text("Etanol", 60f, 420f)
            text("R$ 4,09", 760f, 420f)
            text("Gasolina", 60f, 540f)
            text("R$ 5,99", 760f, 540f)
            text("Posto da Serra", 60f, 860f, 60f)
            text("Etanol", 60f, 980f)
            text("R$ 4,25", 760f, 980f)
            text("Gasolina", 60f, 1100f)
            text("R$ 6,15", 760f, 1100f)
        }

        assertEquals(
            mapOf(Fuel.ETHANOL to listOf(4090, 4250), Fuel.REGULAR to listOf(5990, 6150)),
            pricesOf(image)
        )
    }

    @Test
    fun imageWithoutPricesGivesNothing() {
        assertEquals(emptyMap<Fuel, List<Int>>(), pricesOf(drawn { text("Bom dia", 60f, 480f) }))
        assertEquals(emptyMap<Fuel, List<Int>>(), pricesOf(drawn { }))
    }

    @Test
    fun hugeImageIsOpenedReduced() {
        val image = createBitmap(4000, 6000)
        val decoded = requireNotNull(decoderOf(image).decode(contentUri))

        assertEquals(2000 to 3000, decoded.width to decoded.height)
    }

    @Test
    fun whatIsNotAnImageIsRefused() {
        file.writeText("isto não é uma imagem")

        assertNull(ScreenshotDecoder { file.inputStream() }.decode(contentUri))
        assertNull(ScreenshotDecoder { EndlessStream() }.decode(contentUri))
    }

    @Test
    fun filesOfTheAppAreNotOpened() {
        decoderOf(createBitmap(100, 100))

        assertNull(ScreenshotDecoder { file.inputStream() }.decode(Uri.fromFile(file)))
    }

    /** A promessa do app, conferida no que foi instalado, e não só no manifesto montado. */
    @Test
    fun installedAppHasNoNetworkPermission() {
        assertNotNull(ScreenshotReader.read(context, drawn { }))
        listOf(Manifest.permission.INTERNET, Manifest.permission.ACCESS_NETWORK_STATE).forEach {
            assertTrue(it, context.checkSelfPermission(it) == PackageManager.PERMISSION_DENIED)
        }
    }

    private val contentUri: Uri = Uri.parse("content://teste/print")

    private fun decoderOf(image: Bitmap): ScreenshotDecoder {
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return ScreenshotDecoder { file.inputStream() }
    }

    private fun pricesOf(image: Bitmap): Map<Fuel, List<Int>>? =
        ScreenshotReader.read(context, image)?.quotes?.mapValues { (_, quotes) ->
            quotes.map(PriceQuote::lowest).map(PricePerLiter::thousandths)
        }

    private class Drawing(private val canvas: Canvas, private val ink: Int) {
        fun text(text: String, x: Float, y: Float, size: Float = 52f) {
            canvas.drawText(text, x, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = size })
        }
    }

    private fun drawn(background: Int = Color.WHITE, ink: Int = Color.BLACK, draw: Drawing.() -> Unit): Bitmap {
        val image = createBitmap(1080, 2400)
        val canvas = Canvas(image).apply { drawColor(background) }
        Drawing(canvas, ink).draw()
        return image
    }

    private class EndlessStream : InputStream() {
        override fun read(): Int = 0
    }
}
