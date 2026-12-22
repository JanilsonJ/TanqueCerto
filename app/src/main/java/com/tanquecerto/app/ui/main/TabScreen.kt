package com.tanquecerto.app.ui.main

import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import com.tanquecerto.app.R

/** Conteúdo de uma aba. */
interface TabScreen {
    /** Fundo escuro nos dois temas (telas ainda no tema antigo): os ícones das barras ficam claros. */
    val isAlwaysDark: Boolean get() = false

    fun scrollToTop()
}

/**
 * Insets de uma lista que rola por baixo da barra flutuante: o último item precisa subir acima
 * dela. Com o teclado aberto a barra some e sobra só o espaço do teclado.
 *
 * @param top falso quando o pai já afasta a barra de status, para nada rolar por trás dela.
 */
fun ViewGroup.applyTabInsets(top: Boolean = true) {
    val initialLeft = paddingLeft
    val initialTop = paddingTop
    val initialRight = paddingRight
    val initialBottom = paddingBottom
    clipToPadding = false
    val barSpace = resources.getDimensionPixelSize(R.dimen.tab_bar_content_space)
    ViewCompat.setOnApplyWindowInsetsListener(this) { view: View, insets ->
        val edges = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val keyboardOpen = insets.isVisible(WindowInsetsCompat.Type.ime())
        val bottom = if (keyboardOpen) {
            insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        } else {
            edges.bottom + barSpace
        }
        view.setPadding(
            initialLeft + edges.left,
            initialTop + if (top) edges.top else 0,
            initialRight + edges.right,
            initialBottom + bottom
        )
        insets
    }
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}
