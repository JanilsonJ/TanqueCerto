package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.fuelColor

/**
 * O gasto do mês em uma barra dividida por combustível. Decorativa: quem usa mostra os valores em
 * texto, ao lado da letra de cada um.
 */
class FuelSplitView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Do primeiro pedaço ao último. */
    var shares: List<FuelShare> = emptyList()
        set(value) {
            if (value == field) return
            field = value
            invalidate()
        }

    private val gap = resources.getDimension(R.dimen.expenses_split_gap)
    private val minimum = resources.getDimension(R.dimen.expenses_split_min_width)
    private val innerRadius = resources.getDimension(R.dimen.expenses_split_inner_radius)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.getDimension(R.dimen.expenses_split_outline)
        color = ContextCompat.getColor(context, R.color.expenses_split_outline)
    }
    private val path = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        // O contorno é centrado no traço: recuado, para não sair do pedaço.
        val inset = outline.strokeWidth / 2
        var left = 0f
        splitWidths(shares.map { it.netCents }, width.toFloat(), gap, minimum).forEachIndexed { index, segment ->
            // A mesma cor da letra, que vem na linha do combustível.
            fill.color = ContextCompat.getColor(context, shares[index].fuel.fuelColor)
            canvas.drawPath(segmentPath(index, left, left + segment, inset = 0f), fill)
            canvas.drawPath(segmentPath(index, left, left + segment, inset), outline)
            left += segment + gap
        }
    }

    /** As pontas da barra são redondas; os cantos de dentro, quase retos. */
    private fun segmentPath(index: Int, left: Float, right: Float, inset: Float): Path {
        val outerRadius = height / 2f
        val start = (if (index == 0) outerRadius else innerRadius) - inset
        val end = (if (index == shares.lastIndex) outerRadius else innerRadius) - inset
        path.rewind()
        path.addRoundRect(
            left + inset, inset, right - inset, height - inset,
            floatArrayOf(start, start, end, end, end, end, start, start),
            Path.Direction.CW
        )
        return path
    }
}
