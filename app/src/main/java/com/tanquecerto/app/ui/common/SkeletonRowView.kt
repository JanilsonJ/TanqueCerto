package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.core.content.withStyledAttributes
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewSkeletonRowBinding

/**
 * Linha de skeleton com a mesma caixa da [ListRowView]. Usar dentro de [ListCardView].
 *
 * Atributos: `app:skeletonIcon`, `app:skeletonCaption`, `app:skeletonTrailing` (none, square ou
 * switch) e `app:skeletonTitleWidth`.
 */
class SkeletonRowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private enum class Trailing { NONE, SQUARE, SWITCH }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_skeleton_row, this)
        val binding = ViewSkeletonRowBinding.bind(this)
        minimumHeight = resources.getDimensionPixelSize(R.dimen.ds_row_min_height)
        val horizontal = resources.getDimensionPixelSize(R.dimen.ds_row_padding_horizontal)
        val vertical = resources.getDimensionPixelSize(R.dimen.ds_row_padding_vertical)
        setPadding(horizontal, vertical, horizontal, vertical)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        context.withStyledAttributes(attrs, R.styleable.SkeletonRowView) {
            binding.skeletonRowIcon.isVisible = getBoolean(R.styleable.SkeletonRowView_skeletonIcon, false)
            binding.skeletonRowCaptionLine.isVisible = getBoolean(R.styleable.SkeletonRowView_skeletonCaption, false)
            val trailing = Trailing.entries[
                getInt(R.styleable.SkeletonRowView_skeletonTrailing, Trailing.NONE.ordinal)
            ]
            binding.skeletonRowSquare.isVisible = trailing == Trailing.SQUARE
            binding.skeletonRowSwitch.isVisible = trailing == Trailing.SWITCH
            val titleWidth = getDimensionPixelSize(R.styleable.SkeletonRowView_skeletonTitleWidth, 0)
            if (titleWidth > 0) binding.skeletonRowTitle.updateLayoutParams { width = titleWidth }
        }
    }
}
