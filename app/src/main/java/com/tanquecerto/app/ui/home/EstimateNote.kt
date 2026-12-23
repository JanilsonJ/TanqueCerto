package com.tanquecerto.app.ui.home

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.Vehicle

/** Se "Quanto rodo" e "Gasto por mês" calculam ao menos uma linha com o consumo salvo no cadastro. */
fun usesSavedConsumption(prices: FuelPrices, car: Vehicle): Boolean =
    car.engine.fuels.any { prices[it] != null && car.pumpKmPerLiter(it.type) != null }

/** De onde vêm os números das duas contas: o consumo, só quando entrou em alguma linha, e os preços. */
fun Context.estimateNote(car: Vehicle, reading: LastReading): String {
    val origin = originText(reading)
    return if (usesSavedConsumption(reading.prices, car)) {
        getString(R.string.estimate_note, car.name, origin)
    } else {
        origin
    }
}
