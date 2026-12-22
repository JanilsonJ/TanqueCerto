package com.tanquecerto.app.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.TransitionDrawable
import android.util.AttributeSet
import android.util.Log
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.graphics.drawable.toDrawable
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.CarDrawable
import java.util.concurrent.Executors

/**
 * Miniatura do carro: a foto, decodificada fora da thread principal no tamanho em que aparece, ou o
 * desenho. É decorativa (o nome do carro fica ao lado). Precisa de largura e altura fixas no layout.
 */
class CarThumbnailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    /** Foto pedida por último; um resultado de outra é descartado. */
    private var photoPath: String? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        clipToOutline = true
    }

    fun show(vehicle: Vehicle) {
        val path = vehicle.photoPath
        if (path == null) {
            photoPath = null
            drawCar(vehicle)
            return
        }
        if (path == photoPath) return
        photoPath = path
        setBackgroundResource(R.drawable.home_photo_block)
        scaleType = ScaleType.CENTER_CROP
        setImageDrawable(null)
        val width = layoutParams.width
        val height = layoutParams.height
        decoder.execute {
            val bitmap = decode(path, width, height)
            post {
                if (photoPath != path) return@post
                // Foto que não abre: usa o desenho.
                if (bitmap == null) drawCar(vehicle) else fadeIn(bitmap)
            }
        }
    }

    private fun drawCar(vehicle: Vehicle) {
        background = null
        scaleType = ScaleType.FIT_CENTER
        setImageDrawable(CarDrawable(context, vehicle.body, vehicle.color))
    }

    private fun fadeIn(bitmap: Bitmap) {
        val fade = TransitionDrawable(arrayOf(Color.TRANSPARENT.toDrawable(), bitmap.toDrawable(resources)))
        setImageDrawable(fade)
        fade.startTransition(FADE_MS)
    }

    private fun decode(path: String, width: Int, height: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, width, height)
        }
        BitmapFactory.decodeFile(path, options)
    } catch (error: OutOfMemoryError) {
        Log.w(LOG_TAG, "Foto grande demais para a memória", error)
        null
    }

    private companion object {
        const val FADE_MS = 150
        const val LOG_TAG = "TanqueCerto"

        /** Do processo, como o do catálogo: uma thread basta para miniaturas. */
        val decoder = Executors.newSingleThreadExecutor()
    }
}

/** Maior potência de 2 que reduz a imagem sem ficar menor que o tamanho em que aparece. */
internal fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    if (targetWidth <= 0 || targetHeight <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) sample *= 2
    return sample
}
