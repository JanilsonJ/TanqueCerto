package com.tanquecerto.app.ui.expenses

import android.view.View
import androidx.core.view.isVisible
import com.tanquecerto.app.databinding.ExpensesRowBinding
import com.tanquecerto.app.domain.Fuel

/** Preenche a linha. O leitor de tela ouve só [spoken], de uma vez, na linha inteira. */
internal fun ExpensesRowBinding.show(
    fuel: Fuel,
    name: String,
    details: String,
    value: String,
    note: String?,
    spoken: String
) {
    fuelRow.rowLetter.fuel = fuel
    fuelRow.rowName.text = name
    fuelRow.rowDetails.text = details
    fuelRow.rowValue.text = value
    fuelRow.rowNote.isVisible = note != null
    fuelRow.rowNote.text = note
    fuelRow.root.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    root.contentDescription = spoken
}
