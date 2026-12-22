package com.tanquecerto.app.overlay

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.ui.common.FuelLetterView

@get:StringRes
internal val Fuel.shortName: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.string.widget_fuel_ethanol
        Fuel.REGULAR -> R.string.widget_fuel_regular
        Fuel.PREMIUM -> R.string.widget_fuel_premium
    }

@get:StringRes
internal val Fuel.fullName: Int
    get() = when (this) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
    }

/** A letra menor do cartão, que ainda cresce com a fonte. */
internal fun FuelLetterView.compact() {
    val size = resources.getDimensionPixelSize(R.dimen.widget_letter_size)
    val padding = resources.getDimensionPixelSize(R.dimen.widget_letter_padding)
    minWidth = size
    minHeight = size
    setPadding(padding, padding, padding, padding)
    setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.widget_letter_text))
}

/**
 * Ajusta a quantidade de filhos sem recriar os que ficam, para o foco do leitor de tela e do teclado
 * não se perder a cada redesenho.
 */
internal fun ViewGroup.resize(count: Int, @LayoutRes layout: Int): List<View> {
    while (childCount > count) removeViewAt(childCount - 1)
    val inflater = LayoutInflater.from(context)
    while (childCount < count) inflater.inflate(layout, this)
    return List(count, ::getChildAt)
}
