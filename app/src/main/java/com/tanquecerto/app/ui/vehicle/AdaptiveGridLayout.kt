package com.tanquecerto.app.ui.vehicle

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import androidx.core.view.children
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.LayoutFit

/**
 * Grade de opções iguais. Usa o maior número de colunas de [columnOptions] em que o filho mais largo
 * cabe inteiro; com fonte grande ou tela estreita, desce para o seguinte em vez de cortar.
 */
class AdaptiveGridLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    var columnOptions: List<Int> = listOf(1)

    private val gap = resources.getDimensionPixelSize(R.dimen.vehicle_grid_gap)
    private var columns = 1
    private var rowHeight = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val available = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val widest = children.maxOfOrNull {
            it.measure(unspecified, unspecified)
            maxOf(it.measuredWidth, it.minimumWidth)
        } ?: 0
        columns = columnOptions.firstOrNull { LayoutFit.fitsInColumns(available, List(it) { widest }, gap) }
            ?: columnOptions.last()
        val cell = MeasureSpec.makeMeasureSpec(LayoutFit.columnWidth(available, columns, gap), MeasureSpec.EXACTLY)
        children.forEach { it.measure(cell, unspecified) }
        rowHeight = children.maxOfOrNull { it.measuredHeight } ?: 0
        val exactHeight = MeasureSpec.makeMeasureSpec(rowHeight, MeasureSpec.EXACTLY)
        children.forEach { it.measure(cell, exactHeight) }
        val rows = (childCount + columns - 1) / columns
        val height = rows * rowHeight + gap * (rows - 1).coerceAtLeast(0) + paddingTop + paddingBottom
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        children.forEachIndexed { index, child ->
            val column = index % columns
            val position = if (rtl) columns - 1 - column else column
            val left = paddingLeft + position * (child.measuredWidth + gap)
            val top = paddingTop + index / columns * (rowHeight + gap)
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        }
    }
}
