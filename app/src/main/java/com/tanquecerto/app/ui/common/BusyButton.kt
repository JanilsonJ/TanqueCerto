package com.tanquecerto.app.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.AttributeSet
import androidx.core.content.withStyledAttributes
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import com.tanquecerto.app.R

/**
 * Botão com o estado "trabalhando": enquanto [isBusy], ignora toques. Passados 200 ms, mantém o
 * tamanho e mostra o indicador e o texto de `app:busyText` ("Salvando…").
 */
class BusyButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = com.google.android.material.R.attr.materialButtonStyle
) : MaterialButton(context, attrs, defStyleAttr) {

    var busyText: CharSequence = context.getString(R.string.ds_saving)

    private val gate = LoadingGate(minVisibleMillis = 0)
    private val refresh = Runnable { render() }
    private var idle: Idle? = null

    init {
        context.withStyledAttributes(attrs, R.styleable.BusyButton, defStyleAttr) {
            getText(R.styleable.BusyButton_busyText)?.let { busyText = it }
        }
    }

    var isBusy: Boolean
        get() = gate.isLoading
        set(value) {
            gate.setLoading(value, SystemClock.uptimeMillis())
            render()
        }

    override fun performClick(): Boolean = !isBusy && super.performClick()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        render()
        // O detach para a animação, e nada a retoma sozinho.
        if (idle != null) icon?.setVisible(true, false)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(refresh)
        if (idle != null) icon?.setVisible(false, false)
        super.onDetachedFromWindow()
    }

    // Enquanto o indicador está na tela, um texto novo é o que deve aparecer quando ele sair.
    override fun setText(text: CharSequence?, type: BufferType?) {
        val previous = idle
        if (previous != null && text !== busyText) previous.text = text ?: "" else super.setText(text, type)
    }

    private fun render() {
        removeCallbacks(refresh)
        val now = SystemClock.uptimeMillis()
        if (gate.isVisible(now)) showBusy() else showIdle()
        gate.millisToNextChange(now)?.let { postDelayed(refresh, it) }
    }

    private fun showBusy() {
        if (idle != null) return
        idle = Idle(text, icon, iconTint, minWidth, maxWidth, minHeight)
        // Trava o tamanho atual para o botão não encolher nem alargar com o novo conteúdo.
        if (width > 0) {
            minWidth = width
            maxWidth = width
            minHeight = height
        }
        val spec = CircularProgressIndicatorSpec(
            context,
            null,
            0,
            com.google.android.material.R.style.Widget_Material3_CircularProgressIndicator_ExtraSmall
        )
        spec.indicatorColors = intArrayOf(currentTextColor)
        iconTint = ColorStateList.valueOf(currentTextColor)
        icon = IndeterminateDrawable.createCircularDrawable(context, spec)
        text = busyText
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun showIdle() {
        val previous = idle ?: return
        idle = null
        // Trocar o ícone não para o animador do anterior.
        icon?.setVisible(false, false)
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_NONE
        icon = previous.icon
        iconTint = previous.iconTint
        text = previous.text
        minWidth = previous.minWidth
        maxWidth = previous.maxWidth
        minHeight = previous.minHeight
    }

    private class Idle(
        var text: CharSequence,
        val icon: Drawable?,
        val iconTint: ColorStateList?,
        val minWidth: Int,
        val maxWidth: Int,
        val minHeight: Int
    )
}
