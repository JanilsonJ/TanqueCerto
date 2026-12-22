package com.tanquecerto.app.ui.common

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.withTranslation
import com.tanquecerto.app.domain.VehicleBody
import kotlin.math.min

/** Folga entre a roda e a lataria, para a roda se separar na silhueta de uma cor. */
private const val WHEEL_ARCH_GAP = 1.4f

/**
 * O veículo em uma cor só, com as janelas vazadas, para escolher o formato. Usa os mesmos traços
 * do [VehicleDrawable], em 2:1.
 */
class VehicleSilhouetteDrawable(body: VehicleBody, @ColorInt color: Int) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val silhouette = silhouette(body.shape)
    private var scale = 0f
    private var offsetX = 0f
    private var offsetY = 0f

    private fun silhouette(shape: VehicleShape): Path {
        val whole = Path()
        shape.layers.forEach { layer ->
            when (layer.part) {
                VehiclePart.PAINTWORK, VehiclePart.FRAME, VehiclePart.METAL, VehiclePart.SEAT, VehiclePart.RIM ->
                    whole.op(layer.toFilledPath(), Path.Op.UNION)
                VehiclePart.TIRE -> {
                    val tire = layer.toFilledPath()
                    whole.op(tire.grown(WHEEL_ARCH_GAP), Path.Op.DIFFERENCE)
                    whole.op(tire, Path.Op.UNION)
                }
                VehiclePart.GLASS, VehiclePart.HUB -> whole.op(layer.toFilledPath(), Path.Op.DIFFERENCE)
                // Detalhes de cor: em uma cor só, sujariam o formato.
                VehiclePart.LOWER_BAND, VehiclePart.CREASE, VehiclePart.HEADLIGHT, VehiclePart.TAIL_LIGHT -> Unit
            }
        }
        return whole
    }

    override fun onBoundsChange(bounds: Rect) {
        scale = min(bounds.width() / VEHICLE_VIEWPORT_WIDTH, bounds.height() / VEHICLE_VIEWPORT_HEIGHT)
        offsetX = bounds.left + (bounds.width() - VEHICLE_VIEWPORT_WIDTH * scale) / 2
        offsetY = bounds.top + (bounds.height() - VEHICLE_VIEWPORT_HEIGHT * scale) / 2
    }

    override fun draw(canvas: Canvas) {
        canvas.withTranslation(offsetX, offsetY) {
            scale(this@VehicleSilhouetteDrawable.scale, this@VehicleSilhouetteDrawable.scale)
            drawPath(silhouette, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
