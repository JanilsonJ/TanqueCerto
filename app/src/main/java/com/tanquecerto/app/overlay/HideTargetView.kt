package com.tanquecerto.app.overlay

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.res.ResourcesCompat
import androidx.core.widget.ImageViewCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.google.android.material.R as MaterialR

/**
 * O alvo com X que aparece embaixo durante o arraste. Só aparência: quem arrasta decide quando o
 * botão está sobre ele. O leitor de tela o ignora, porque tem a ação "Ocultar" no próprio botão.
 */
class HideTargetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val circle = AppCompatImageView(context)

    /** O botão está sobre o alvo: soltar agora esconde. */
    var isArmed: Boolean = false
        set(value) {
            field = value
            val scale =
                if (value) ResourcesCompat.getFloat(resources, R.dimen.widget_hide_armed_scale) else 1f
            circle.scaleX = scale
            circle.scaleY = scale
        }

    init {
        // A folga acomoda o círculo aumentado.
        val folga = resources.getDimensionPixelSize(R.dimen.widget_hide_padding)
        setPadding(folga, folga, folga, folga)
        clipToPadding = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val size = resources.getDimensionPixelSize(R.dimen.widget_hide_size)
        val padding = (size - resources.getDimensionPixelSize(R.dimen.widget_hide_icon)) / 2
        circle.setBackgroundResource(R.drawable.widget_hide_bg)
        circle.setImageResource(R.drawable.ic_close)
        circle.scaleType = ImageView.ScaleType.FIT_CENTER
        circle.setPadding(padding, padding, padding, padding)
        ImageViewCompat.setImageTintList(
            circle,
            MaterialColors.getColorStateListOrNull(context, MaterialR.attr.colorOnSurfaceInverse)
        )
        addView(circle, LayoutParams(size, size))
    }
}
