package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.withStyledAttributes
import androidx.core.view.ViewCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewEmptyStateBinding

/**
 * Estado vazio, sem resultado ou de falha: ilustração, título, uma frase, um botão principal e,
 * quando houver, uma saída discreta. A ilustração é decorativa. Com fonte grande, a letra diminui até
 * nenhuma palavra ser partida.
 *
 * Atributos: `app:emptyIllustration`, `app:emptyTitle`, `app:emptyText`, `app:emptyAction`,
 * `app:emptyActionIcon`, `app:emptyActionSoft` e `app:emptySecondaryAction`.
 */
class EmptyStateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val binding: ViewEmptyStateBinding
    private val action: MaterialButton

    /** Os textos, com a letra de cada um no desenho; a da tela pode ser menor. */
    private val textSizes: Map<TextView, Float>

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        LayoutInflater.from(context).inflate(R.layout.view_empty_state, this)
        binding = ViewEmptyStateBinding.bind(this)
        val padding = resources.getDimensionPixelSize(R.dimen.screen_margin)
        setPadding(padding, padding, padding, padding)
        ViewCompat.setAccessibilityHeading(binding.emptyTitle, true)
        val values = context.obtainStyledAttributes(attrs, R.styleable.EmptyStateView)
        val soft = values.getBoolean(R.styleable.EmptyStateView_emptyActionSoft, false)
        values.recycle()
        action = if (soft) binding.emptySoftAction else binding.emptyAction
        binding.emptyAction.isVisible = !soft
        binding.emptySoftAction.isVisible = soft
        context.withStyledAttributes(attrs, R.styleable.EmptyStateView) {
            setIllustration(drawable(getResourceId(R.styleable.EmptyStateView_emptyIllustration, 0)))
            setContent(
                getText(R.styleable.EmptyStateView_emptyTitle) ?: "",
                getText(R.styleable.EmptyStateView_emptyText) ?: ""
            )
            action.text = getText(R.styleable.EmptyStateView_emptyAction)
            action.isVisible = action.isVisible && !action.text.isNullOrEmpty()
            action.icon = drawable(getResourceId(R.styleable.EmptyStateView_emptyActionIcon, 0))
            setSecondaryLabel(getText(R.styleable.EmptyStateView_emptySecondaryAction))
        }
        textSizes = children.filterIsInstance<TextView>().associateWith { it.textSize }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val inner = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        textSizes.forEach { (text, size) -> text.fitWords(size, inner) }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun setContent(title: CharSequence, text: CharSequence) {
        binding.emptyTitle.text = title
        binding.emptyText.text = text
    }

    fun setIllustration(illustration: Drawable?) {
        binding.emptyIllustration.setImageDrawable(illustration)
        binding.emptyIllustration.isVisible = illustration != null
    }

    fun setAction(label: CharSequence, onClick: () -> Unit) {
        action.text = label
        action.isVisible = true
        setOnActionClickListener(onClick)
    }

    fun setOnActionClickListener(listener: () -> Unit) {
        action.setOnClickListener { listener() }
    }

    /** Nulo esconde a saída discreta. */
    fun setSecondaryLabel(label: CharSequence?) {
        binding.emptySecondaryAction.text = label
        binding.emptySecondaryAction.isVisible = !label.isNullOrEmpty()
    }

    fun setOnSecondaryActionClickListener(listener: () -> Unit) {
        binding.emptySecondaryAction.setOnClickListener { listener() }
    }

    private fun drawable(id: Int): Drawable? = if (id == 0) null else AppCompatResources.getDrawable(context, id)
}
