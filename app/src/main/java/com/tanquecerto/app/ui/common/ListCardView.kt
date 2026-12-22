package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import com.tanquecerto.app.R

/**
 * Cartão que agrupa linhas, com divisória só entre as visíveis. O recorte mantém o ripple das linhas
 * dentro dos cantos arredondados.
 */
class ListCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    init {
        orientation = VERTICAL
        setBackgroundResource(R.drawable.bg_ds_card)
        setDividerDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.bg_ds_divider))
        showDividers = SHOW_DIVIDER_MIDDLE
        clipToOutline = true
    }
}
