package com.tanquecerto.app.ui.common

import android.content.Context
import android.content.res.ColorStateList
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
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewHeaderBinding

/**
 * Cabeçalho de aba (título grande), do Início (a marca e o nome do app) ou interno (voltar, título e
 * passo), com uma ação opcional: um botão redondo nas abas, só o ícone nas telas internas. Os insets
 * da barra de status são da tela, com [applySystemInsets].
 *
 * Atributos: `app:headerType` (tab, screen ou brand), `app:headerTitle`, `app:headerStep`,
 * `app:headerActionIcon` e `app:headerActionLabel`.
 */
class HeaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    /** Na ordem de `app:headerType`. */
    private enum class Type { TAB, SCREEN, BRAND }

    private val binding: ViewHeaderBinding

    /** O tamanho do título no estilo do tipo; o da tela pode ser menor, para nenhuma palavra ser partida. */
    private val titleSize: Float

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

    /** Falso enquanto não há sobre o que agir. */
    var isActionVisible: Boolean
        get() = binding.headerAction.isVisible
        set(value) {
            binding.headerAction.isVisible = value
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
        titleSize = binding.headerTitle.textSize
    }

    fun setOnBackClickListener(listener: () -> Unit) {
        binding.headerBack.setOnClickListener { listener() }
    }

    fun setAction(icon: Drawable, description: CharSequence) {
        binding.headerAction.setImageDrawable(icon)
        binding.headerAction.contentDescription = description
        binding.headerAction.isVisible = true
    }

    fun setOnActionClickListener(listener: () -> Unit) {
        binding.headerAction.setOnClickListener { listener() }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val title = binding.headerTitle
        // O título ocupa a sobra da linha: a largura dele não depende do tamanho da letra.
        val previousSize = title.textSize
        title.fitWords(titleSize, title.measuredWidth)
        if (title.textSize == previousSize) return
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun applyType(type: Type) {
        binding.headerBack.isVisible = type == Type.SCREEN
        binding.headerMark.isVisible = type == Type.BRAND
        TextViewCompat.setTextAppearance(
            binding.headerTitle,
            when (type) {
                Type.TAB -> R.style.TextAppearance_TanqueCerto_HeaderTab
                Type.SCREEN -> R.style.TextAppearance_TanqueCerto_HeaderScreen
                Type.BRAND -> R.style.TextAppearance_TanqueCerto_HeaderBrand
            }
        )
        val side = resources.getDimensionPixelSize(
            if (type == Type.SCREEN) R.dimen.ds_header_side_screen else R.dimen.screen_margin
        )
        setPaddingRelative(side, 0, side, 0)
        if (type != Type.SCREEN) roundAction()
    }

    private fun roundAction() = with(binding.headerAction) {
        setBackgroundResource(R.drawable.bg_ds_header_button)
        foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_round)
        imageTintList =
            ColorStateList.valueOf(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface))
    }
}
