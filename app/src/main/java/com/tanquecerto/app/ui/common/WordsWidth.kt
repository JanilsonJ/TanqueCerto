package com.tanquecerto.app.ui.common

import android.graphics.Paint
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.core.view.marginLeft
import androidx.core.view.marginRight
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A menor largura da view sem partir palavra, com a letra do desenho mesmo onde a da tela já diminuiu.
 * O que não é texto (ícone, chave, letra do combustível) ocupa a largura natural: precisa ter sido
 * medido sem limite antes.
 */
internal fun View.wordsWidth(): Int = when (this) {
    // A letra é um quadrado que cresce com a fonte: vale o tamanho dele, e não o da letra.
    is FuelLetterView -> measuredWidth
    is TextView -> {
        val word = if (this is FittingTextView) widestWord(rulerAt(designSize)) else widestWord()
        ceil(word).toInt() + compoundPaddingLeft + compoundPaddingRight
    }
    is ViewGroup -> LayoutFit.wordsWidth(
        children.filterNot { it.isGone }.map { it.wordsWidth() + it.marginLeft + it.marginRight }.toList(),
        sideBySide = this is LinearLayout && orientation == LinearLayout.HORIZONTAL,
        inset = paddingLeft + paddingRight
    )
    else -> measuredWidth
}

/** A palavra mais larga do texto, em px, com a letra de [paint]: sem outra, a de agora. */
internal fun TextView.widestWord(paint: Paint = this.paint): Float = text.split(' ', '\n').maxOf(paint::measureText)

/**
 * Diminui a letra até a palavra mais larga caber em [width], preenchimento incluído. Parte sempre de
 * [designSize], a letra do desenho, e nunca da de agora: a mesma largura e o mesmo texto dão a mesma
 * letra em toda medida.
 */
internal fun TextView.fitWords(designSize: Float, width: Int) {
    val ruler = rulerAt(designSize)
    val size = sizeThatKeepsWords(designSize, width - compoundPaddingLeft - compoundPaddingRight) { candidate ->
        ruler.textSize = candidate
        widestWord(ruler)
    }
    if (size != textSize) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
}

/** A letra do texto, em outro tamanho e sem mexer na da tela. */
private fun TextView.rulerAt(size: Float) = TextPaint(paint).apply { textSize = size }

/**
 * [designSize], ou o maior tamanho inteiro com que a palavra mais larga cabe em [available].
 * [widestWordAt] mede a palavra em cada tamanho: a largura não cresce na proporção da letra, e a regra
 * de três só diz por onde começar a procurar.
 */
internal fun sizeThatKeepsWords(designSize: Float, available: Int, widestWordAt: (Float) -> Float): Float {
    val designWidth = widestWordAt(designSize)
    if (available <= 0 || designWidth <= available) return designSize
    fun fits(size: Float) = widestWordAt(size) <= available

    var size = floor(designSize * available / designWidth).coerceAtLeast(1f)
    while (size > 1f && !fits(size)) size--
    while (size + 1 < designSize && fits(size + 1)) size++
    return size
}
