package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.children
import com.tanquecerto.app.R

/** As linhas da divisão por combustível, com as colunas acertadas entre elas. Os filhos são [FuelShareRowLayout]. */
class FuelSharesLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.block_spacing)
    private val minGap = resources.getDimensionPixelSize(R.dimen.expenses_share_gap_min)

    init {
        orientation = VERTICAL
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val rows = children.filterIsInstance<FuelShareRowLayout>().toList()
        val available = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val columns = shareColumns(available, rows.map { it.need() }, gap, minGap)
        rows.zip(columns) { row, place -> row.arrange(place, minGap) }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}

/** Letra e nome (`shareMain`), porcentagem e valor de um combustível, em uma linha ou em duas. */
class FuelShareRowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val main: View by lazy { findViewById(R.id.shareMain) }
    private val percent: View by lazy { findViewById(R.id.sharePercent) }
    private val value: View by lazy { findViewById(R.id.shareValue) }

    /** Nulas quando a porcentagem e o valor descem. */
    private var columns: ShareColumns? = null
    private var stackedGap = 0

    internal fun need(): ShareNeed {
        listOf(main, percent, value).forEach { it.measure(unspecified, unspecified) }
        return ShareNeed(main.measuredWidth, percent.measuredWidth, value.measuredWidth)
    }

    internal fun arrange(columns: ShareColumns?, stackedGap: Int) {
        this.columns = columns
        this.stackedGap = stackedGap
        // Sempre: a medida solta de agora há pouco não é a que vai para a tela.
        forceLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        percent.measure(unspecified, unspecified)
        val columns = columns
        val height = if (columns == null) {
            main.measure(exactly(width), unspecified)
            val room = (width - percent.measuredWidth - stackedGap).coerceAtLeast(0)
            value.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST), unspecified)
            main.measuredHeight + maxOf(percent.measuredHeight, value.measuredHeight)
        } else {
            main.measure(exactly(width - percent.measuredWidth - columns.value - 2 * columns.gap), unspecified)
            value.measure(exactly(columns.value), unspecified)
            maxOf(main.measuredHeight, percent.measuredHeight, value.measuredHeight)
        }
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val top = if (columns == null) main.measuredHeight else 0
        val row = b - t - top
        place(main, 0, if (columns == null) 0 else (row - main.measuredHeight) / 2)
        val valueStart = r - l - value.measuredWidth
        val percentStart = valueStart - (columns?.gap ?: stackedGap) - percent.measuredWidth
        place(value, valueStart, top + (row - value.measuredHeight) / 2)
        place(percent, percentStart, top + (row - percent.measuredHeight) / 2)
    }

    private fun place(child: View, start: Int, top: Int) {
        val left = if (layoutDirection == LAYOUT_DIRECTION_RTL) width - start - child.measuredWidth else start
        child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
    }

    private companion object {
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)

        fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    }
}
