package com.tanquecerto.app.ui.main

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.doOnLayout
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewTabBinding
import kotlin.math.min
import kotlin.math.roundToInt

/** As abas do app, na ordem em que aparecem. */
enum class Tab(val label: Int, val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_home),
    EXPENSES(R.string.tab_expenses, R.drawable.ic_receipt),
    GARAGE(R.string.tab_garage, R.drawable.ic_garage),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings)
}

/**
 * Barra de navegação flutuante: largura de cada aba conforme o nome, nome sempre visível e um
 * bloco cheio que desliza até a aba atual.
 */
class FloatingTabBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    var onSelect: (Tab) -> Unit = {}
    var onReselect: (Tab) -> Unit = {}

    var selected: Tab = Tab.HOME
        private set

    private val indicator = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@FloatingTabBar, com.google.android.material.R.attr.colorPrimary)
    }
    private val selectedColor =
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary)
    private val idleColor =
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant)

    private var indicatorLeft = 0f
    private var indicatorRight = 0f
    private var animator: ValueAnimator? = null

    private val tabs: Map<Tab, ViewTabBinding> = Tab.entries.associateWith(::createTab)

    private val fit = tabFit()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setWillNotDraw(false)
        ViewCompat.setAccessibilityDelegate(this, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setCollectionInfo(
                    AccessibilityNodeInfoCompat.CollectionInfoCompat.obtain(1, Tab.entries.size, false)
                )
            }
        })
        applySelection()
    }

    /** Marca a aba sem avisar os ouvintes; quem chama já está trocando o conteúdo. */
    fun select(tab: Tab, animate: Boolean) {
        if (tab == selected) return
        selected = tab
        applySelection()
        moveIndicator(animate && ValueAnimator.areAnimatorsEnabled() && isLaidOut)
    }

    // LinearLayout ignora android:maxWidth: sem isto a barra atravessa a tela deitada ou o tablet.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = context.cappedWidthSpec(widthMeasureSpec)
        fitTabs(MeasureSpec.getSize(width) - paddingLeft - paddingRight)
        super.onMeasure(width, heightMeasureSpec)
    }

    /** Os nomes são medidos no peso da aba atual, o mais largo, para o encaixe não mudar ao trocar de aba. */
    private fun tabFit(): TabFit {
        val density = resources.displayMetrics.density
        val scaled = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, LABEL_SP, resources.displayMetrics)
        val largest = min(scaled, LABEL_MAX_DP * density)
        val paint = TextPaint(tabs.values.first().tabLabel.paint).apply {
            typeface = typefaceOf(WEIGHT_SELECTED)
            textSize = largest
        }
        return TabFit(
            labelWidths = tabs.values.map { paint.measureText(it.tabLabel.text.toString()) },
            // Quem usa fonte menor que a normal já tem nomes abaixo do mínimo do desenho.
            sizes = min(LABEL_SP * density, largest)..largest,
            minTabWidth = resources.getDimensionPixelSize(R.dimen.touch_target),
            iconWidth = resources.getDimensionPixelSize(R.dimen.tab_icon),
            paddings = resources.getDimensionPixelSize(R.dimen.tab_padding_min)..
                resources.getDimensionPixelSize(R.dimen.tab_padding)
        )
    }

    private fun fitTabs(available: Int) {
        val (size, padding) = fit.within(available)
        tabs.values.forEach {
            if (it.tabLabel.textSize != size) it.tabLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
            if (it.root.paddingLeft != padding) it.root.setPadding(padding, 0, padding, 0)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (animator?.isRunning != true) moveIndicator(animate = false)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val view = tabs.getValue(selected).root
        val radius = view.height / 2f
        canvas.drawRoundRect(
            indicatorLeft, view.top.toFloat(), indicatorRight, view.bottom.toFloat(), radius, radius, indicator
        )
    }

    private fun createTab(tab: Tab): ViewTabBinding {
        val binding = ViewTabBinding.inflate(LayoutInflater.from(context), this, false)
        binding.tabIcon.setImageResource(tab.icon)
        binding.tabLabel.setText(tab.label)
        binding.root.setOnClickListener {
            if (tab == selected) {
                onReselect(tab)
            } else {
                select(tab, animate = true)
                onSelect(tab)
            }
        }
        ViewCompat.setAccessibilityDelegate(binding.root, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.roleDescription = context.getString(R.string.tab_role)
                info.setCollectionItemInfo(
                    AccessibilityNodeInfoCompat.CollectionItemInfoCompat.obtain(
                        0, 1, tab.ordinal, 1, false, tab == selected
                    )
                )
            }
        })
        addView(binding.root)
        return binding
    }

    private fun applySelection() {
        tabs.forEach { (tab, binding) ->
            val isSelected = tab == selected
            binding.root.isSelected = isSelected
            val color = if (isSelected) selectedColor else idleColor
            binding.tabIcon.setColorFilter(color)
            binding.tabLabel.setTextColor(color)
            binding.tabLabel.typeface = typefaceOf(if (isSelected) WEIGHT_SELECTED else WEIGHT_IDLE)
        }
    }

    private fun typefaceOf(weight: Int): Typeface {
        val family = resources.getFont(R.font.figtree)
        // Antes do Android 9 não há peso numérico: a aba atual usa o negrito.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(family, weight, false)
        } else {
            Typeface.create(family, if (weight >= WEIGHT_SELECTED) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun moveIndicator(animate: Boolean) {
        animator?.cancel()
        val target = tabs.getValue(selected).root
        if (!animate) {
            // Recém-selecionada antes do primeiro layout, a aba ainda não tem posição.
            doOnLayout {
                indicatorLeft = target.left.toFloat()
                indicatorRight = target.right.toFloat()
                invalidate()
            }
            return
        }
        val fromLeft = indicatorLeft
        val fromRight = indicatorRight
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SLIDE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val fraction = it.animatedValue as Float
                indicatorLeft = fromLeft + (target.left - fromLeft) * fraction
                indicatorRight = fromRight + (target.right - fromRight) * fraction
                indicatorLeft = indicatorLeft.roundToInt().toFloat()
                invalidate()
            }
            start()
        }
    }

    private companion object {
        const val LABEL_SP = 13f

        /** O nome para de crescer com a fonte aqui, para as abas caberem em 360 dp. */
        const val LABEL_MAX_DP = 15f
        const val WEIGHT_IDLE = 600
        const val WEIGHT_SELECTED = 800
        const val SLIDE_MS = 200L
    }
}
