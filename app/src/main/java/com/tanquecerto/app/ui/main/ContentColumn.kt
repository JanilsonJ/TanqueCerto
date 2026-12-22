package com.tanquecerto.app.ui.main

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import com.tanquecerto.app.R

/** Coluna do conteúdo de uma tela: em tela larga para em 600 dp; o pai a centraliza. */
class ContentColumn @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(context.cappedWidthSpec(widthMeasureSpec), heightMeasureSpec)
    }
}

internal fun Context.cappedWidthSpec(spec: Int): Int {
    val max = resources.getDimensionPixelSize(R.dimen.content_max_width)
    val size = android.view.View.MeasureSpec.getSize(spec)
    return if (size <= max) {
        spec
    } else {
        android.view.View.MeasureSpec.makeMeasureSpec(max, android.view.View.MeasureSpec.getMode(spec))
    }
}
