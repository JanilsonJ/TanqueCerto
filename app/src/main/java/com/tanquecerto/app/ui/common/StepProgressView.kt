package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.withStyledAttributes
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R

/**
 * Três barras do cadastro, lidas como "Passo 1 de 3". Atributo: `app:currentStep` (1 a 3).
 */
class StepProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val barHeight = resources.getDimension(R.dimen.ds_step_height)
    private val gap = resources.getDimension(R.dimen.ds_step_gap)
    private val done = paint(androidx.appcompat.R.attr.colorPrimary)
    private val pending = paint(com.google.android.material.R.attr.colorOutlineVariant)

    var currentStep = 1
        set(value) {
            require(value in 1..STEPS) { "Passo fora de 1 a $STEPS: $value" }
            field = value
            contentDescription = context.getString(R.string.ds_step_progress, value, STEPS)
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        context.withStyledAttributes(attrs, R.styleable.StepProgressView) {
            currentStep = getInt(R.styleable.StepProgressView_currentStep, 1)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            getDefaultSize(suggestedMinimumWidth, widthMeasureSpec),
            resolveSize(barHeight.toInt() + paddingTop + paddingBottom, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        val bar = (width - paddingLeft - paddingRight - gap * (STEPS - 1)) / STEPS
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        repeat(STEPS) { index ->
            val position = if (rtl) STEPS - 1 - index else index
            val left = paddingLeft + position * (bar + gap)
            canvas.drawRoundRect(
                left,
                paddingTop.toFloat(),
                left + bar,
                paddingTop + barHeight,
                barHeight / 2,
                barHeight / 2,
                if (index < currentStep) done else pending
            )
        }
    }

    private fun paint(colorAttr: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@StepProgressView, colorAttr)
    }

    private companion object {
        const val STEPS = 3
    }
}
