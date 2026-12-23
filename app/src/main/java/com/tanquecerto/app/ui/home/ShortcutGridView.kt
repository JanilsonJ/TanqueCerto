package com.tanquecerto.app.ui.home

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.content.res.AppCompatResources
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.HomeShortcutBinding
import com.tanquecerto.app.ui.common.LayoutFit
import com.tanquecerto.app.ui.common.widestWord
import kotlin.math.ceil

private const val MAX_COLUMNS = 3

/** Quantas colunas cabem sem partir nenhuma palavra: três, duas ou uma. */
internal fun shortcutColumns(available: Int, widestTile: Int, gap: Int): Int =
    (MAX_COLUMNS downTo 2).firstOrNull { LayoutFit.columnWidth(available, it, gap) >= widestTile } ?: 1

/** Os atalhos do Início em ladrilhos iguais. Só avisa o toque: quem decide o que abrir é a tela. */
class ShortcutGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    var onShortcutClick: ((HomeShortcut) -> Unit)? = null

    private val gap = resources.getDimensionPixelSize(R.dimen.home_shortcut_gap)
    private val tiles = HomeShortcut.entries.map { shortcut ->
        ShortcutTileView(context).also { tile ->
            tile.show(shortcut)
            tile.setOnClickListener { onShortcutClick?.invoke(shortcut) }
            addView(tile)
        }
    }
    private var columns = MAX_COLUMNS

    init {
        // Dois dedos ao mesmo tempo abririam dois atalhos.
        isMotionEventSplittingEnabled = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        columns = shortcutColumns(width, tiles.maxOf(ShortcutTileView::requiredWidth), gap)
        val tileWidth = MeasureSpec.makeMeasureSpec(LayoutFit.columnWidth(width, columns, gap), MeasureSpec.EXACTLY)
        val anyHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val rows = tiles.chunked(columns)
        val content = rows.sumOf { row ->
            row.forEach { it.measure(tileWidth, anyHeight) }
            val tallest = row.maxOf { it.measuredHeight }
            val rowHeight = MeasureSpec.makeMeasureSpec(tallest, MeasureSpec.EXACTLY)
            row.forEach { it.measure(tileWidth, rowHeight) }
            tallest
        }
        setMeasuredDimension(width, resolveSize(content + gap * (rows.size - 1), heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var top = 0
        tiles.chunked(columns).forEach { row ->
            var left = 0
            val ordered = if (layoutDirection == LAYOUT_DIRECTION_RTL) row.asReversed() else row
            ordered.forEach { tile ->
                tile.layout(left, top, left + tile.measuredWidth, top + tile.measuredHeight)
                left += tile.measuredWidth + gap
            }
            top += row.first().measuredHeight + gap
        }
    }
}

/** Ícone em um quadrado e o nome embaixo, em quantas linhas precisar. */
private class ShortcutTileView(context: Context) : LinearLayout(context) {
    private val binding: HomeShortcutBinding

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        LayoutInflater.from(context).inflate(R.layout.home_shortcut, this)
        binding = HomeShortcutBinding.bind(this)
        minimumHeight = resources.getDimensionPixelSize(R.dimen.home_shortcut_min_height)
        val horizontal = resources.getDimensionPixelSize(R.dimen.home_shortcut_padding_horizontal)
        val vertical = resources.getDimensionPixelSize(R.dimen.home_shortcut_padding_vertical)
        setPadding(horizontal, vertical, horizontal, vertical)
        setBackgroundResource(R.drawable.home_shortcut)
        foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_row)
        defaultFocusHighlightEnabled = false
        isFocusable = true
    }

    fun show(shortcut: HomeShortcut) {
        binding.shortcutIcon.setImageResource(shortcut.icon)
        binding.shortcutLabel.setText(shortcut.label)
    }

    /** O nome quebra entre palavras, mas nunca dentro de uma. */
    fun requiredWidth(): Int = ceil(binding.shortcutLabel.widestWord()).toInt() + paddingLeft + paddingRight

    override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
}
