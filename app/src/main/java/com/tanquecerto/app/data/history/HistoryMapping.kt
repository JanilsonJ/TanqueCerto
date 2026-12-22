package com.tanquecerto.app.data.history

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.time.ZoneId

/** Linhas convertidas e quantas ficaram de fora por não fazerem sentido para esta versão. */
internal data class Decoded<T>(val values: List<T>, val unreadable: Int)

internal fun <E, T : Any> List<E>.decode(toDomain: (E) -> T?): Decoded<T> {
    val values = mapNotNull(toDomain)
    return Decoded(values, size - values.size)
}

internal fun Refuel.toEntity() = RefuelEntity(
    id = id,
    vehicleId = vehicleId,
    atMillis = atMillis,
    fuel = fuel.name,
    priceThousandths = price.thousandths,
    cashbackThousandths = cashback?.thousandths,
    milliliters = milliliters,
    totalCents = totalCents,
    odometerKm = odometerKm,
    fullTank = fullTank,
    missedPrevious = missedPrevious,
    comparedFuel = compared?.fuel?.name,
    comparedPriceThousandths = compared?.price?.thousandths,
    comparedRelativeYield = compared?.relativeYield
)

/** `null` se a linha tem valor desconhecido ou incoerente. */
internal fun RefuelEntity.toDomain(): Refuel? = orNullIfIncoherent {
    Refuel(
        id = id,
        vehicleId = vehicleId,
        atMillis = atMillis,
        fuel = fuelNamed(fuel),
        price = PricePerLiter(priceThousandths),
        cashback = cashbackThousandths?.let(::PricePerLiter),
        milliliters = milliliters,
        totalCents = totalCents,
        odometerKm = odometerKm,
        fullTank = fullTank,
        missedPrevious = missedPrevious,
        compared = compared()
    )
}

private fun RefuelEntity.compared(): ComparedFuel? {
    if (comparedFuel == null && comparedPriceThousandths == null && comparedRelativeYield == null) return null
    return ComparedFuel(
        fuel = fuelNamed(requireNotNull(comparedFuel)),
        price = PricePerLiter(requireNotNull(comparedPriceThousandths)),
        relativeYield = requireNotNull(comparedRelativeYield)
    )
}

internal fun PriceReading.toEntity(zone: ZoneId) = PriceReadingEntity(
    appPackage = appPackage,
    fuel = fuel.name,
    epochDay = day(zone).toEpochDay(),
    priceThousandths = price.thousandths,
    atMillis = atMillis
)

/** `null` se a linha tem valor desconhecido ou incoerente. */
internal fun PriceReadingEntity.toDomain(): PriceReading? = orNullIfIncoherent {
    PriceReading(appPackage, fuelNamed(fuel), PricePerLiter(priceThousandths), atMillis)
}

private fun fuelNamed(name: String): Fuel =
    requireNotNull(Fuel.entries.firstOrNull { it.name == name }) { "Combustível desconhecido" }

/** As regras de coerência moram nos construtores do domínio; aqui a recusa deles vira linha ignorada. */
private inline fun <T> orNullIfIncoherent(build: () -> T): T? = try {
    build()
} catch (_: IllegalArgumentException) {
    null
}
