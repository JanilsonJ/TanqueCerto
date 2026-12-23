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
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import androidx.core.graphics.ColorUtils
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewTabBinding
import kotlin.math.min

/** As abas do app, na ordem em que aparecem. */
enum class Tab(val label: Int, val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_home),
    EXPENSES(R.string.tab_expenses, R.drawable.ic_receipt),
    GARAGE(R.string.tab_garage, R.drawable.ic_garage);

    companion object {
        /** A aba guardada em [name]. Uma versão anterior pode ter guardado uma que não existe mais. */
        fun named(name: String?): Tab = entries.firstOrNull { it.name == name } ?: HOME
    }
}

/**
 * Barra de navegação flutuante: abas de largura igual, nome sempre visível e um bloco cheio que
 * estica até a aba atual, porque a borda da frente chega antes da outra.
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

    private var block = TabBlock(0f, 0f)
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
        markSelection()
        tabs.forEach { (tab, binding) -> binding.tint(colorOf(tab)) }
    }

    /** Marca a aba sem avisar os ouvintes; quem chama já está trocando o conteúdo. */
    fun select(tab: Tab) {
        if (tab == selected) return
        selected = tab
        markSelection()
        animator?.cancel()
        val from = block
        val fromColors = tabs.mapValues { (_, binding) -> binding.tabLabel.currentTextColor }
        if (isLaidOut && ValueAnimator.areAnimatorsEnabled()) {
            animator = ValueAnimator.ofFloat(0f, REAR_MS.toFloat()).apply {
                duration = REAR_MS
                interpolator = LinearInterpolator()
                addUpdateListener { showSelection(it.animatedValue as Float, from, fromColors) }
                start()
            }
        } else {
            showSelection(REAR_MS.toFloat(), from, fromColors)
        }
    }

    /** Bloco e cores [elapsed] ms depois do toque, partindo de como estavam nele. */
    private fun showSelection(elapsed: Float, from: TabBlock, fromColors: Map<Tab, Int>) {
        block = from.toward(
            target = blockOf(selected),
            front = FRONT_CURVE.getInterpolation(phase(elapsed, FRONT_MS)),
            rear = REAR_CURVE.getInterpolation(phase(elapsed, REAR_MS))
        )
        val fade = phase(elapsed, COLOR_MS, COLOR_DELAY_MS)
        tabs.forEach { (tab, binding) ->
            binding.tint(ColorUtils.blendARGB(fromColors.getValue(tab), colorOf(tab), fade))
        }
        invalidate()
    }

    // LinearLayout ignora android:maxWidth: sem isto a barra atravessa a tela deitada ou o tablet.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = context.cappedWidthSpec(widthMeasureSpec)
        fitLabels((MeasureSpec.getSize(width) - paddingLeft - paddingRight) / Tab.entries.size)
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
            widestLabel = tabs.values.maxOf { paint.measureText(it.tabLabel.text.toString()) },
            // Quem usa fonte menor que a normal já tem nomes abaixo do mínimo do desenho.
            sizes = min(LABEL_SP * density, largest)..largest,
            minPadding = resources.getDimensionPixelSize(R.dimen.tab_padding_min)
        )
    }

    private fun fitLabels(tabWidth: Int) {
        val size = fit.labelSize(tabWidth)
        tabs.values.forEach {
            if (it.tabLabel.textSize != size) it.tabLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (animator?.isRunning != true) block = blockOf(selected)
    }

    override fun onDetachedFromWindow() {
        animator?.end()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val view = tabs.getValue(selected).root
        val radius = view.height / 2f
        canvas.drawRoundRect(
            block.left, view.top.toFloat(), block.right, view.bottom.toFloat(), radius, radius, indicator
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
                select(tab)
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

    private fun markSelection() {
        tabs.forEach { (tab, binding) ->
            val isSelected = tab == selected
            binding.root.isSelected = isSelected
            binding.tabLabel.typeface = typefaceOf(if (isSelected) WEIGHT_SELECTED else WEIGHT_IDLE)
        }
    }

    private fun colorOf(tab: Tab): Int = if (tab == selected) selectedColor else idleColor

    private fun ViewTabBinding.tint(color: Int) {
        tabIcon.setColorFilter(color)
        tabLabel.setTextColor(color)
    }

    private fun blockOf(tab: Tab): TabBlock =
        tabs.getValue(tab).root.let { TabBlock(it.left.toFloat(), it.right.toFloat()) }

    private fun typefaceOf(weight: Int): Typeface {
        val family = resources.getFont(R.font.figtree)
        // Antes do Android 9 não há peso numérico: a aba atual usa o negrito.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(family, weight, false)
        } else {
            Typeface.create(family, if (weight >= WEIGHT_SELECTED) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private companion object {
        const val LABEL_SP = 13f

        /** O nome para de crescer com a fonte aqui, para as abas caberem em 360 dp. */
        const val LABEL_MAX_DP = 15f
        const val WEIGHT_IDLE = 600
        const val WEIGHT_SELECTED = 800

        /** A borda do bloco do lado do destino e a do lado de origem, que é a última a parar. */
        const val FRONT_MS = 200L
        const val REAR_MS = 380L
        val FRONT_CURVE = PathInterpolator(0.2f, 0f, 0f, 1f)
        val REAR_CURVE = PathInterpolator(0.3f, 0f, 0.1f, 1f)

        const val COLOR_DELAY_MS = 40L
        const val COLOR_MS = 180L
    }
}
