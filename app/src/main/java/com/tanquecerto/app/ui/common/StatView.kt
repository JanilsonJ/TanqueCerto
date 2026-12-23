package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.core.content.withStyledAttributes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewStatBinding

/**
 * Número com a legenda embaixo ("105,3 L", "abastecidos"), lido de uma vez pelo leitor de tela. Dois
 * ou três lado a lado vão em um [EqualColumnsLayout], que os empilha quando não cabem.
 *
 * Atributos: `app:statValue`, `app:statCaption` e `app:statMark` (desenho antes da legenda, para ligar
 * o número a um gráfico).
 */
class StatView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val binding: ViewStatBinding

    var value: CharSequence
        get() = binding.statValue.text
        set(value) {
            binding.statValue.text = value
        }

    var caption: CharSequence
        get() = binding.statCaption.text
        set(value) {
            binding.statCaption.text = value
        }

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_stat, this)
        binding = ViewStatBinding.bind(this)
        ViewCompat.setScreenReaderFocusable(this, true)
        context.withStyledAttributes(attrs, R.styleable.StatView) {
            value = getText(R.styleable.StatView_statValue) ?: ""
            caption = getText(R.styleable.StatView_statCaption) ?: ""
            setMark(getResourceId(R.styleable.StatView_statMark, 0))
        }
    }

    private fun setMark(@DrawableRes mark: Int) {
        binding.statMark.isVisible = mark != 0
        binding.statMark.setImageResource(mark)
    }
}
