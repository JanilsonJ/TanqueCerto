package com.tanquecerto.app.overlay

import android.annotation.SuppressLint
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.OneShotPreDrawListener

/**
 * As janelas do widget surgem sobre outro app, e o leitor de tela não as segue sozinho: o foco é
 * levado ao cartão ao abrir e devolvido ao botão ao fechar. Sem leitor ligado, o Android ignora.
 */
@SuppressLint("AccessibilityFocus")
internal fun View.takeAccessibilityFocus() {
    performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
}

/** Uma janela recém-adicionada só aceita o foco depois de medida. */
internal fun View.takeAccessibilityFocusWhenDrawn() {
    if (isLaidOut) takeAccessibilityFocus() else OneShotPreDrawListener.add(this) { takeAccessibilityFocus() }
}
