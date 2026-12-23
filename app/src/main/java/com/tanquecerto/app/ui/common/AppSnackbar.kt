package com.tanquecerto.app.ui.common

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.updateLayoutParams
import androidx.core.widget.TextViewCompat
import com.google.android.material.snackbar.Snackbar
import com.tanquecerto.app.R

/**
 * Aviso passageiro; substitui os `Toast`. Um por vez: o novo tira o anterior. O tempo é de 4 s, ou
 * 8 s com ação; a partir do Android 10 o Material o ajusta por `getRecommendedTimeoutMillis`.
 */
object AppSnackbar {
    private const val PLAIN_MILLIS = 4_000
    const val ACTION_MILLIS = 8_000

    /** @param above view que o aviso não pode cobrir, como a barra flutuante. */
    fun show(host: View, message: CharSequence, above: View? = null): Snackbar =
        build(host, message, PLAIN_MILLIS, above).also { it.show() }

    fun show(
        host: View,
        message: CharSequence,
        actionLabel: CharSequence,
        above: View? = null,
        millis: Int = ACTION_MILLIS,
        onAction: () -> Unit
    ): Snackbar = build(host, message, millis, above)
        .setAction(actionLabel) { onAction() }
        .also { it.show() }

    private fun build(host: View, message: CharSequence, millis: Int, above: View?): Snackbar {
        val bar = Snackbar.make(host, message, millis)
        above?.let { bar.anchorView = it }
        val view = bar.view
        val resources = view.resources
        view.setBackgroundResource(R.drawable.bg_ds_snackbar)
        view.backgroundTintList = null
        view.minimumHeight = resources.getDimensionPixelSize(R.dimen.ds_button_height)
        val side = resources.getDimensionPixelSize(R.dimen.screen_margin)
        view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            leftMargin = side
            rightMargin = side
            bottomMargin = resources.getDimensionPixelSize(R.dimen.block_spacing)
        }
        val text = view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)
        // A altura mínima é da barra inteira: sem isto o conteúdo fica preso ao topo dela.
        (text.parent as View).updateLayoutParams<FrameLayout.LayoutParams> { gravity = Gravity.CENTER_VERTICAL }
        text.apply {
            TextViewCompat.setTextAppearance(this, R.style.TextAppearance_TanqueCerto_Snackbar)
            maxLines = Int.MAX_VALUE
        }
        view.findViewById<TextView>(com.google.android.material.R.id.snackbar_action).apply {
            TextViewCompat.setTextAppearance(this, R.style.TextAppearance_TanqueCerto_SnackbarAction)
            foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_snackbar)
            defaultFocusHighlightEnabled = false
        }
        return bar
    }
}
