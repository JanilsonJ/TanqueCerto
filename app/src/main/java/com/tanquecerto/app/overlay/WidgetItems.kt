package com.tanquecerto.app.overlay

import android.text.SpannableString
import android.text.Spanned
import android.text.style.TextAppearanceSpan
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.StringRes
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.FuelLetterView
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.shortName
import com.google.android.material.R as MaterialR

/** Uma linha de `widget_price_choice`: o combustível e os preços entre os quais escolher. */
internal fun View.bindChoice(choice: PriceChoice, onChosen: (Int) -> Unit) {
    val letter = findViewById<FuelLetterView>(R.id.widgetChoiceLetter)
    letter.fuel = choice.fuel
    letter.compact()
    findViewById<TextView>(R.id.widgetChoiceName).setText(choice.fuel.shortName)
    val options = findViewById<LinearLayout>(R.id.widgetChoiceOptions)
    options.resize(choice.options.size, R.layout.widget_price_chip).forEachIndexed { index, view ->
        val chip = view as TextView
        val quote = choice.options[index]
        val price = Formatters.price(quote.lowest)
        val selected = index == choice.selected
        // Com o mesmo valor em duas opções, o preço normal é o que as diferencia.
        val normal = quote.promoPrice
            ?.takeIf { choice.options.count { it.lowest == quote.lowest } > 1 }
            ?.let { context.getString(R.string.widget_option_normal, Formatters.priceValue(quote.regularPrice)) }
        chip.text = if (normal == null) price else twoLines(price, normal)
        val spoken = context.getString(
            R.string.widget_option_spoken, context.getString(choice.fuel.fullName), price
        )
        chip.contentDescription = if (normal == null) spoken else "$spoken, $normal"
        chip.isSelected = selected
        chip.setOnClickListener { onChosen(index) }
        ViewCompat.setAccessibilityDelegate(chip, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = RadioButton::class.java.name
                info.isCheckable = true
                info.isChecked = selected
            }
        })
    }
}

private fun View.twoLines(first: String, second: String): CharSequence =
    SpannableString("$first\n$second").apply {
        setSpan(
            TextAppearanceSpan(context, R.style.TextAppearance_TanqueCerto_Small),
            first.length + 1,
            length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

/** Um `widget_fuel_block`; [best] é o preenchido. */
internal fun View.bindBlock(cost: FuelCost, perKm: String, best: Boolean, onClick: () -> Unit) {
    fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    fun color(@AttrRes attribute: Int) = MaterialColors.getColor(this, attribute)

    val letter = findViewById<FuelLetterView>(R.id.widgetBlockLetter)
    letter.fuel = cost.fuel
    letter.compact()
    val main = color(if (best) R.attr.colorOnWinner else MaterialR.attr.colorOnSurface)
    val soft = color(if (best) R.attr.colorOnWinnerSoft else MaterialR.attr.colorOnSurfaceVariant)
    findViewById<TextView>(R.id.widgetBlockName).apply {
        setText(cost.fuel.shortName)
        setTextColor(main)
    }
    findViewById<TextView>(R.id.widgetBlockCost).apply {
        this.text = perKm
        setTextColor(main)
    }
    findViewById<TextView>(R.id.widgetBlockPrice).apply {
        this.text = text(R.string.widget_per_liter, Formatters.priceValue(cost.price))
        setTextColor(soft)
    }
    isActivated = best
    val fullName = text(cost.fuel.fullName)
    val price = Formatters.price(cost.price)
    contentDescription = when {
        best -> text(R.string.widget_block_spoken_best, text(R.string.home_best_option), fullName, perKm, price)
        cost.extraPerTank > 0 -> text(
            R.string.home_row_spoken_extra, fullName, price, perKm, Formatters.money(cost.extraPerTank)
        )
        else -> text(R.string.home_row_spoken_cost, fullName, price, perKm)
    }
    setOnClickListener { onClick() }
    describeAsButton(R.string.widget_fix_this_price)
}

/** Para blocos e linhas que se tocam: o leitor de tela diz "botão" e o que o toque faz. */
internal fun View.describeAsButton(@StringRes actionLabel: Int) {
    ViewCompat.setAccessibilityDelegate(this, object : AccessibilityDelegateCompat() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = android.widget.Button::class.java.name
            info.addAction(
                AccessibilityNodeInfoCompat.AccessibilityActionCompat(
                    AccessibilityNodeInfoCompat.ACTION_CLICK,
                    host.context.getString(actionLabel)
                )
            )
        }
    })
}
