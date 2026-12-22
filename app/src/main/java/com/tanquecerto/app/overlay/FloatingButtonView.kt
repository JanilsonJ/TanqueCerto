package com.tanquecerto.app.overlay

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R

/**
 * A aparência do botão flutuante: 56 dp com a marca, e o ponto amarelo sem carro. Tem uma folga de
 * [shadowInset] em volta, para a janela não cortar a sombra. Toque e arraste são de quem o usa.
 */
class FloatingButtonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    val shadowInset: Int = resources.getDimensionPixelSize(R.dimen.widget_button_shadow)

    private val dot = View(context).apply { setBackgroundResource(R.drawable.widget_button_dot) }
    private var hideActionId: Int? = null

    var showsNoCarDot: Boolean
        get() = dot.isVisible
        set(value) {
            dot.isVisible = value
            val name = context.getString(R.string.widget_button_description)
            // O ponto não pode depender só da cor.
            contentDescription =
                if (value) "$name. ${context.getString(R.string.widget_button_no_car)}" else name
        }

    init {
        setPadding(shadowInset, shadowInset, shadowInset, shadowInset)
        clipToPadding = false
        val size = resources.getDimensionPixelSize(R.dimen.widget_button_size)
        val dotSize = resources.getDimensionPixelSize(R.dimen.widget_button_dot)
        val circle = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.widget_button_bg)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            elevation = resources.getDimension(R.dimen.widget_elevation)
            isDuplicateParentStateEnabled = true
        }
        val mark = AppCompatImageView(context).apply { setImageResource(R.drawable.ic_brand_mark) }
        circle.addView(mark, LayoutParams(size, size))
        circle.addView(dot, LayoutParams(dotSize, dotSize, Gravity.TOP or Gravity.END))
        addView(circle, LayoutParams(size, size))
        isClickable = true
        isFocusable = true
        showsNoCarDot = false
    }

    /** Arrastar não funciona com leitor de tela: ocultar vira uma ação do menu dele. */
    fun setOnHideAction(onHide: () -> Unit) {
        hideActionId?.let { ViewCompat.removeAccessibilityAction(this, it) }
        hideActionId = ViewCompat.addAccessibilityAction(
            this,
            context.getString(R.string.widget_button_hide)
        ) { _, _ ->
            onHide()
            true
        }
    }
}
