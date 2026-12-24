package com.tanquecerto.app.ui.common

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

/**
 * A menor largura da view sem partir palavra. O que não é texto (ícone, chave, letra do combustível)
 * ocupa a largura natural: precisa ter sido medido sem limite antes.
 */
internal fun View.wordsWidth(): Int = when (this) {
    // A letra é um quadrado que cresce com a fonte: vale o tamanho dele, e não o da letra.
    is FuelLetterView -> measuredWidth
    is TextView -> ceil(widestWord()).toInt() + compoundPaddingLeft + compoundPaddingRight
    is ViewGroup -> LayoutFit.wordsWidth(
        children.filterNot { it.isGone }.map { it.wordsWidth() + it.marginLeft + it.marginRight }.toList(),
        sideBySide = this is LinearLayout && orientation == LinearLayout.HORIZONTAL,
        inset = paddingLeft + paddingRight
    )
    else -> measuredWidth
}

/**
 * Diminui a letra até a palavra mais larga caber em [width], preenchimento incluído. Parte sempre de
 * [designSize], a letra do desenho: a largura ou o texto podem ter mudado desde a última conta.
 */
internal fun TextView.fitWords(designSize: Float, width: Int) {
    val widestWord = widestWord() * designSize / textSize
    val size = sizeThatKeepsWords(designSize, widestWord, width - compoundPaddingLeft - compoundPaddingRight)
    if (size != textSize) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
}
