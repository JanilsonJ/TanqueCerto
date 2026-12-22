package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import kotlin.math.roundToInt

private const val OPAQUE = 255

/**
 * O veículo na rua, para o cartão grande da Garagem e a prévia do cadastro. Ocupa todos os limites,
 * sem tamanho próprio: a altura e os cantos arredondados são da view que o usa.
 */
class VehicleSceneDrawable private constructor(
    private val backdrop: Drawable,
    private val vehicle: Drawable
) : Drawable() {

    constructor(context: Context, body: VehicleBody, color: CarColor) : this(
        requireNotNull(AppCompatResources.getDrawable(context, R.drawable.ds_car_scene)).mutate(),
        VehicleDrawable(context, body, color)
    )

    private var layerAlpha = OPAQUE
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        val frame = vehicleSceneFrame(bounds.width().toFloat(), bounds.height().toFloat())
        val left = bounds.left + frame.left
        val top = bounds.top + frame.top
        fun Drawable.place(x: Float, y: Float, width: Float, height: Float) = setBounds(
            (left + x * frame.scale).roundToInt(),
            (top + y * frame.scale).roundToInt(),
            (left + (x + width) * frame.scale).roundToInt(),
            (top + (y + height) * frame.scale).roundToInt()
        )
        backdrop.place(-SCENE_BACKDROP_MARGIN, 0f, SCENE_BACKDROP_WIDTH, SCENE_BACKDROP_HEIGHT)
        vehicle.place(
            SCENE_VEHICLE_X, SCENE_VEHICLE_Y,
            VEHICLE_VIEWPORT_WIDTH * SCENE_VEHICLE_SCALE, VEHICLE_VIEWPORT_HEIGHT * SCENE_VEHICLE_SCALE
        )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty || layerAlpha == 0) return
        val checkpoint = if (layerAlpha < OPAQUE) {
            canvas.saveLayerAlpha(
                bounds.left.toFloat(), bounds.top.toFloat(),
                bounds.right.toFloat(), bounds.bottom.toFloat(),
                layerAlpha
            )
        } else {
            canvas.save()
        }
        canvas.clipRect(bounds)
        backdrop.draw(canvas)
        vehicle.draw(canvas)
        canvas.restoreToCount(checkpoint)
    }

    override fun setAlpha(alpha: Int) {
        if (layerAlpha == alpha) return
        layerAlpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = layerAlpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        filter = colorFilter
        backdrop.colorFilter = colorFilter
        vehicle.colorFilter = colorFilter
        invalidateSelf()
    }

    override fun getColorFilter(): ColorFilter? = filter

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
