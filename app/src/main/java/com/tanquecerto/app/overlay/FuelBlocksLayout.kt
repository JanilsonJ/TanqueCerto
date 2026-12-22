package com.tanquecerto.app.overlay

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.LayoutFit

/**
 * Os combustíveis lado a lado em colunas iguais. Se algum não couber na sua coluna, cada um passa a
 * ocupar uma linha. A escolha é por medição.
 */
class FuelBlocksLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.widget_gap)
    private var asRows = false

    private val blocks: List<FuelBlockView> get() = children.filterIsInstance<FuelBlockView>().toList()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val shown = blocks
        val width = MeasureSpec.getSize(widthMeasureSpec)
        asRows = !LayoutFit.fitsInColumns(width, shown.map { it.columnWidth() }, gap)
        val blockWidth = if (asRows) width else LayoutFit.columnWidth(width, shown.size, gap)
        val exactWidth = MeasureSpec.makeMeasureSpec(blockWidth, MeasureSpec.EXACTLY)
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        shown.forEach {
            it.asRow = asRows
            it.measure(exactWidth, free)
        }
        val height = if (asRows) {
            shown.sumOf { it.measuredHeight } + gap * (shown.size - 1).coerceAtLeast(0)
        } else {
            val tallest = shown.maxOfOrNull { it.measuredHeight } ?: 0
            val exactHeight = MeasureSpec.makeMeasureSpec(tallest, MeasureSpec.EXACTLY)
            shown.forEach { it.measure(exactWidth, exactHeight) }
            tallest
        }
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var left = 0
        var top = 0
        val ordered: List<View> =
            if (!asRows && layoutDirection == LAYOUT_DIRECTION_RTL) blocks.asReversed() else blocks
        ordered.forEach {
            it.layout(left, top, left + it.measuredWidth, top + it.measuredHeight)
            if (asRows) top += it.measuredHeight + gap else left += it.measuredWidth + gap
        }
    }
}
