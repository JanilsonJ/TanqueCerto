// O ExifInterface do Android lê InputStream desde a API 24; a versão do androidx seria outra dependência.
@file:Suppress("ExifInterface")

package com.tanquecerto.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Fotos dos carros, copiadas para dentro do app.
 *
 * A foto escolhida no cadastro fica em `pending/` até o carro ser salvo. Nenhum carro salvo aponta
 * para lá.
 */
class VehicleImages(
    filesDir: File,
    private val rename: (File, File) -> Boolean = File::renameTo,
    private val logFailure: (String) -> Unit = { Log.w(LOG_TAG, it) },
    private val openPhoto: (Uri) -> InputStream?
) {
    private val saved = File(filesDir, DIRECTORY)
    private val pending = File(saved, PENDING)

    /**
     * Copia a foto escolhida, já em pé e com no máximo [MAX_SIDE_PIXELS] no maior lado. Devolve o
     * caminho pendente, ou `null` se não deu. Fora da thread principal.
     */
    fun import(uri: Uri): String? {
        pending.mkdirs()
        val name = UUID.randomUUID().toString()
        val partial = File(pending, "$name.tmp")
        val destination = File(pending, "$name.jpg")
        val written = try {
            val bitmap = decodeUpright(uri)
            if (bitmap == null) {
                false
            } else {
                val compressed = FileOutputStream(partial).use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
                }
                bitmap.recycle()
                // Só o arquivo inteiro ganha o nome final: nunca fica foto pela metade.
                compressed && partial.renameTo(destination)
            }
        } catch (error: IOException) {
            Log.w(LOG_TAG, "Falha ao copiar a foto", error)
            false
        } catch (error: SecurityException) {
            Log.w(LOG_TAG, "Sem permissão para ler a foto", error)
            false
        } catch (error: OutOfMemoryError) {
            Log.w(LOG_TAG, "Foto grande demais para a memória", error)
            false
        }
        if (written) return destination.absolutePath
        delete(partial)
        return null
    }

    /**
     * Passa a foto pendente para as salvas, antes de gravar o carro. Um caminho que já é salvo volta
     * como está; `null` se não deu para mover.
     */
    fun keep(path: String): String? {
        if (!isPending(path)) return path
        val file = File(path)
        // O processo morreu depois de mover e antes de gravar o carro.
        val moved = File(saved, file.name)
        return if (!file.exists() && moved.exists()) moved.absolutePath else move(file, saved)
    }

    /** A foto escolhida e ainda não salva deixou de existir. */
    fun isLost(path: String): Boolean =
        isPending(path) && !File(path).exists() && !File(saved, File(path).name).exists()

    /** Desfaz [keep] quando a gravação do carro falha. */
    fun release(path: String): String? = move(File(path), pending)

    /** Apaga a foto só se ela ainda for pendente: a de um carro salvo quem apaga é a [VehicleStore]. */
    fun discard(path: String?) {
        if (path != null && isPending(path)) delete(File(path))
    }

    /**
     * Apaga o que sobrou de cadastros interrompidos e de versões que não apagavam a foto trocada.
     * Só pode rodar sem nenhum cadastro aberto.
     *
     * @param storedVehicles o texto gravado dos carros, com as linhas ilegíveis. Uma foto salva só é
     * apagada se o nome dela não aparecer em lugar nenhum dele; `null` (não deu para ler) não apaga
     * nenhuma.
     */
    fun sweep(storedVehicles: String?) {
        pending.listFiles()?.forEach(::delete)
        if (storedVehicles == null) return
        saved.listFiles()?.filter { it.isFile }?.forEach { photo ->
            // O caminho é gravado codificado; o nome cru cobre uma linha antiga sem codificação.
            val names = listOf(photo.name, URLEncoder.encode(photo.name, "UTF-8"))
            if (names.none { it in storedVehicles }) delete(photo)
        }
    }

    private fun isPending(path: String) = File(path).parentFile == pending

    private fun move(file: File, directory: File): String? {
        directory.mkdirs()
        val target = File(directory, file.name)
        if (rename(file, target)) return target.absolutePath
        logFailure("Não foi possível mover uma foto")
        return null
    }

    private fun delete(file: File) {
        if (!file.delete() && file.exists()) logFailure("Não foi possível apagar uma foto")
    }

    private fun decodeUpright(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openPhoto(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: Unit
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = photoSampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE_PIXELS)
        }
        val decoded = openPhoto(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val orientation = openPhoto(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        return onWhite(transformed(decoded, orientation))
    }

    private fun transformed(source: Bitmap, orientation: Int): Bitmap {
        val turn = photoTurn(orientation)
        val scale = min(1f, MAX_SIDE_PIXELS.toFloat() / max(source.width, source.height))
        if (scale == 1f && turn == PhotoTurn.NONE) return source
        val matrix = Matrix().apply {
            setScale(scale, scale)
            if (turn.mirrored) postScale(-1f, 1f)
            postRotate(turn.degrees.toFloat())
        }
        val result = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (result !== source) source.recycle()
        return result
    }

    /** O JPEG não tem transparência: sem isto, o fundo transparente vira preto. */
    private fun onWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val result = createBitmap(source.width, source.height)
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        source.recycle()
        return result
    }

    companion object {
        const val MAX_SIDE_PIXELS = 1280
        private const val DIRECTORY = "vehicle_images"
        private const val PENDING = "pending"
        private const val JPEG_QUALITY = 85
        private const val LOG_TAG = "TanqueCerto"

        fun from(context: Context): VehicleImages {
            val app = context.applicationContext
            return VehicleImages(app.filesDir) { app.contentResolver.openInputStream(it) }
        }
    }
}

/** Como virar a imagem guardada para ela ficar em pé: espelha na horizontal e depois gira. */
internal data class PhotoTurn(val degrees: Int, val mirrored: Boolean) {
    companion object {
        val NONE = PhotoTurn(0, false)
    }
}

internal fun photoTurn(exifOrientation: Int): PhotoTurn = when (exifOrientation) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> PhotoTurn(0, true)
    ExifInterface.ORIENTATION_ROTATE_180 -> PhotoTurn(180, false)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> PhotoTurn(180, true)
    ExifInterface.ORIENTATION_TRANSPOSE -> PhotoTurn(270, true)
    ExifInterface.ORIENTATION_ROTATE_90 -> PhotoTurn(90, false)
    ExifInterface.ORIENTATION_TRANSVERSE -> PhotoTurn(90, true)
    ExifInterface.ORIENTATION_ROTATE_270 -> PhotoTurn(270, false)
    else -> PhotoTurn.NONE
}

/** Maior potência de 2 que reduz a foto sem o maior lado ficar menor que [maxSide]. */
internal fun photoSampleSize(width: Int, height: Int, maxSide: Int): Int {
    var sample = 1
    while (max(width, height) / (sample * 2) >= maxSide) sample *= 2
    return sample
}
