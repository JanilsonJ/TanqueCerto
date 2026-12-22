package com.tanquecerto.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.KeyEvent
import android.widget.FrameLayout
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi

/**
 * A raiz da janela do cartão: folga para a sombra e o voltar do sistema, que só chega enquanto a
 * janela aceita foco.
 */
@SuppressLint("ViewConstructor") // Criada só em código, pela janela do cartão.
internal class CardContainer(
    context: Context,
    private val onBack: () -> Unit,
    private val onFocusGained: () -> Unit
) : FrameLayout(context) {

    /** `OnBackInvokedCallback`, guardado como [Any] para a classe carregar antes do Android 13. */
    private var backCallback: Any? = null

    var handlesBack: Boolean = false
        set(value) {
            field = value
            if (Build.VERSION.SDK_INT >= 33) updateBackCallback()
        }

    init {
        clipToPadding = false
        clipChildren = false
    }

    /** Antes do Android 16 o voltar chega como tecla. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack()
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) onFocusGained()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (Build.VERSION.SDK_INT >= 33) updateBackCallback()
    }

    /** No Android 16 em diante, apps com alvo 36 não recebem mais a tecla de voltar. */
    @RequiresApi(33)
    private fun updateBackCallback() {
        val dispatcher = findOnBackInvokedDispatcher() ?: return
        val registered = backCallback as OnBackInvokedCallback?
        if (handlesBack && registered == null) {
            val callback = OnBackInvokedCallback { onBack() }
            backCallback = callback
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        } else if (!handlesBack && registered != null) {
            backCallback = null
            dispatcher.unregisterOnBackInvokedCallback(registered)
        }
    }
}
