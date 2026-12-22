package com.tanquecerto.app.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import androidx.core.view.isVisible
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewCardRowBinding

// Numa lista longa cada linha é um item: o cartão é desenhado em pedaços, em vez de um ListCardView.

/** O pedaço do cartão que cabe a uma linha: cantos só na primeira e na última, com o ripple dentro. */
fun cardSegment(context: Context, first: Boolean, last: Boolean): RippleDrawable {
    val radius = context.resources.getDimension(R.dimen.radius_card)
    val top = if (first) radius else 0f
    val bottom = if (last) radius else 0f
    fun shape(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
    }
    val surface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, "")
    val ripple = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorControlHighlight, "")
    return RippleDrawable(ColorStateList.valueOf(ripple), shape(surface), shape(surface))
}

/** Divisória (nunca antes da primeira) e fundo de uma linha do cartão. */
fun ViewCardRowBinding.setPosition(first: Boolean, last: Boolean) {
    rowDivider.isVisible = !first
    cardRow.background = cardSegment(cardRow.context, first, last)
}
