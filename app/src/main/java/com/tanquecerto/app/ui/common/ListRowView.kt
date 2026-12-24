package com.tanquecerto.app.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.Switch
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.withStyledAttributes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewListRowBinding

/**
 * Linha de lista. À direita: seta (abre tela), valor (abre gaveta), chave (muda na hora), etiqueta
 * ou nada. Com chave, a linha inteira alterna; nos outros casos o toque vem de `setOnClickListener`.
 * Com fonte grande, o valor desce e a letra diminui antes de uma palavra ser partida.
 *
 * Atributos: `app:rowIcon`, `app:rowTitle`, `app:rowSubtitle`, `app:rowTrailing`, `app:rowValue`
 * (texto do valor ou da etiqueta) e `android:checked`.
 */
class ListRowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    enum class Trailing { NONE, ARROW, VALUE, SWITCH, TAG }

    private val binding: ViewListRowBinding

    /** Só dispara quando a pessoa toca; mudar [isChecked] pelo código não avisa. */
    var onCheckedChange: ((Boolean) -> Unit)? = null

    var title: CharSequence
        get() = binding.rowTitle.text
        set(value) {
            binding.rowTitle.text = value
        }

    var subtitle: CharSequence?
        get() = binding.rowSubtitle.text.takeIf { it.isNotEmpty() }
        set(value) {
            binding.rowSubtitle.text = value
            binding.rowSubtitle.isVisible = !value.isNullOrEmpty()
        }

    var value: CharSequence?
        get() = endText
        set(value) {
            endText = value
            renderTrailing()
        }

    var trailing = Trailing.NONE
        set(value) {
            field = value
            isClickable = value == Trailing.SWITCH || hasOnClickListeners()
            isFocusable = isClickable
            renderTrailing()
        }

    var isChecked: Boolean
        get() = binding.rowSwitch.isChecked
        set(value) {
            binding.rowSwitch.isChecked = value
        }

    private var endText: CharSequence? = null

    init {
        orientation = HORIZONTAL
        LayoutInflater.from(context).inflate(R.layout.view_list_row, this)
        binding = ViewListRowBinding.bind(this)
        gravity = android.view.Gravity.CENTER_VERTICAL
        minimumHeight = resources.getDimensionPixelSize(R.dimen.ds_row_min_height)
        val horizontal = resources.getDimensionPixelSize(R.dimen.ds_row_padding_horizontal)
        val vertical = resources.getDimensionPixelSize(R.dimen.ds_row_padding_vertical)
        setPadding(horizontal, vertical, horizontal, vertical)
        setBackgroundResource(R.drawable.bg_ds_row)
        foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_row)
        // Linha sem ação também é lida como um bloco só.
        ViewCompat.setScreenReaderFocusable(this, true)
        defaultFocusHighlightEnabled = false
        stateListAnimator = android.animation.AnimatorInflater.loadStateListAnimator(context, R.animator.ds_enabled_alpha)
        context.withStyledAttributes(attrs, R.styleable.ListRowView) {
            title = getText(R.styleable.ListRowView_rowTitle) ?: ""
            subtitle = getText(R.styleable.ListRowView_rowSubtitle)
            endText = getText(R.styleable.ListRowView_rowValue)
            getResourceId(R.styleable.ListRowView_rowIcon, 0).takeIf { it != 0 }
                ?.let { setIcon(AppCompatResources.getDrawable(context, it)) }
            trailing = Trailing.entries[getInt(R.styleable.ListRowView_rowTrailing, Trailing.NONE.ordinal)]
            isChecked = getBoolean(R.styleable.ListRowView_android_checked, false)
        }
    }

    /**
     * @param tinted verdadeiro para ícones de traço, na cor da marca; falso para o ícone real de um
     * app, maior e sem cor.
     */
    fun setIcon(icon: Drawable?, tinted: Boolean = true) {
        binding.rowIcon.isVisible = icon != null
        binding.rowIcon.setImageDrawable(icon)
        binding.rowIcon.imageTintList = if (tinted) {
            ColorStateList.valueOf(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary))
        } else {
            null
        }
        val size = resources.getDimensionPixelSize(if (tinted) R.dimen.ds_icon else R.dimen.ds_app_icon)
        binding.rowIcon.updateLayoutParams {
            width = size
            height = size
        }
    }

    override fun performClick(): Boolean {
        if (trailing == Trailing.SWITCH) {
            binding.rowSwitch.toggle()
            onCheckedChange?.invoke(binding.rowSwitch.isChecked)
        }
        // Depois de alternar, para o evento de acessibilidade já levar o estado novo.
        val handled = super.performClick()
        return handled || trailing == Trailing.SWITCH
    }

    override fun setOnClickListener(listener: OnClickListener?) {
        super.setOnClickListener(listener)
        isClickable = listener != null || trailing == Trailing.SWITCH
        isFocusable = isClickable
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        binding.rowSwitch.isEnabled = enabled
    }

    override fun getAccessibilityClassName(): CharSequence = when {
        trailing == Trailing.SWITCH -> Switch::class.java.name
        isClickable -> android.widget.Button::class.java.name
        else -> super.getAccessibilityClassName()
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (trailing == Trailing.SWITCH) {
            info.isCheckable = true
            @Suppress("DEPRECATION")
            info.isChecked = binding.rowSwitch.isChecked
        }
    }

    private fun renderTrailing() {
        binding.rowArrow.isVisible = trailing == Trailing.ARROW
        binding.rowSwitch.isVisible = trailing == Trailing.SWITCH
        binding.rowValue.isVisible = trailing == Trailing.VALUE && !endText.isNullOrEmpty()
        binding.rowValue.text = endText
        val tag = trailing == Trailing.TAG && !endText.isNullOrEmpty()
        binding.rowTag.isVisible = tag
        binding.rowTag.text = endText
        binding.rowEnd.isVisible = binding.rowValue.isVisible || tag
    }
}
