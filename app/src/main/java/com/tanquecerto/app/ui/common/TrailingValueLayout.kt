package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isGone
import com.tanquecerto.app.R

/**
 * Dois filhos: o principal e o da direita (valor ou etiqueta). Quando os dois não cabem lado a lado,
 * o da direita desce para a linha de baixo.
 */
class TrailingValueLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.ds_row_gap)
    private var beside = true

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val main = getChildAt(MAIN)
        val end = getChildAt(END)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val bounded = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST)
        val height: Int
        if (end.isGone) {
            beside = true
            main.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), unspecified)
            height = main.measuredHeight
        } else {
            main.measure(unspecified, unspecified)
            val mainNatural = main.measuredWidth
            end.measure(bounded, unspecified)
            beside = LayoutFit.fitsBeside(width, mainNatural, end.measuredWidth, gap)
            val mainWidth = if (beside) (width - gap - end.measuredWidth).coerceAtLeast(0) else width
            main.measure(MeasureSpec.makeMeasureSpec(mainWidth, MeasureSpec.EXACTLY), unspecified)
            height = if (beside) {
                maxOf(main.measuredHeight, end.measuredHeight)
            } else {
                main.measuredHeight + end.measuredHeight
            }
        }
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val main = getChildAt(MAIN)
        val end = getChildAt(END)
        val mainTop = if (beside) (height - main.measuredHeight) / 2 else 0
        place(main, if (rtl) width - main.measuredWidth else 0, mainTop)
        if (end.isGone) return
        if (beside) {
            place(end, if (rtl) 0 else width - end.measuredWidth, (height - end.measuredHeight) / 2)
        } else {
            place(end, if (rtl) width - end.measuredWidth else 0, main.measuredHeight)
        }
    }

    private fun place(child: View, left: Int, top: Int) {
        child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
    }

    private companion object {
        const val MAIN = 0
        const val END = 1
    }
}
