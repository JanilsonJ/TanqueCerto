package com.tanquecerto.app.ui.home

import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.HomeEstimateBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.ui.common.Formatters

/** A estimativa sem carro, no Início e na gaveta de comparar. */
internal fun HomeEstimateBinding.show(estimate: Comparison.Estimate) {
    val (title, text) = when (estimate.likely) {
        FuelType.ETHANOL -> R.string.verdict_estimate_ethanol to R.string.home_estimate_ethanol_text
        FuelType.GASOLINE -> R.string.verdict_estimate_gasoline to R.string.home_estimate_gasoline_text
        FuelType.DIESEL -> error("A estimativa só compara etanol e gasolina")
    }
    estimateLabel.text = root.context.getString(
        R.string.home_estimate_label,
        Formatters.estimateRatio(FuelRules.ETHANOL_RULE_OF_THUMB)
    )
    estimateTitle.setText(title)
    estimateText.text = root.context.getString(text, Formatters.estimateRatio(estimate.ratio))
}
