package com.tanquecerto.app.overlay

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.tanquecerto.app.R

/**
 * Um combustível do resultado, com três filhos: identificação, custo por km e preço do litro. Em
 * coluna, um sobre o outro; em linha ([asRow]), a identificação à esquerda e os valores à direita,
 * que só descem quando não cabem.
 */
class FuelBlockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    var asRow: Boolean = false

    private val gap = resources.getDimensionPixelSize(R.dimen.widget_gap)

    /** Linhas do conteúdo: o índice dos filhos de cada uma, decidido na medição. */
    private var lines: List<List<View>> = emptyList()

    private val header get() = getChildAt(0)
    private val cost get() = getChildAt(1)
    private val price get() = getChildAt(2)

    /** A largura que a coluna precisa para nada quebrar. */
    fun columnWidth(): Int {
        measureChildrenFreely()
        return maxOf(header.measuredWidth, cost.measuredWidth, price.measuredWidth) + paddingLeft + paddingRight
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val inner = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        measureChildrenFreely(inner)
        lines = when {
            !asRow -> listOf(listOf(header), listOf(cost), listOf(price))
            fits(inner, header, cost, price) -> listOf(listOf(header, cost, price))
            fits(inner, header, cost) -> listOf(listOf(header, cost), listOf(price))
            else -> listOf(listOf(header), listOf(cost), listOf(price))
        }
        val content = lines.sumOf { line -> line.maxOf { it.measuredHeight } }
        val height = maxOf(content + paddingTop + paddingBottom, suggestedMinimumHeight)
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val content = lines.sumOf { line -> line.maxOf { it.measuredHeight } }
        // Na linha única sobra altura por causa do toque mínimo; na coluna, o conteúdo fica no alto.
        var top = if (asRow) (height - content) / 2 else paddingTop
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        fun place(child: View, start: Int, childTop: Int) {
            val left = if (rtl) width - start - child.measuredWidth else start
            child.layout(left, childTop, left + child.measuredWidth, childTop + child.measuredHeight)
        }
        lines.forEach { line ->
            val lineHeight = line.maxOf { it.measuredHeight }
            var end = width - paddingRight
            line.asReversed().forEach { child ->
                // Em linha, os valores encostam no fim; a identificação fica sempre no começo.
                val atStart = !asRow || child === header
                val start = if (atStart) paddingLeft else end - child.measuredWidth
                place(child, start, top + (lineHeight - child.measuredHeight) / 2)
                if (!atStart) end = start - gap
            }
            top += lineHeight
        }
    }

    private fun fits(available: Int, vararg children: View): Boolean =
        children.sumOf { it.measuredWidth } + gap * (children.size - 1) <= available

    private fun measureChildrenFreely(maxWidth: Int? = null) {
        val width = maxWidth?.let { MeasureSpec.makeMeasureSpec(it, MeasureSpec.AT_MOST) }
            ?: MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val height = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (index in 0 until childCount) getChildAt(index).measure(width, height)
    }
}
