package com.tanquecerto.app.ui.main

import android.os.Bundle
import android.view.View
import androidx.core.view.doOnLayout

/**
 * Rolagem de uma aba. A aba oculta não é medida depois de recriar a tela, e a própria lista salvaria
 * zero na recriação seguinte: a posição fica guardada aqui até o primeiro layout com o conteúdo.
 *
 * @param waitForContent verdadeiro quando o conteúdo chega depois: quem usa chama [contentReady].
 */
class ScrollMemory(private val scroll: View, savedState: Bundle?, waitForContent: Boolean = false) {
    private var pending: Int? = savedState?.getInt(KEY)

    init {
        scroll.isSaveEnabled = false
        if (!waitForContent) contentReady()
    }

    /** O conteúdo já foi pintado. Só a primeira chamada tem efeito. */
    fun contentReady() {
        val y = pending ?: return
        scroll.doOnLayout {
            scroll.scrollTo(0, y)
            pending = null
        }
    }

    fun save(outState: Bundle) = outState.putInt(KEY, pending ?: scroll.scrollY)

    private companion object {
        const val KEY = "scroll"
    }
}
