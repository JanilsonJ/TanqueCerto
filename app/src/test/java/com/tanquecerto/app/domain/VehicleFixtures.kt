package com.tanquecerto.app.domain

/** O mesmo veículo com outro consumo salvo; `null` tira o valor. */
fun Vehicle.withKmPerLiter(type: FuelType, kmPerLiter: Double?): Vehicle =
    copy(consumption = Consumption(consumption.byType - type + listOfNotNull(kmPerLiter?.let { type to it })))
