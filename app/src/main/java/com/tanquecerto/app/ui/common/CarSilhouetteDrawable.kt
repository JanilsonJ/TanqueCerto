package com.tanquecerto.app.ui.common

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.PathParser
import androidx.core.graphics.withTranslation
import com.tanquecerto.app.domain.VehicleBody
import kotlin.math.min

/** Folga entre a roda e a lataria, para a roda se separar na silhueta de uma cor. */
private const val WHEEL_ARCH_GAP = 1.4f

/**
 * A carroceria em uma cor só, com as janelas vazadas, para escolher o formato. Usa os mesmos traços
 * do [CarDrawable], em 2:1.
 */
class CarSilhouetteDrawable(body: VehicleBody, @ColorInt color: Int) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val silhouette = silhouette(body.shape)
    private var scale = 0f
    private var offsetX = 0f
    private var offsetY = 0f

    private fun silhouette(shape: CarShape): Path {
        val path = PathParser.createPathFromPathData(shape.body)
        path.op(PathParser.createPathFromPathData(shape.windows), Path.Op.DIFFERENCE)
        val (_, _, y, radius) = shape.wheels
        val centers = listOf(shape.wheels.frontX, shape.wheels.rearX)
        centers.forEach { x -> path.op(circle(x, y, radius + WHEEL_ARCH_GAP), Path.Op.DIFFERENCE) }
        centers.forEach { x ->
            val wheel = circle(x, y, radius)
            wheel.op(circle(x, y, CarParts.HUB_RADIUS), Path.Op.DIFFERENCE)
            path.op(wheel, Path.Op.UNION)
        }
        return path
    }

    private fun circle(x: Float, y: Float, radius: Float) = Path().apply {
        addCircle(x, y, radius, Path.Direction.CW)
    }

    override fun onBoundsChange(bounds: Rect) {
        scale = min(bounds.width() / CAR_VIEWPORT_WIDTH, bounds.height() / CAR_VIEWPORT_HEIGHT)
        offsetX = bounds.left + (bounds.width() - CAR_VIEWPORT_WIDTH * scale) / 2
        offsetY = bounds.top + (bounds.height() - CAR_VIEWPORT_HEIGHT * scale) / 2
    }

    override fun draw(canvas: Canvas) {
        canvas.withTranslation(offsetX, offsetY) {
            scale(this@CarSilhouetteDrawable.scale, this@CarSilhouetteDrawable.scale)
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
