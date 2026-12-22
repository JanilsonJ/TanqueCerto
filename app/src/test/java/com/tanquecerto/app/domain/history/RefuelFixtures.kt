package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import java.time.LocalDate
import java.time.ZoneId

internal val zone: ZoneId = ZoneId.of("America/Sao_Paulo")

/** Meio-dia, no horário de Brasília. */
internal fun noon(date: String): Long =
    LocalDate.parse(date).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

/** Abastecimento coerente: o valor sai dos litros e do preço. */
internal fun refuel(
    date: String,
    liters: Double = 40.0,
    km: Int? = null,
    fuel: Fuel = Fuel.REGULAR,
    price: Int = 6_000,
    cashback: Int? = null,
    full: Boolean = true,
    missed: Boolean = false,
    compared: ComparedFuel? = null,
    vehicle: String = "carro",
    id: String = "$vehicle $date $km $liters"
): Refuel {
    val milliliters = (liters * 1000).toLong()
    return Refuel(
        id = id,
        vehicleId = vehicle,
        atMillis = noon(date),
        fuel = fuel,
        price = PricePerLiter(price),
        cashback = cashback?.let(::PricePerLiter),
        milliliters = milliliters,
        totalCents = RefuelMath.totalCents(milliliters, PricePerLiter(price)),
        odometerKm = km,
        fullTank = full,
        missedPrevious = missed,
        compared = compared
    )
}
