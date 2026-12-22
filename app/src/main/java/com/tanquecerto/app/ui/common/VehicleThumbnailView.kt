package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.TransitionDrawable
import android.util.AttributeSet
import android.util.Log
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.graphics.drawable.toDrawable
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Vehicle
import java.util.concurrent.Executors
import kotlin.math.min

/**
 * Miniatura do veículo: a foto, decodificada fora da thread principal no tamanho em que aparece, ou o
 * desenho. É decorativa (o nome dele fica ao lado) e precisa de largura e altura fixas no layout.
 * Com [isCover] é a imagem do cartão grande.
 */
class VehicleThumbnailView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    /** Foto pedida por último; um resultado de outra é descartado. */
    private var photoPath: String? = null

    /** A foto pedida não abriu: o desenho no lugar dela acompanha o veículo. */
    private var unreadable = false
    private var shownVehicle: Vehicle? = null

    /**
     * Imagem grande do cartão: o desenho vira a cena na rua, a largura pode ser `match_parent` e o
     * leitor de tela a descreve. Definir antes do primeiro [show]; quem recorta os cantos é o cartão.
     */
    var isCover = false
        set(value) {
            field = value
            clipToOutline = !value
            importantForAccessibility =
                if (value) IMPORTANT_FOR_ACCESSIBILITY_YES else IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        clipToOutline = true
    }

    fun show(vehicle: Vehicle) {
        shownVehicle = vehicle
        val path = vehicle.photoPath
        if (path == null) {
            photoPath = null
            drawVehicle(vehicle)
            return
        }
        if (path == photoPath) {
            if (unreadable) drawVehicle(vehicle)
            return
        }
        photoPath = path
        unreadable = false
        if (isCover) {
            setBackgroundColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceVariant))
            contentDescription = context.getString(R.string.car_photo_description)
        } else {
            setBackgroundResource(R.drawable.home_photo_block)
        }
        scaleType = ScaleType.CENTER_CROP
        setImageDrawable(null)
        // Sem largura fixa, a maior que o cartão pode ter.
        val width = layoutParams.width.takeIf { it > 0 } ?: min(
            resources.displayMetrics.widthPixels,
            resources.getDimensionPixelSize(R.dimen.content_max_width)
        )
        val height = layoutParams.height
        decoder.execute {
            val bitmap = decodeSampled(path, width, height)
            post {
                if (photoPath != path) return@post
                // Foto que não abre: usa o desenho.
                unreadable = bitmap == null
                if (bitmap == null) drawVehicle(requireNotNull(shownVehicle)) else fadeIn(bitmap)
            }
        }
    }

    private fun drawVehicle(vehicle: Vehicle) {
        background = null
        if (isCover) {
            scaleType = ScaleType.FIT_XY
            setImageDrawable(VehicleSceneDrawable(context, vehicle.body, vehicle.color))
            contentDescription = vehicleDescription(context, vehicle.body, vehicle.color)
        } else {
            scaleType = ScaleType.FIT_CENTER
            setImageDrawable(VehicleDrawable(context, vehicle.body, vehicle.color))
        }
    }

    private fun fadeIn(bitmap: Bitmap) {
        val fade = TransitionDrawable(arrayOf(Color.TRANSPARENT.toDrawable(), bitmap.toDrawable(resources)))
        setImageDrawable(fade)
        fade.startTransition(FADE_MS)
    }

    private companion object {
        const val FADE_MS = 150

        /** Do processo, como o do catálogo: uma thread basta para miniaturas. */
        val decoder = Executors.newSingleThreadExecutor()
    }
}

/**
 * A foto reduzida para perto do tamanho em que aparece; `null` se o arquivo não abrir. Fora da thread
 * principal.
 */
internal fun decodeSampled(path: String, width: Int, height: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, width, height)
    }
    BitmapFactory.decodeFile(path, options)
} catch (error: OutOfMemoryError) {
    Log.w("TanqueCerto", "Foto grande demais para a memória", error)
    null
}

/** Maior potência de 2 que reduz a imagem sem ficar menor que o tamanho em que aparece. */
internal fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    if (targetWidth <= 0 || targetHeight <= 0) return 1
    var sample = 1
    while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) sample *= 2
    return sample
}
