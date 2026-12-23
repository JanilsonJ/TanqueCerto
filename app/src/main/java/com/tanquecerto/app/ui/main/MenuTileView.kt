package com.tanquecerto.app.ui.main

import android.animation.AnimatorInflater
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.Button
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.MenuTileBinding
import com.tanquecerto.app.ui.common.RequiredWidth
import com.tanquecerto.app.ui.common.widestWord
import kotlin.math.ceil

/** Atalho do menu: ícone em cima e nome embaixo, em quantas linhas precisar. */
class MenuTileView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs), RequiredWidth {

    private val binding: MenuTileBinding

    var label: CharSequence
        get() = binding.tileLabel.text
        set(value) {
            binding.tileLabel.text = value
        }

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.menu_tile, this)
        binding = MenuTileBinding.bind(this)
        val padding = resources.getDimensionPixelSize(R.dimen.menu_tile_padding)
        setPadding(padding, padding, padding, padding)
        setBackgroundResource(R.drawable.menu_tile)
        foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_control)
        defaultFocusHighlightEnabled = false
        stateListAnimator = AnimatorInflater.loadStateListAnimator(context, R.animator.ds_enabled_alpha)
        isFocusable = true
    }

    fun setIcon(@DrawableRes icon: Int) = binding.tileIcon.setImageResource(icon)

    /** O nome quebra entre palavras, mas nunca dentro de uma. */
    override fun requiredWidth(): Int = ceil(binding.tileLabel.widestWord()).toInt() + paddingLeft + paddingRight

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
}
