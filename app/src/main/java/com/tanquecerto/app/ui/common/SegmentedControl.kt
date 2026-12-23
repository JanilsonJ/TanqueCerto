package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.ArrayRes
import androidx.annotation.DrawableRes
import androidx.core.content.res.use
import androidx.core.content.withStyledAttributes
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePaddingRelative
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewSegmentedOptionBinding

/**
 * Seletor de 2 a 4 opções curtas, com ou sem ícone. Quando não cabem lado a lado, elas se empilham em
 * vez de cortar. [selectedIndex] fora da lista, como -1, deixa todas desmarcadas.
 *
 * Não guarda a seleção ao recriar a tela: quem manda é o estado de quem usa, via [selectedIndex].
 * Atributos: `app:segmentOptions` (string-array), `app:segmentIcons` (array de drawables, na mesma
 * ordem) e `app:selectedSegment`.
 */
class SegmentedControl @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : EqualColumnsLayout(context, attrs) {

    private val segments = mutableListOf<ViewSegmentedOptionBinding>()

    /** Só dispara quando a pessoa muda a opção; mudar pelo código não avisa. */
    var onSelectionChange: ((Int) -> Unit)? = null

    var selectedIndex = 0
        set(value) {
            field = value
            renderSelection()
        }

    init {
        setBackgroundResource(R.drawable.bg_ds_segmented_track)
        val padding = resources.getDimensionPixelSize(R.dimen.ds_segmented_padding)
        setPadding(padding, padding, padding, padding)
        ViewCompat.setAccessibilityDelegate(this, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setCollectionInfo(
                    AccessibilityNodeInfoCompat.CollectionInfoCompat.obtain(
                        1,
                        childCount,
                        false,
                        AccessibilityNodeInfoCompat.CollectionInfoCompat.SELECTION_MODE_SINGLE
                    )
                )
            }
        })
        context.withStyledAttributes(attrs, R.styleable.SegmentedControl) {
            val icons = getResourceId(R.styleable.SegmentedControl_segmentIcons, 0)
            getTextArray(R.styleable.SegmentedControl_segmentOptions)
                ?.let { setOptions(it.toList(), if (icons == 0) null else drawablesOf(icons)) }
            selectedIndex = getInt(R.styleable.SegmentedControl_selectedSegment, 0)
        }
    }

    /** @param icons um drawable por opção, na mesma ordem; nulo quando não há ícones. */
    fun setOptions(options: List<CharSequence>, icons: List<Int>? = null) {
        require(options.size in MIN_OPTIONS..MAX_OPTIONS) { "O seletor aceita de 2 a 4 opções" }
        require(icons == null || icons.size == options.size) { "Cada opção precisa do seu ícone" }
        removeAllViews()
        segments.clear()
        val inflater = LayoutInflater.from(context)
        options.forEachIndexed { index, label ->
            val segment = ViewSegmentedOptionBinding.inflate(inflater, this, false)
            segment.segmentLabel.text = label
            icons?.let { showIcon(segment, it[index]) }
            segment.root.isEnabled = isEnabled
            segment.root.setOnClickListener {
                if (index != selectedIndex) {
                    selectedIndex = index
                    onSelectionChange?.invoke(index)
                }
            }
            ViewCompat.setAccessibilityDelegate(segment.root, OptionDelegate(index))
            segments += segment
            addView(segment.root)
        }
        renderSelection()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        segments.forEach { it.root.isEnabled = enabled }
    }

    private fun showIcon(segment: ViewSegmentedOptionBinding, @DrawableRes icon: Int) {
        segment.segmentIcon.setImageResource(icon)
        segment.segmentIcon.isVisible = true
        // O ícone toma parte da largura: com menos respiro, três opções ainda cabem lado a lado no menu.
        val side = resources.getDimensionPixelSize(R.dimen.ds_segment_padding_with_icon)
        segment.root.updatePaddingRelative(start = side, end = side)
    }

    private fun drawablesOf(@ArrayRes array: Int): List<Int> =
        resources.obtainTypedArray(array).use { icons -> List(icons.length()) { icons.getResourceId(it, 0) } }

    private fun renderSelection() {
        segments.forEachIndexed { index, segment ->
            val selected = index == selectedIndex
            segment.root.isSelected = selected
            TextViewCompat.setTextAppearance(
                segment.segmentLabel,
                if (selected) R.style.TextAppearance_TanqueCerto_Segment_Selected
                else R.style.TextAppearance_TanqueCerto_Segment
            )
            segment.segmentIcon.imageTintList = segment.segmentLabel.textColors
        }
    }

    private inner class OptionDelegate(private val index: Int) : AccessibilityDelegateCompat() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = android.widget.RadioButton::class.java.name
            info.isCheckable = true
            info.isChecked = host.isSelected
            info.setCollectionItemInfo(
                AccessibilityNodeInfoCompat.CollectionItemInfoCompat.obtain(0, 1, index, 1, false, host.isSelected)
            )
        }
    }

    private companion object {
        const val MIN_OPTIONS = 2
        const val MAX_OPTIONS = 4
    }
}
