package com.tanquecerto.app.ui.expenses

import android.view.LayoutInflater
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.databinding.ExpensesFuelShareBinding
import com.tanquecerto.app.databinding.ExpensesFuelsBinding
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName

/** Desenha a divisão do gasto por combustível. Sem o que dividir, o cartão some. */
internal class FuelCardViews(private val views: ExpensesFuelsBinding) {
    private val context = views.root.context

    init {
        ViewCompat.setAccessibilityHeading(views.title, true)
    }

    fun show(shares: List<FuelShare>) {
        views.root.isVisible = shares.isNotEmpty()
        views.split.shares = shares
        views.shares.removeAllViews()
        val inflater = LayoutInflater.from(context)
        shares.forEach { share -> bind(ExpensesFuelShareBinding.inflate(inflater, views.shares, true), share) }
    }

    private fun bind(row: ExpensesFuelShareBinding, share: FuelShare) {
        val name = context.getString(share.fuel.fullName)
        val percent = percentText(share)
        val value = Formatters.cents(share.netCents)
        row.shareLetter.fuel = share.fuel
        row.shareName.text = name
        row.sharePercent.text = percent
        row.shareValue.text = value
        ViewCompat.setScreenReaderFocusable(row.root, true)
        row.root.contentDescription = listOf(name, percent, value).joinToString(", ")
    }
}
