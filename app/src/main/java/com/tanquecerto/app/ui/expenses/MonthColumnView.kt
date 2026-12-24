package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.graphics.Canvas
import android.view.Gravity
import android.widget.Button
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.Formatters
import kotlin.math.roundToInt

/** Um mês do gráfico: a barra e, embaixo, o nome. A coluna inteira é tocável. */
internal class MonthColumnView(context: Context) : AppCompatTextView(context) {

    private val bar = requireNotNull(AppCompatResources.getDrawable(context, R.drawable.expenses_bar))
    private val barWidth = resources.getDimensionPixelSize(R.dimen.expenses_bar_width)
    private val minBarHeight = resources.getDimensionPixelSize(R.dimen.expenses_bar_min_height)
    private val plotHeight = resources.getDimensionPixelSize(R.dimen.expenses_chart_plot_height)

    /** De 0 a 1; nula sem registro. */
    private var barShare: Float? = null

    init {
        gravity = Gravity.CENTER_HORIZONTAL
        setBackgroundResource(R.drawable.bg_ds_row)
        foreground = AppCompatResources.getDrawable(context, R.drawable.bg_ds_focus_control)
        defaultFocusHighlightEnabled = false
        setPadding(0, plotHeight + resources.getDimensionPixelSize(R.dimen.expenses_month_gap), 0, 0)
        TextViewCompat.setTextAppearance(this, R.style.TextAppearance_TanqueCerto_ExpensesMonth)
    }

    /** @param share a altura da barra, de 0 a 1; nula sem registro. */
    fun show(item: MonthBar, share: Float?, onClick: () -> Unit) {
        text = Formatters.shortMonth(item.month)
        contentDescription = context.spokenMonth(item)
        if (barShare != share) {
            barShare = share
            invalidate()
        }
        val hasRefuels = item.netCents != null
        setOnClickListener(if (hasRefuels) OnClickListener { onClick() } else null)
        isClickable = hasRefuels
        isFocusable = hasRefuels
    }

    override fun setSelected(selected: Boolean) {
        if (selected == isSelected) return
        super.setSelected(selected)
        TextViewCompat.setTextAppearance(
            this,
            if (selected) R.style.TextAppearance_TanqueCerto_ExpensesMonth_Selected
            else R.style.TextAppearance_TanqueCerto_ExpensesMonth
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val share = barShare ?: return
        val height = (plotHeight * share).roundToInt().coerceAtLeast(minBarHeight)
        val left = (width - barWidth) / 2
        bar.state = drawableState
        bar.setBounds(left, plotHeight - height, left + barWidth, plotHeight)
        bar.draw(canvas)
    }

    override fun getAccessibilityClassName(): CharSequence =
        if (isClickable) Button::class.java.name else super.getAccessibilityClassName()
}
