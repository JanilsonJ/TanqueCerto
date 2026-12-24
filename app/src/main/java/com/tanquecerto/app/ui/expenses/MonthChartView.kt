package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.Parcelable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.os.BundleCompat
import androidx.core.view.children
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ExpensesMonthChartBinding
import com.tanquecerto.app.ui.common.Formatters
import java.time.YearMonth
import kotlin.math.ceil

/**
 * Uma coluna por mês, que rola para o lado quando não cabem todas, e a média tracejada por trás das
 * barras. Abre no fim. A posição é guardada em colunas a partir do fim, e por isso vale em qualquer
 * largura; quando o mês escolhido muda, a coluna dele aparece.
 */
class MonthChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    var onMonthClick: ((YearMonth) -> Unit)? = null

    private val views = ExpensesMonthChartBinding.inflate(LayoutInflater.from(context), this)
    private val columns get() = views.columns.children.filterIsInstance<MonthColumnView>()

    private var chart: MonthChart? = null
    private var columnWidth = 0

    /** Quantas colunas há depois da última visível; nula até o primeiro layout com meses. */
    private var fromEnd: Float? = null

    /** O mês escolhido que já apareceu; se o atual é outro, falta rolar até ele. */
    private var revealedMonth: YearMonth? = null

    /** Mudar o tamanho também rola: só a rolagem da pessoa muda [fromEnd]. */
    private var arranging = false

    private val plotHeight = resources.getDimensionPixelSize(R.dimen.expenses_chart_plot_height)
    private val labelGap = resources.getDimensionPixelSize(R.dimen.expenses_average_gap)
    private val nameGap = resources.getDimensionPixelSize(R.dimen.expenses_month_side_gap)
    private val touchTarget = resources.getDimensionPixelSize(R.dimen.touch_target)

    /** Com a letra do mês escolhido, a mais larga: escolher outro não muda a largura das colunas. */
    private val namePaint = AppCompatTextView(context).also {
        TextViewCompat.setTextAppearance(it, R.style.TextAppearance_TanqueCerto_ExpensesMonth_Selected)
    }.paint

    // O mesmo traço da média no gráfico de preço.
    private val averageLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.getDimension(R.dimen.history_chart_average)
        color = MaterialColors.getColor(this@MonthChartView, com.google.android.material.R.attr.colorOutline)
        pathEffect = DashPathEffect(
            floatArrayOf(
                resources.getDimension(R.dimen.history_chart_dash),
                resources.getDimension(R.dimen.history_chart_dash_gap)
            ),
            0f
        )
    }
    private val averagePath = Path()

    init {
        // O tempo corre da esquerda para a direita em qualquer idioma do celular.
        layoutDirection = LAYOUT_DIRECTION_LTR
        views.scroll.setOnScrollChangeListener { _, x, _, _, _ ->
            if (!arranging && columnWidth > 0) fromEnd = (scrollRange() - x).toFloat() / columnWidth
        }
    }

    fun show(chart: MonthChart) {
        val previous = this.chart
        this.chart = chart
        if (chart.bars != previous?.bars) showBars(chart)
        // Com outros meses, a coluna escolhida mudou de lugar.
        if (previous != null && chart.bars != previous.bars) revealedMonth = null
        columns.forEachIndexed { index, column -> column.isSelected = chart.bars[index].month == chart.selected }
        val average = chart.averageCents?.let(Formatters::wholeReais)
        views.average.isVisible = average != null
        if (average != null) {
            views.average.text = context.getString(R.string.expenses_average, average)
            views.average.contentDescription = context.getString(R.string.expenses_average_spoken, average)
        }
        requestLayout()
        invalidate()
    }

    /** As colunas são reaproveitadas: recriar tiraria delas o foco do leitor de tela. */
    private fun showBars(chart: MonthChart) {
        val extra = views.columns.childCount - chart.bars.size
        if (extra > 0) views.columns.removeViews(chart.bars.size, extra)
        repeat(-extra) {
            views.columns.addView(
                MonthColumnView(context),
                LinearLayout.LayoutParams(columnWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
            )
        }
        columns.forEachIndexed { index, column ->
            val bar = chart.bars[index]
            column.show(bar, bar.netCents?.let(chart::heightOf)) { onMonthClick?.invoke(bar.month) }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val anyHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val chart = chart
        if (chart == null) {
            setMeasuredDimension(width, resolveSize(0, heightMeasureSpec))
            return
        }
        views.average.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), anyHeight)
        setColumnWidth(monthColumnWidth(width, chart.bars.size, minColumnWidth(chart)))
        views.scroll.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), anyHeight)
        setMeasuredDimension(width, resolveSize(labelBand(chart) + views.scroll.measuredHeight, heightMeasureSpec))
    }

    /** O nome do mês não é partido, e a coluna continua fácil de tocar. */
    private fun minColumnWidth(chart: MonthChart): Int {
        val widestName = chart.bars.maxOf { namePaint.measureText(Formatters.shortMonth(it.month)) }
        return maxOf(touchTarget, ceil(widestName).toInt() + nameGap)
    }

    private fun setColumnWidth(width: Int) {
        columnWidth = width
        columns.filter { it.layoutParams.width != width }.forEach {
            it.layoutParams.width = width
            it.forceLayout()
            views.columns.forceLayout()
            views.scroll.forceLayout()
        }
    }

    /** O nome da média fica acima da maior barra, e nunca por cima de uma: aqui, o que falta de folga. */
    private fun labelBand(chart: MonthChart): Int =
        if (views.average.isGone) 0
        else (views.average.measuredHeight + labelGap - headroom(chart)).coerceAtLeast(0)

    /** O vão entre o topo da escala e a maior barra. */
    private fun headroom(chart: MonthChart): Int = (plotHeight * (1 - chart.tallest)).toInt()

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val chart = chart ?: return
        val width = r - l
        val band = labelBand(chart)
        if (!views.average.isGone) {
            val bottom = band + headroom(chart) - labelGap
            views.average.layout(
                width - views.average.measuredWidth, bottom - views.average.measuredHeight, width, bottom
            )
        }
        arranging = true
        views.scroll.layout(0, band, width, band + views.scroll.measuredHeight)
        val range = scrollRange()
        var x = scrollFromEnd(fromEnd ?: 0f, columnWidth, range)
        if (chart.selected != revealedMonth) {
            val index = chart.bars.indexOfFirst { it.month == chart.selected }
            x = scrollToReveal(x, index * columnWidth, (index + 1) * columnWidth, width)
            revealedMonth = chart.selected
        }
        views.scroll.scrollTo(x, 0)
        fromEnd = (range - x).toFloat() / columnWidth
        arranging = false
    }

    private fun scrollRange(): Int = (columnWidth * views.columns.childCount - views.scroll.width).coerceAtLeast(0)

    override fun dispatchDraw(canvas: Canvas) {
        chart?.let { drawAverage(canvas, it) }
        super.dispatchDraw(canvas)
    }

    private fun drawAverage(canvas: Canvas, chart: MonthChart) {
        val average = chart.averageCents ?: return
        val y = labelBand(chart) + plotHeight * (1 - chart.heightOf(average))
        // Em caminho: antes do Android 9, drawLine ignora o tracejado.
        averagePath.rewind()
        averagePath.moveTo(0f, y)
        averagePath.lineTo(width.toFloat(), y)
        canvas.drawPath(averagePath, averageLine)
    }

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(KEY_SUPER, super.onSaveInstanceState())
        fromEnd?.let { putFloat(KEY_FROM_END, it) }
        putSerializable(KEY_MONTH, revealedMonth)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(BundleCompat.getParcelable(state, KEY_SUPER, Parcelable::class.java))
        if (state.containsKey(KEY_FROM_END)) fromEnd = state.getFloat(KEY_FROM_END)
        revealedMonth = BundleCompat.getSerializable(state, KEY_MONTH, YearMonth::class.java)
    }

    private companion object {
        const val KEY_SUPER = "super"
        const val KEY_FROM_END = "fromEnd"
        const val KEY_MONTH = "month"
    }
}
