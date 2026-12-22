package com.tanquecerto.app.ui.settings

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.tanquecerto.app.R

/**
 * Controle − / valor / +, com os filhos nessa ordem. Quando o valor não cabe inteiro entre os botões
 * (fonte grande), ele ocupa a linha de cima, e um preço nunca é partido ao meio.
 */
class PremiumStepperLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.settings_stepper_gap)
    private var stacked = false

    private val decrease: View get() = getChildAt(0)
    private val value: View get() = getChildAt(1)
    private val increase: View get() = getChildAt(2)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        listOf(decrease, increase).forEach { button ->
            val params = button.layoutParams
            button.measure(
                MeasureSpec.makeMeasureSpec(params.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(params.height, MeasureSpec.EXACTLY)
            )
        }
        value.measure(unspecified, unspecified)
        stacked = value.measuredWidth + decrease.measuredWidth + increase.measuredWidth + 2 * gap > width
        if (stacked) value.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), unspecified)
        val buttonHeight = maxOf(decrease.measuredHeight, increase.measuredHeight)
        val height = if (stacked) {
            value.measuredHeight + gap + buttonHeight
        } else {
            maxOf(value.measuredHeight, buttonHeight)
        }
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val start = if (rtl) increase else decrease
        val end = if (rtl) decrease else increase
        val between = if (stacked) gap else value.measuredWidth + 2 * gap
        val buttonsTop = if (stacked) value.measuredHeight + gap else 0
        var left = (width - start.measuredWidth - between - end.measuredWidth) / 2

        fun place(child: View, x: Int, areaTop: Int, areaHeight: Int) {
            val y = areaTop + (areaHeight - child.measuredHeight) / 2
            child.layout(x, y, x + child.measuredWidth, y + child.measuredHeight)
        }

        place(start, left, buttonsTop, height - buttonsTop)
        left += start.measuredWidth + gap
        if (stacked) {
            place(value, 0, 0, value.measuredHeight)
        } else {
            place(value, left, 0, height)
            left += value.measuredWidth + gap
        }
        place(end, left, buttonsTop, height - buttonsTop)
    }
}
