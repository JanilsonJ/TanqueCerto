package com.tanquecerto.app.ui.garage

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isGone
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.wordsWidth

/**
 * Uma linha da [ConsumptionTableLayout]: o combustível e, em colunas, o valor do cadastro e o medido.
 * Sem colunas, cada valor desce para a própria linha, com a legenda dele (`consumptionRegisteredCaption`
 * e `consumptionMeasuredCaption`; sem legenda, como no cabeçalho, o valor some). A nota vai embaixo de
 * tudo. Só o `consumptionMain` é obrigatório além dos dois valores.
 */
class ConsumptionRowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val main: View by lazy { findViewById(R.id.consumptionMain) }
    private val registered: TextView by lazy { findViewById(R.id.consumptionRegistered) }
    private val measured: TextView by lazy { findViewById(R.id.consumptionMeasured) }
    private val registeredCaption: TextView? by lazy { findViewById(R.id.consumptionRegisteredCaption) }
    private val measuredCaption: TextView? by lazy { findViewById(R.id.consumptionMeasuredCaption) }
    private val note: TextView? by lazy { findViewById(R.id.consumptionNote) }

    private var columns: ConsumptionColumns? = null
    private var gap = 0

    /** Onde cada filho fica; quem não está aqui não aparece. */
    private val places = mutableMapOf<View, Pair<Int, Int>>()

    fun arrange(columns: ConsumptionColumns?, gap: Int) {
        this.columns = columns
        this.gap = gap
        // Sempre: a tabela acabou de medir os valores soltos, e a linha precisa medi-los de novo.
        forceLayout()
    }

    /** A largura do combustível em uma linha e a menor sem partir o nome. */
    fun mainNeed(): ColumnNeed = measuredNeedOf(main)

    fun registeredNeed(): ColumnNeed? = registered.takeUnless { it.isGone }?.let(::measuredNeedOf)

    fun measuredNeed(): ColumnNeed? = measured.takeUnless { it.isGone }?.let(::measuredNeedOf)

    private fun measuredNeedOf(view: View): ColumnNeed {
        view.measure(unspecified, unspecified)
        return ColumnNeed(view.measuredWidth, view.wordsWidth())
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val inner = (width - paddingLeft - paddingRight).coerceAtLeast(0)
        places.clear()
        var height = columns?.let { placeInColumns(it, inner) } ?: placeStacked(inner)
        note?.takeUnless { it.isGone }?.let {
            it.measure(exactly(inner), unspecified)
            places[it] = 0 to height
            height += it.measuredHeight
        }
        children.filterNot { it in places }.forEach { it.measure(exactly(0), exactly(0)) }
        setMeasuredDimension(width, resolveSize(height + paddingTop + paddingBottom, heightMeasureSpec))
    }

    /** Devolve a altura ocupada. */
    private fun placeInColumns(columns: ConsumptionColumns, inner: Int): Int {
        val measuredSpace = if (measured.isGone) 0 else columns.measured + gap
        val registeredStart = inner - measuredSpace - columns.registered
        val cells = listOfNotNull(
            Triple(main, 0, (registeredStart - gap).coerceAtLeast(0)),
            Triple(registered, registeredStart, columns.registered),
            Triple(measured, inner - columns.measured, columns.measured).takeUnless { measured.isGone }
        )
        cells.forEach { (view, _, width) -> view.measure(exactly(width), unspecified) }
        val row = cells.maxOf { (view, _, _) -> view.measuredHeight }
        cells.forEach { (view, start, _) -> places[view] = start to (row - view.measuredHeight) / 2 }
        return row
    }

    private fun placeStacked(inner: Int): Int {
        main.measure(exactly(inner), unspecified)
        places[main] = 0 to 0
        var top = main.measuredHeight
        listOf(registeredCaption to registered, measuredCaption to measured).forEach { (caption, value) ->
            if (caption == null || value.isGone) return@forEach
            val bounded = MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST)
            caption.measure(bounded, unspecified)
            value.measure(bounded, unspecified)
            val beside = caption.measuredWidth + gap + value.measuredWidth <= inner
            places[caption] = 0 to top
            places[value] = (inner - value.measuredWidth) to if (beside) top else top + caption.measuredHeight
            top += if (beside) {
                maxOf(caption.measuredHeight, value.measuredHeight)
            } else {
                caption.measuredHeight + value.measuredHeight
            }
        }
        return top
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        children.forEach { child ->
            val place = places[child]
            if (place == null) {
                child.layout(0, 0, 0, 0)
                return@forEach
            }
            val (start, top) = place
            val left = if (rtl) r - l - paddingRight - start - child.measuredWidth else paddingLeft + start
            child.layout(left, paddingTop + top, left + child.measuredWidth, paddingTop + top + child.measuredHeight)
        }
    }

    private companion object {
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)

        fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    }
}
