package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.DetourCalculator
import com.tanquecerto.app.domain.history.DetourPlan
import com.tanquecerto.app.domain.history.DetourResult
import com.tanquecerto.app.domain.history.RefuelInput

/** Os campos de "Vale ir até o outro posto?", como a pessoa escreveu. */
data class DetourForm(val priceThere: String, val extraKm: String, val liters: String)

enum class DetourField { PRICE, DISTANCE, LITERS }

data class DetourState(
    /** Os campos preenchidos com algo que não serve; vazio é só quem ainda não chegou neles. */
    val invalid: Set<DetourField>,
    /** Nulo enquanto faltar ou estiver errado algum campo. */
    val result: DetourResult?
)

/** [priceHere] já é sem o cashback e [kmPerLiter], o do combustível no carro em uso. */
fun detourState(form: DetourForm, priceHere: PricePerLiter, kmPerLiter: Double): DetourState {
    val price = NumberInput.parsePrice(form.priceThere)
    val km = NumberInput.parseDistance(form.extraKm)
    val milliliters = RefuelInput.parseMilliliters(form.liters)
    val invalid = buildSet {
        if (price == null && form.priceThere.isNotBlank()) add(DetourField.PRICE)
        if (km == null && form.extraKm.isNotBlank()) add(DetourField.DISTANCE)
        if (milliliters == null && form.liters.isNotBlank()) add(DetourField.LITERS)
    }
    val result = if (price == null || km == null || milliliters == null) {
        null
    } else {
        DetourCalculator.calculate(DetourPlan(priceHere, price, milliliters, km, kmPerLiter))
    }
    return DetourState(invalid, result)
}
