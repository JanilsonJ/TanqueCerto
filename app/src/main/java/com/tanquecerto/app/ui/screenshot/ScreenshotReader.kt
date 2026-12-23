package com.tanquecerto.app.ui.screenshot

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.ScreenshotParser
import com.tanquecerto.app.domain.reading.ScreenBox
import com.tanquecerto.app.domain.reading.ScreenText
import java.util.concurrent.ExecutionException

/** Reconhece o texto de um print no próprio aparelho, com o modelo que vem no app, e tira dele os preços. */
internal object ScreenshotReader {
    private const val LOG_TAG = "TanqueCerto"

    private var initialized = false

    /** Espera o reconhecimento: fora da thread principal. `null` se ele falhar. */
    fun read(context: Context, image: Bitmap): ScreenReading? = try {
        initialize(context)
        val text = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
            Tasks.await(recognizer.process(InputImage.fromBitmap(image, 0)))
        }
        ScreenshotParser.parse(
            text.textBlocks.flatMap { it.lines }.map { line ->
                ScreenText(line.text, line.boundingBox?.let { ScreenBox(it.left, it.top, it.right, it.bottom) })
            }
        )
    } catch (error: ExecutionException) {
        failed(error)
    } catch (error: RuntimeException) {
        // Erro do próprio ML Kit ao iniciar ou ao receber a imagem.
        failed(error)
    } catch (error: OutOfMemoryError) {
        failed(error)
    }

    private fun failed(error: Throwable): ScreenReading? {
        Log.w(LOG_TAG, "Falha ao reconhecer o print", error)
        return null
    }

    /** O manifesto tira a inicialização automática; a segunda chamada no mesmo processo seria um erro. */
    @Synchronized
    private fun initialize(context: Context) {
        if (initialized) return
        MlKit.initialize(context)
        initialized = true
    }
}
