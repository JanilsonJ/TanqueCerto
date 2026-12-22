package com.tanquecerto.app.ui.main

import android.os.Bundle
import android.view.View
import androidx.core.view.doOnLayout

/**
 * Rolagem de uma aba. A aba oculta não é medida depois de recriar a tela, e a própria lista salvaria
 * zero na recriação seguinte: a posição fica guardada aqui até o primeiro layout.
 */
class ScrollMemory(private val scroll: View, savedState: Bundle?) {
    private var pending: Int? = savedState?.getInt(KEY)

    init {
        scroll.isSaveEnabled = false
        pending?.let { y ->
            scroll.doOnLayout {
                scroll.scrollTo(0, y)
                pending = null
            }
        }
    }

    fun save(outState: Bundle) = outState.putInt(KEY, pending ?: scroll.scrollY)

    private companion object {
        const val KEY = "scroll"
    }
}
