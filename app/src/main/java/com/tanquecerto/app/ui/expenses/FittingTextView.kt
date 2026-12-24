package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.tanquecerto.app.ui.common.fitWords

/** Texto de um valor só: com fonte grande, a letra diminui até ele caber sem ser partido. */
class FittingTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    /** A letra do desenho; a da tela pode ser menor. */
    private val designSize = textSize

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val bounded = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
        fitWords(designSize, if (bounded) MeasureSpec.getSize(widthMeasureSpec) else Int.MAX_VALUE)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
}
