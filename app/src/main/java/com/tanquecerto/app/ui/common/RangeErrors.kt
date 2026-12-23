package com.tanquecerto.app.ui.common

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.VehicleKind

/** "Informe um preço entre R$ 1,00 e R$ 15,00." */
fun Context.priceRangeError(): String = getString(
    R.string.error_price_range,
    Formatters.price(NumberInput.PRICE_RANGE.start),
    Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
)

/** "Informe um consumo entre 3 e 30 km/L.", com a faixa do tipo de veículo. */
fun Context.consumptionRangeError(kind: VehicleKind): String = getString(
    R.string.vehicle_error_consumption,
    kind.consumptionRange.start.toInt(),
    kind.consumptionRange.endInclusive.toInt()
)
