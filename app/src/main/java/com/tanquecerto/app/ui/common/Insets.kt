package com.tanquecerto.app.ui.common

import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach

/**
 * Único ponto que trata barras do sistema, recorte da câmera e teclado. Soma ao padding que a view
 * já tem o maior dos três em cada lado. Os insets não são consumidos.
 *
 * @param drawUnderBars deixa o conteúdo rolar por trás das barras (`clipToPadding = false`).
 */
fun View.applySystemInsets(
    top: Boolean = true,
    horizontal: Boolean = true,
    bottom: Boolean = true,
    drawUnderBars: Boolean = true
) {
    val initialLeft = paddingLeft
    val initialTop = paddingTop
    val initialRight = paddingRight
    val initialBottom = paddingBottom
    if (drawUnderBars && this is ViewGroup) clipToPadding = false
    val types = WindowInsetsCompat.Type.systemBars() or
        WindowInsetsCompat.Type.displayCutout() or
        WindowInsetsCompat.Type.ime()
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val edges = insets.getInsets(types)
        view.setPadding(
            initialLeft + if (horizontal) edges.left else 0,
            initialTop + if (top) edges.top else 0,
            initialRight + if (horizontal) edges.right else 0,
            initialBottom + if (bottom) edges.bottom else 0
        )
        insets
    }
    // Uma view anexada com a janela já aberta só recebe os insets se pedir depois de anexada.
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}
