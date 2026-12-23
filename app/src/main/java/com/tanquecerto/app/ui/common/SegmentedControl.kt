package com.tanquecerto.app.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.content.withStyledAttributes
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.children
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R

/**
 * Seletor de 2 a 4 opções curtas. Quando não cabem lado a lado, elas se empilham em vez de cortar.
 * [selectedIndex] fora da lista, como -1, deixa todas desmarcadas.
 *
 * Não guarda a seleção ao recriar a tela: quem manda é o estado de quem usa, via [selectedIndex].
 * Atributos: `app:segmentOptions` (string-array) e `app:selectedSegment`.
 */
class SegmentedControl @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : EqualColumnsLayout(context, attrs) {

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
            getTextArray(R.styleable.SegmentedControl_segmentOptions)?.let { setOptions(it.toList()) }
            selectedIndex = getInt(R.styleable.SegmentedControl_selectedSegment, 0)
        }
    }

    fun setOptions(options: List<CharSequence>) {
        require(options.size in MIN_OPTIONS..MAX_OPTIONS) { "O seletor aceita de 2 a 4 opções" }
        removeAllViews()
        val inflater = LayoutInflater.from(context)
        options.forEachIndexed { index, label ->
            val option = inflater.inflate(R.layout.view_segmented_option, this, false) as TextView
            option.text = label
            option.isEnabled = isEnabled
            option.setOnClickListener {
                if (index != selectedIndex) {
                    selectedIndex = index
                    onSelectionChange?.invoke(index)
                }
            }
            ViewCompat.setAccessibilityDelegate(option, OptionDelegate(index))
            addView(option)
        }
        renderSelection()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        children.forEach { it.isEnabled = enabled }
    }

    private fun renderSelection() {
        children.forEachIndexed { index, child ->
            val selected = index == selectedIndex
            child.isSelected = selected
            TextViewCompat.setTextAppearance(
                child as TextView,
                if (selected) R.style.TextAppearance_TanqueCerto_Segment_Selected
                else R.style.TextAppearance_TanqueCerto_Segment
            )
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
