// O ExifInterface do Android lê InputStream desde a API 24; a versão do androidx seria outra dependência.
@file:Suppress("ExifInterface")

package com.tanquecerto.app.ui.screenshot

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.tanquecerto.app.data.PhotoTurn
import com.tanquecerto.app.data.photoTurn
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Abre a imagem que veio da pessoa ou de outro app, e que portanto pode ser qualquer coisa: o tamanho
 * em memória e os bytes lidos têm limite. Nada é gravado. Tudo aqui fica fora da thread principal.
 */
internal class ScreenshotDecoder(private val open: (Uri) -> InputStream?) {

    /** A imagem em pé, ou `null` se não abrir. */
    fun decode(uri: Uri): Bitmap? = try {
        // Um "file:" apontaria para os arquivos do próprio app, com a permissão dele.
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) decodeUpright(uri) else null
    } catch (error: IOException) {
        Log.w(LOG_TAG, "Falha ao abrir o print", error)
        null
    } catch (error: RuntimeException) {
        // Falta de permissão ou qualquer erro do app que oferece a imagem, que o Android repassa para cá.
        Log.w(LOG_TAG, "O outro app não entregou o print", error)
        null
    } catch (error: OutOfMemoryError) {
        Log.w(LOG_TAG, "Print grande demais para a memória", error)
        null
    }

    private fun decodeUpright(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        reading(uri) { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = screenshotSampleSize(bounds.outWidth, bounds.outHeight) ?: return null
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = reading(uri) { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val orientation = reading(uri) {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        return turned(decoded, photoTurn(orientation ?: ExifInterface.ORIENTATION_NORMAL))
    }

    private fun <T> reading(uri: Uri, read: (InputStream) -> T): T? =
        open(uri)?.let { LimitedInputStream(it, MAX_BYTES) }?.use(read)

    private fun turned(source: Bitmap, turn: PhotoTurn): Bitmap {
        if (turn == PhotoTurn.NONE) return source
        val matrix = Matrix().apply {
            if (turn.mirrored) setScale(-1f, 1f)
            postRotate(turn.degrees.toFloat())
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            .also { source.recycle() }
    }

    private companion object {
        const val MAX_BYTES = 40L * 1024 * 1024
        const val LOG_TAG = "TanqueCerto"
    }
}

/** Menor lado em que o reconhecimento aceita trabalhar. */
private const val MIN_SIDE_PIXELS = 32

/** 48 MB na memória. Cabe inteiro o print de qualquer celular, inclusive com alguma rolagem. */
private const val MAX_PIXELS = 12_000_000L

/**
 * Potência de 2 que reduz a imagem até caber em [MAX_PIXELS], ou `null` se ela é pequena demais, antes
 * ou depois de reduzida. O limite é de área, e não de lado, para o print comprido não perder a nitidez.
 */
internal fun screenshotSampleSize(width: Int, height: Int): Int? {
    var sample = 1
    while ((width / sample).toLong() * (height / sample) > MAX_PIXELS) sample *= 2
    return sample.takeIf { minOf(width, height) / sample >= MIN_SIDE_PIXELS }
}

/** Falha depois de [limit] bytes: um app pode oferecer uma "imagem" que nunca termina. */
internal class LimitedInputStream(source: InputStream, private val limit: Long) : FilterInputStream(source) {
    private var count = 0L

    override fun read(): Int = super.read().also { if (it >= 0) consumed(1) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        super.read(buffer, offset, length).also { if (it > 0) consumed(it) }

    // Voltar ao começo e reler gastaria o limite duas vezes.
    override fun markSupported(): Boolean = false

    private fun consumed(bytes: Int) {
        count += bytes
        if (count > limit) throw IOException("Imagem com mais de $limit bytes")
    }
}
