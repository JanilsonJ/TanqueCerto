package com.tanquecerto.app.ui.common

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser

/**
 * O Android arredonda as curvas de um traço para a escala em que o calcula. O desenho é ampliado na
 * tela, então a conta é feita já ampliada; senão as rodas sairiam facetadas.
 */
private const val STROKE_PRECISION = 32f

/** O caminho como está escrito: em uma camada de traço, só a linha do meio dele. */
internal fun ShapeLayer.toPath(): Path = PathParser.createPathFromPathData(path)

/** A área que a camada pinta, também quando ela é um traço. */
internal fun ShapeLayer.toFilledPath(): Path = stroke?.let { toPath().stroked(it) } ?: toPath()

/** A área de um traço de largura [width] sobre este caminho. */
private fun Path.stroked(width: Float): Path = painted(width, Paint.Style.STROKE)

/** Este caminho mais [margin] em volta. */
internal fun Path.grown(margin: Float): Path = painted(2 * margin, Paint.Style.FILL_AND_STROKE)

private fun Path.painted(width: Float, style: Paint.Style): Path {
    val enlarge = Matrix().apply { setScale(STROKE_PRECISION, STROKE_PRECISION) }
    val reduce = Matrix().apply { setScale(1 / STROKE_PRECISION, 1 / STROKE_PRECISION) }
    val paint = Paint().apply {
        this.style = style
        strokeWidth = width * STROKE_PRECISION
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val enlarged = Path(this).apply { transform(enlarge) }
    return Path().also {
        paint.getFillPath(enlarged, it)
        it.transform(reduce)
    }
}
