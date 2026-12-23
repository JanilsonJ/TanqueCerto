package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.withStyledAttributes
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.core.view.marginLeft
import androidx.core.view.marginRight
import com.tanquecerto.app.R
import kotlin.math.ceil

/**
 * Dois filhos: o principal e o da direita (valor ou etiqueta). Quando os dois não cabem lado a lado,
 * o da direita desce para a linha de baixo. O preenchimento do principal vale nos dois casos e, lado a
 * lado, conta como parte do vão. Atributos: `app:besideShare`, `app:droppedAtEnd` e
 * `app:keepWords` (desce também quando ao lado alguma palavra do principal seria partida; se ele for um
 * texto e a palavra não couber nem na linha inteira, a letra diminui).
 */
class TrailingValueLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private val gap = resources.getDimensionPixelSize(R.dimen.ds_row_gap)
    private var beside = true
    private var besideShare = LayoutFit.SHORT_END_FRACTION
    private var droppedAtEnd = false
    private var keepWords = false

    /** A letra do principal no desenho, quando ele é um texto. */
    private var mainTextSize = 0f

    init {
        context.withStyledAttributes(attrs, R.styleable.TrailingValueLayout) {
            besideShare = getFloat(R.styleable.TrailingValueLayout_besideShare, besideShare)
            droppedAtEnd = getBoolean(R.styleable.TrailingValueLayout_droppedAtEnd, false)
            keepWords = getBoolean(R.styleable.TrailingValueLayout_keepWords, false)
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        (getChildAt(MAIN) as? TextView)?.let { mainTextSize = it.textSize }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val main = getChildAt(MAIN)
        val end = getChildAt(END)
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val bounded = MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST)
        if (keepWords && main is TextView) fitWords(main, width)
        val height: Int
        if (end.isGone) {
            beside = true
            main.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), unspecified)
            height = main.measuredHeight
        } else {
            main.measure(unspecified, unspecified)
            val mainNatural = main.measuredWidth
            val gap = LayoutFit.gapBeside(gap, main.paddingEnd)
            end.measure(bounded, unspecified)
            beside = LayoutFit.fitsBeside(width, mainNatural, end.measuredWidth, gap, besideShare) &&
                (!keepWords || LayoutFit.keepsWordsBeside(width, wordsWidth(main), end.measuredWidth, gap))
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
            place(end, if (rtl != droppedAtEnd) width - end.measuredWidth else 0, main.measuredHeight)
        }
    }

    /** O que não é texto (ícone, chave) já foi medido com a largura natural, e ocupa toda ela. */
    private fun wordsWidth(view: View): Int = when (view) {
        is TextView -> ceil(view.widestWord()).toInt() + view.compoundPaddingLeft + view.compoundPaddingRight
        is ViewGroup -> LayoutFit.wordsWidth(
            view.children.filterNot { it.isGone }
                .map { wordsWidth(it) + it.marginLeft + it.marginRight }
                .toList(),
            sideBySide = view is LinearLayout && view.orientation == LinearLayout.HORIZONTAL,
            inset = view.paddingLeft + view.paddingRight
        )
        else -> view.measuredWidth
    }

    /** Parte sempre da letra do desenho: a largura ou o texto podem ter mudado desde a última conta. */
    private fun fitWords(text: TextView, width: Int) {
        val widestWord = text.widestWord() * mainTextSize / text.textSize
        val available = width - text.compoundPaddingLeft - text.compoundPaddingRight
        val size = sizeThatKeepsWords(mainTextSize, widestWord, available)
        if (size != text.textSize) text.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    private fun place(child: View, left: Int, top: Int) {
        child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
    }

    private companion object {
        const val MAIN = 0
        const val END = 1
    }
}
