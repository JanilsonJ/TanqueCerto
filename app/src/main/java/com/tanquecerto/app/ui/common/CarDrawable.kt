package com.tanquecerto.app.ui.common

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.graphics.PathParser
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import kotlin.math.min
import kotlin.math.roundToInt

private const val OPAQUE = 255

/**
 * Desenho lateral do veículo, em 2:1, centralizado nos limites sem distorcer.
 *
 * As cores e o contorno do tema escuro são lidos do [context] na criação: depois de uma troca de
 * tema, criar outro.
 */
class CarDrawable private constructor(private val state: State) : Drawable() {

    constructor(context: Context, body: VehicleBody, color: CarColor) :
        this(State.from(context, body, color))

    private val lightOutline = state.lightOutlineColor?.let {
        strokePaint(it, CarParts.DARK_THEME_OUTLINE_STROKE)
    }
    private val paintwork = fillPaint(state.colors.paintwork)
    private val outline = strokePaint(state.colors.outline, CarParts.OUTLINE_STROKE)
    private val lowerBand = fillPaint(state.colors.lowerBand)
    private val glass = fillPaint(state.colors.glass)
    private val door = strokePaint(state.colors.door, CarParts.DOOR_STROKE).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val headlight = fillPaint(state.colors.headlight)
    private val tailLight = fillPaint(state.colors.tailLight)
    private val tire = fillPaint(state.colors.tire)
    private val hub = fillPaint(state.colors.hub)
    private val paints = listOfNotNull(
        lightOutline, paintwork, outline, lowerBand, glass, door, headlight, tailLight, tire, hub
    )

    private var scale = 0f
    private var offsetX = 0f
    private var offsetY = 0f
    private var layerAlpha = OPAQUE
    private var filter: ColorFilter? = null

    override fun onBoundsChange(bounds: Rect) {
        scale = min(bounds.width() / CAR_VIEWPORT_WIDTH, bounds.height() / CAR_VIEWPORT_HEIGHT)
        offsetX = bounds.left + (bounds.width() - CAR_VIEWPORT_WIDTH * scale) / 2
        offsetY = bounds.top + (bounds.height() - CAR_VIEWPORT_HEIGHT * scale) / 2
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty || layerAlpha == 0) return
        // A transparência vale para o desenho pronto: aplicada peça a peça, a roda deixaria ver a lataria.
        val checkpoint = if (layerAlpha < OPAQUE) {
            canvas.saveLayerAlpha(
                bounds.left.toFloat(), bounds.top.toFloat(),
                bounds.right.toFloat(), bounds.bottom.toFloat(),
                layerAlpha
            )
        } else {
            canvas.save()
        }
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        lightOutline?.let { canvas.drawPath(state.body, it) }
        canvas.drawPath(state.body, paintwork)
        canvas.drawPath(state.body, outline)
        canvas.drawPath(state.lowerBand, lowerBand)
        canvas.drawPath(state.windows, glass)
        canvas.drawPath(state.door, door)
        drawLight(
            canvas, state.shape.headlightX, state.shape.headlightY,
            CarParts.HEADLIGHT_WIDTH, CarParts.HEADLIGHT_HEIGHT, headlight
        )
        drawLight(
            canvas, state.shape.tailLightX, state.shape.tailLightY,
            CarParts.TAIL_LIGHT_WIDTH, CarParts.TAIL_LIGHT_HEIGHT, tailLight
        )
        val wheels = state.shape.wheels
        drawWheel(canvas, wheels.frontX, wheels)
        drawWheel(canvas, wheels.rearX, wheels)

        canvas.restoreToCount(checkpoint)
    }

    private fun drawLight(canvas: Canvas, x: Float, y: Float, width: Float, height: Float, paint: Paint) {
        canvas.drawRoundRect(
            x, y, x + width, y + height, CarParts.LIGHT_RADIUS, CarParts.LIGHT_RADIUS, paint
        )
    }

    private fun drawWheel(canvas: Canvas, x: Float, wheels: Wheels) {
        canvas.drawCircle(x, wheels.y, wheels.radius, tire)
        canvas.drawCircle(x, wheels.y, CarParts.HUB_RADIUS, hub)
    }

    override fun getIntrinsicWidth(): Int = (CAR_VIEWPORT_WIDTH * state.density).roundToInt()

    override fun getIntrinsicHeight(): Int = (CAR_VIEWPORT_HEIGHT * state.density).roundToInt()

    override fun setAlpha(alpha: Int) {
        if (layerAlpha == alpha) return
        layerAlpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = layerAlpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        filter = colorFilter
        paints.forEach { it.colorFilter = colorFilter }
        invalidateSelf()
    }

    override fun getColorFilter(): ColorFilter? = filter

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getConstantState(): ConstantState = state

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }

    private class Colors(
        val paintwork: Int,
        val outline: Int,
        val lowerBand: Int,
        val glass: Int,
        val door: Int,
        val headlight: Int,
        val tailLight: Int,
        val tire: Int,
        val hub: Int
    )

    /** Imutável e compartilhado: transparência e filtro pertencem a cada instância. */
    private class State(
        val shape: CarShape,
        val colors: Colors,
        val lightOutlineColor: Int?,
        val density: Float
    ) : ConstantState() {
        val body = parse(shape.body)
        val windows = parse(shape.windows)
        val lowerBand = parse(shape.lowerBand)
        val door = parse(shape.door)

        override fun newDrawable(): Drawable = CarDrawable(this)

        override fun getChangingConfigurations(): Int = 0

        private fun parse(data: String): Path = PathParser.createPathFromPathData(data)

        companion object {
            fun from(context: Context, body: VehicleBody, color: CarColor): State {
                fun load(@ColorRes id: Int) = context.getColor(id)

                val night = context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                val colors = Colors(
                    paintwork = load(color.paintworkRes),
                    outline = load(R.color.car_outline),
                    lowerBand = load(R.color.car_lower_band),
                    // O vidro escuro some na lataria preta.
                    glass = load(
                        if (color == CarColor.BLACK) R.color.car_glass_on_black else R.color.car_glass
                    ),
                    door = load(R.color.car_door),
                    headlight = load(R.color.car_headlight),
                    tailLight = load(R.color.car_tail_light),
                    tire = load(R.color.car_tire),
                    hub = load(R.color.car_hub)
                )
                return State(
                    shape = body.shape,
                    colors = colors,
                    lightOutlineColor = if (night) load(R.color.car_outline_dark_theme) else null,
                    density = context.resources.displayMetrics.density
                )
            }
        }
    }
}

@get:ColorRes
internal val CarColor.paintworkRes: Int
    get() = when (this) {
        CarColor.WHITE -> R.color.car_paint_white
        CarColor.SILVER -> R.color.car_paint_silver
        CarColor.GRAY -> R.color.car_paint_gray
        CarColor.BLACK -> R.color.car_paint_black
        CarColor.RED -> R.color.car_paint_red
        CarColor.BLUE -> R.color.car_paint_blue
        CarColor.GREEN -> R.color.car_paint_green
        CarColor.BROWN -> R.color.car_paint_brown
    }

/**
 * Descrição para o leitor de tela, como "Desenho de hatch vermelho". Em miniatura ao lado do nome do
 * carro o desenho é decorativo: não usar, e marcar a view com `importantForAccessibility="no"`.
 */
fun carDescription(context: Context, body: VehicleBody, color: CarColor): String =
    context.getString(
        R.string.car_description,
        context.getString(body.nameRes),
        context.getString(color.nameRes(body))
    )

@get:StringRes
internal val VehicleBody.nameRes: Int
    get() = when (this) {
        VehicleBody.HATCH -> R.string.car_body_hatch
        VehicleBody.SEDAN -> R.string.car_body_sedan
        VehicleBody.SUV -> R.string.car_body_suv
        VehicleBody.PICKUP -> R.string.car_body_pickup
        VehicleBody.WAGON -> R.string.car_body_wagon
        VehicleBody.MINIVAN -> R.string.car_body_minivan
        VehicleBody.STREET -> R.string.car_body_street
        VehicleBody.SCOOTER -> R.string.car_body_scooter
        VehicleBody.TRAIL -> R.string.car_body_trail
    }

/** A cor concorda com o gênero da carroceria: "picape vermelha", "hatch vermelho". */
@StringRes
internal fun CarColor.nameRes(body: VehicleBody): Int {
    val feminine = when (body) {
        VehicleBody.PICKUP, VehicleBody.WAGON, VehicleBody.MINIVAN,
        VehicleBody.STREET, VehicleBody.SCOOTER, VehicleBody.TRAIL -> true
        VehicleBody.HATCH, VehicleBody.SEDAN, VehicleBody.SUV -> false
    }
    return when (this) {
        CarColor.WHITE -> if (feminine) R.string.car_color_white_feminine else R.string.car_color_white
        CarColor.SILVER -> R.string.car_color_silver
        CarColor.GRAY -> R.string.car_color_gray
        CarColor.BLACK -> if (feminine) R.string.car_color_black_feminine else R.string.car_color_black
        CarColor.RED -> if (feminine) R.string.car_color_red_feminine else R.string.car_color_red
        CarColor.BLUE -> R.string.car_color_blue
        CarColor.GREEN -> R.string.car_color_green
        CarColor.BROWN -> R.string.car_color_brown
    }
}
