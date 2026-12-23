package com.tanquecerto.app.ui.history

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import androidx.annotation.AttrRes
import androidx.annotation.DimenRes
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.widget.TextViewCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.ui.common.Formatters
import kotlin.math.ceil

/**
 * Linha do preço no tempo, com a grade, os valores à direita, os meses embaixo, a média tracejada e o
 * último ponto marcado. Cresce com a fonte. Quem usa dá o resumo ao leitor de tela, no
 * `contentDescription`.
 */
class PriceChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var chart: PriceChart? = null
        set(value) {
            if (value == field) return
            field = value
            axisLabels = value?.axis.orEmpty().map(Formatters::priceValue)
            monthLabels = value?.months.orEmpty().map { Formatters.shortMonth(it.month) }
            requestLayout()
            invalidate()
        }

    private var axisLabels: List<String> = emptyList()
    private var monthLabels: List<String> = emptyList()

    private val surface = color(com.google.android.material.R.attr.colorSurface)
    private val brand = color(androidx.appcompat.R.attr.colorPrimary)

    private val grid = stroke(R.dimen.history_chart_grid, com.google.android.material.R.attr.colorOutlineVariant)
    private val average = stroke(R.dimen.history_chart_average, com.google.android.material.R.attr.colorOutline).apply {
        pathEffect = DashPathEffect(
            floatArrayOf(dimen(R.dimen.history_chart_dash), dimen(R.dimen.history_chart_dash_gap)), 0f
        )
    }
    private val line = stroke(R.dimen.history_chart_line, androidx.appcompat.R.attr.colorPrimary).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = labelPaint()

    private val labelDescent = label.fontMetrics.descent
    private val labelHeight = labelDescent - label.fontMetrics.ascent
    private val labelGap = dimen(R.dimen.history_chart_label_gap)
    private val monthGap = dimen(R.dimen.history_chart_month_gap)
    private val dotRadius = dimen(R.dimen.history_chart_dot)
    private val ringRadius = dotRadius + dimen(R.dimen.history_chart_ring)

    /** Metade do nome do valor de cima, ou do último ponto, fica acima da grade. */
    private val plotTop = maxOf(labelHeight / 2, ringRadius)

    private val path = Path()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = plotTop + plotHeight() + maxOf(monthGap, ringRadius) + labelHeight
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(ceil(height).toInt(), heightMeasureSpec)
        )
    }

    /** Com fonte grande, a grade abre para um valor não ficar por cima do outro. */
    private fun plotHeight(): Float =
        maxOf(dimen(R.dimen.history_chart_plot_height), labelHeight * (axisLabels.size - 1))

    override fun onDraw(canvas: Canvas) {
        val chart = chart ?: return
        val plotRight = width - axisLabels.maxOf(label::measureText) - labelGap
        val plotBottom = plotTop + plotHeight()
        drawGrid(canvas, chart, plotRight, plotBottom)
        drawAverage(canvas, chart, plotRight, plotBottom)
        drawPrices(canvas, chart, plotRight, plotBottom)
        drawMonths(canvas, chart, plotRight)
    }

    private fun yOf(chart: PriceChart, price: PricePerLiter, plotBottom: Float): Float =
        plotBottom - chart.heightOf(price) * (plotBottom - plotTop)

    private fun drawGrid(canvas: Canvas, chart: PriceChart, plotRight: Float, plotBottom: Float) {
        chart.axis.forEachIndexed { index, value ->
            val y = yOf(chart, value, plotBottom)
            canvas.drawLine(0f, y, plotRight, y, grid)
            val text = axisLabels[index]
            canvas.drawText(text, width - label.measureText(text), y + labelHeight / 2 - labelDescent, label)
        }
    }

    private fun drawAverage(canvas: Canvas, chart: PriceChart, plotRight: Float, plotBottom: Float) {
        val y = yOf(chart, chart.average ?: return, plotBottom)
        // Em caminho: antes do Android 9, drawLine ignora o tracejado.
        path.rewind()
        path.moveTo(0f, y)
        path.lineTo(plotRight, y)
        canvas.drawPath(path, average)
    }

    private fun drawPrices(canvas: Canvas, chart: PriceChart, plotRight: Float, plotBottom: Float) {
        path.rewind()
        chart.points.forEachIndexed { index, point ->
            val x = xOf(point.position, plotRight)
            val y = yOf(chart, point.price, plotBottom)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, line)
        val last = chart.points.last()
        val x = xOf(last.position, plotRight)
        val y = yOf(chart, last.price, plotBottom)
        dot.color = surface
        canvas.drawCircle(x, y, ringRadius, dot)
        dot.color = brand
        canvas.drawCircle(x, y, dotRadius, dot)
    }

    /** O espaço do último ponto dos dois lados, para ele não sair da grade. */
    private fun xOf(position: Float, plotRight: Float): Float =
        ringRadius + position * (plotRight - 2 * ringRadius)

    private fun drawMonths(canvas: Canvas, chart: PriceChart, plotRight: Float) {
        // O primeiro nome fica rente à grade, como o resto do cartão.
        val starts = chart.months.map { if (it.position == 0f) 0f else xOf(it.position, plotRight) }
        val baseline = height - labelDescent
        monthLabelStarts(starts, monthLabels.map(label::measureText), plotRight, labelGap)
            .forEachIndexed { index, start ->
                if (start != null) canvas.drawText(monthLabels[index], start, baseline, label)
            }
    }

    // O desenho resume a lista: para o leitor de tela é uma imagem com descrição.
    override fun getAccessibilityClassName(): CharSequence = ImageView::class.java.name

    /** Sai do estilo de texto, para seguir a fonte e a escala de letra do Android. */
    private fun labelPaint(): TextPaint {
        val sample = AppCompatTextView(context)
        TextViewCompat.setTextAppearance(sample, R.style.TextAppearance_TanqueCerto_Caption)
        return TextPaint(sample.paint).also {
            it.color = color(com.google.android.material.R.attr.colorOnSurfaceVariant)
            // Algarismos de largura igual: os valores da grade ficam alinhados.
            it.fontFeatureSettings = "tnum"
        }
    }

    private fun stroke(@DimenRes width: Int, @AttrRes tint: Int) = Paint(Paint.ANTI_ALIAS_FLAG).also {
        it.style = Paint.Style.STROKE
        it.strokeWidth = dimen(width)
        it.color = color(tint)
    }

    private fun color(@AttrRes attr: Int): Int = MaterialColors.getColor(this, attr)

    private fun dimen(@DimenRes id: Int): Float = resources.getDimension(id)
}
