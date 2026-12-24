package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import com.google.android.material.textview.MaterialTextView

/**
 * Texto que nunca parte uma palavra (nem um valor, que é uma palavra só): com fonte grande ou coluna
 * estreita, a letra diminui até a mais larga caber. O tamanho sai da largura oferecida e do texto a cada
 * medida; a letra do desenho é a do layout, e não muda depois.
 *
 * Deriva do texto do Material, como todo `TextView` dos layouts: é ele que aplica a altura de linha da
 * aparência.
 */
class FittingTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : MaterialTextView(context, attrs) {

    /** A letra do desenho; a da tela pode ser menor. */
    internal val designSize = textSize

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val bounded = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
        fitWords(designSize, if (bounded) MeasureSpec.getSize(widthMeasureSpec) else Int.MAX_VALUE)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        // Com largura fixa e a mesma altura, o Android trocaria o texto sem medir de novo.
        requestLayout()
    }
}
