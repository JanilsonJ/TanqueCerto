package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.withStyledAttributes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewHeaderBinding

/**
 * Cabeçalho de aba (título grande e uma ação opcional) ou interno (voltar, título e passo). Os
 * insets da barra de status são da tela, com [applySystemInsets].
 *
 * Atributos: `app:headerType` (tab ou screen), `app:headerTitle`, `app:headerStep`,
 * `app:headerActionIcon` e `app:headerActionLabel`.
 */
class HeaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private enum class Type { TAB, SCREEN }

    private val binding: ViewHeaderBinding

    var title: CharSequence
        get() = binding.headerTitle.text
        set(value) {
            binding.headerTitle.text = value
        }

    /** "1 de 3", no cadastro. */
    var step: CharSequence?
        get() = binding.headerStep.text.takeIf { it.isNotEmpty() }
        set(value) {
            binding.headerStep.text = value
            binding.headerStep.isVisible = !value.isNullOrEmpty()
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_header, this)
        binding = ViewHeaderBinding.bind(this)
        minimumHeight = resources.getDimensionPixelSize(R.dimen.ds_header_height)
        ViewCompat.setAccessibilityHeading(binding.headerTitle, true)
        context.withStyledAttributes(attrs, R.styleable.HeaderView) {
            val type = Type.entries[getInt(R.styleable.HeaderView_headerType, Type.TAB.ordinal)]
            applyType(type)
            title = getText(R.styleable.HeaderView_headerTitle) ?: ""
            step = getText(R.styleable.HeaderView_headerStep)
            val icon = getResourceId(R.styleable.HeaderView_headerActionIcon, 0)
            if (icon != 0) {
                setAction(
                    requireNotNull(AppCompatResources.getDrawable(context, icon)),
                    requireNotNull(getText(R.styleable.HeaderView_headerActionLabel)) {
                        "Ação do cabeçalho precisa de app:headerActionLabel"
                    }
                )
            }
        }
    }

    fun setOnBackClickListener(listener: () -> Unit) {
        binding.headerBack.setOnClickListener { listener() }
    }

    fun setAction(icon: Drawable, description: CharSequence) {
        binding.headerAction.setImageDrawable(icon)
        binding.headerAction.contentDescription = description
        binding.headerAction.isVisible = true
    }

    /** Esconde ou volta a mostrar a ação já definida. */
    fun showAction(visible: Boolean) {
        binding.headerAction.isVisible = visible
    }

    fun setOnActionClickListener(listener: () -> Unit) {
        binding.headerAction.setOnClickListener { listener() }
    }

    private fun applyType(type: Type) {
        val screen = type == Type.SCREEN
        binding.headerBack.isVisible = screen
        TextViewCompat.setTextAppearance(
            binding.headerTitle,
            if (screen) R.style.TextAppearance_TanqueCerto_HeaderScreen else R.style.TextAppearance_TanqueCerto_HeaderTab
        )
        val start = resources.getDimensionPixelSize(
            if (screen) R.dimen.ds_header_start_screen else R.dimen.ds_header_start_tab
        )
        val end = resources.getDimensionPixelSize(R.dimen.ds_header_end)
        setPaddingRelative(start, 0, end, 0)
    }
}
