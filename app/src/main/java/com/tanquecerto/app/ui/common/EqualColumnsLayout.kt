package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.content.withStyledAttributes
import androidx.core.view.children
import androidx.core.view.isGone
import com.tanquecerto.app.R

/** Filho de [EqualColumnsLayout] cuja largura mínima não é a do seu conteúdo atual. */
interface RequiredWidth {
    fun requiredWidth(): Int
}

/**
 * Filhos em colunas iguais (pares de botões e de campos). Se algum não couber na sua coluna, todos
 * passam a ocupar a linha inteira, um abaixo do outro. Atributos: `app:columnGap` e
 * `app:columnsByContent` (antes de empilhar, alarga a coluna de quem precisa, à custa das outras).
 */
open class EqualColumnsLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private var gap = 0
    private var stacked = false
    private var byContent = false

    init {
        context.withStyledAttributes(attrs, R.styleable.EqualColumnsLayout) {
            gap = getDimensionPixelSize(R.styleable.EqualColumnsLayout_columnGap, 0)
            byContent = getBoolean(R.styleable.EqualColumnsLayout_columnsByContent, false)
        }
    }

    private fun shownChildren(): List<View> = children.filterNot { it.isGone }.toList()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val shown = shownChildren()
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val required = shown.map { child ->
            (child as? RequiredWidth)?.requiredWidth()
                ?: child.apply { measure(unspecified, unspecified) }.measuredWidth
        }
        val horizontalPadding = paddingLeft + paddingRight
        val width = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            (required.maxOrNull() ?: 0) * shown.size + gap * (shown.size - 1).coerceAtLeast(0) + horizontalPadding
        } else {
            MeasureSpec.getSize(widthMeasureSpec)
        }
        val available = (width - horizontalPadding).coerceAtLeast(0)
        val columns = columnWidths(available, required)
        stacked = columns == null
        val widths = (columns ?: List(shown.size) { available })
            .map { MeasureSpec.makeMeasureSpec(it, MeasureSpec.EXACTLY) }
        shown.forEachIndexed { index, child -> child.measure(widths[index], unspecified) }

        val content = if (stacked) {
            shown.sumOf { it.measuredHeight } + gap * (shown.size - 1).coerceAtLeast(0)
        } else {
            val tallest = shown.maxOfOrNull { it.measuredHeight } ?: 0
            val exactHeight = MeasureSpec.makeMeasureSpec(tallest, MeasureSpec.EXACTLY)
            shown.forEachIndexed { index, child -> child.measure(widths[index], exactHeight) }
            tallest
        }
        setMeasuredDimension(width, resolveSize(content + paddingTop + paddingBottom, heightMeasureSpec))
    }

    /** Nulo quando é preciso empilhar. */
    private fun columnWidths(available: Int, required: List<Int>): List<Int>? = when {
        byContent -> LayoutFit.columnsByContent(available, required, gap)
        LayoutFit.fitsInColumns(available, required, gap) ->
            List(required.size) { LayoutFit.columnWidth(available, required.size, gap) }
        else -> null
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var left = paddingLeft
        var top = paddingTop
        val ordered = shownChildren().let {
            if (!stacked && layoutDirection == LAYOUT_DIRECTION_RTL) it.asReversed() else it
        }
        ordered.forEach { child ->
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            if (stacked) top += child.measuredHeight + gap else left += child.measuredWidth + gap
        }
    }
}
