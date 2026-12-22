package com.tanquecerto.app.ui.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R

/**
 * Um osso de skeleton, com o brilho de 1.200 ms. A fase vem do relógio do quadro, então todos os
 * ossos andam juntos. Com animações desligadas no Android, fica parado. Ignorado pelo leitor de tela.
 *
 * Atributo: `app:boneRadius`. O tamanho vem dos estilos `Widget.TanqueCerto.Skeleton.*`.
 */
class SkeletonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@SkeletonView, com.google.android.material.R.attr.colorSurfaceVariant)
    }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shineMatrix = Matrix()
    private val bounds = RectF()
    private var radius = 0f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        context.withStyledAttributes(attrs, R.styleable.SkeletonView) {
            radius = getDimension(R.styleable.SkeletonView_boneRadius, 0f)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        bounds.set(0f, 0f, w.toFloat(), h.toFloat())
        val surface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface)
        val clear = ColorUtils.setAlphaComponent(surface, 0)
        shine.shader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            0f,
            intArrayOf(clear, ColorUtils.setAlphaComponent(surface, SHINE_ALPHA), clear),
            null,
            Shader.TileMode.CLAMP
        )
    }

    // Sem isto o desenho antigo é reaproveitado ao reaparecer, e o brilho ficaria parado.
    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(bounds, radius, radius, bone)
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val phase = (drawingTime % SWEEP_MILLIS).toFloat() / SWEEP_MILLIS
        // O brilho entra pela esquerda, atravessa o osso e sai pela direita.
        shineMatrix.setTranslate(bounds.width() * (2 * phase - 1), 0f)
        shine.shader?.setLocalMatrix(shineMatrix)
        canvas.drawRoundRect(bounds, radius, radius, shine)
        postInvalidateOnAnimation()
    }

    private companion object {
        const val SWEEP_MILLIS = 1_200L
        const val SHINE_ALPHA = 180
    }
}
