package com.tanquecerto.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/** Fotos dos carros, copiadas para dentro do app. */
class VehicleImages(private val context: Context) {
    /** Copia a foto escolhida e devolve o caminho; `null` se não deu. Fora da thread principal. */
    fun import(uri: Uri): String? {
        val directory = File(context.filesDir, DIRECTORY).apply { mkdirs() }
        val destination = File(directory, "${UUID.randomUUID()}.jpg")
        val saved = try {
            val bitmap = context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            if (bitmap == null) {
                false
            } else {
                val written = FileOutputStream(destination).use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
                }
                bitmap.recycle()
                written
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
        if (saved) return destination.absolutePath
        delete(destination.absolutePath)
        return null
    }

    fun delete(path: String) {
        val file = File(path)
        if (!file.delete() && file.exists()) Log.w(LOG_TAG, "Não foi possível apagar uma foto")
    }

    private companion object {
        const val DIRECTORY = "vehicle_images"
        const val JPEG_QUALITY = 90
        const val LOG_TAG = "TanqueCerto"
    }
}
