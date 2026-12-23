package com.tanquecerto.app.data.history

import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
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
        fuel = enumNamed(fuel),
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
        fuel = enumNamed(requireNotNull(comparedFuel)),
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
    PriceReading(appPackage, enumNamed(fuel), PricePerLiter(priceThousandths), atMillis)
}

/**
 * A comparação que [LastReading] representa para o [vehicle] em uso. `null` se nenhum preço serve ao
 * motor, ou se veio da tela sem o app: o arquivo da última leitura aceita isso, o histórico não.
 */
internal fun LastReading.toComparison(id: String, vehicle: Vehicle?): PriceComparison? {
    if (source == ReadingSource.SCREEN && appPackage == null) return null
    return PriceComparison.of(id, readAtMillis, source, appPackage, prices, vehicle)
}

internal fun PriceComparison.toEntity() = ComparisonWithPrices(
    comparison = ComparisonEntity(id, atMillis, source.name, appPackage, best?.name),
    prices = prices.byFuel.map { (fuel, price) ->
        ComparisonPriceEntity(id, fuel.name, price.thousandths, prices.cashback[fuel]?.thousandths)
    }
)

/** `null` se a linha ou algum dos preços tem valor desconhecido ou incoerente: nunca pela metade. */
internal fun ComparisonWithPrices.toDomain(): PriceComparison? = orNullIfIncoherent {
    PriceComparison(
        id = comparison.id,
        atMillis = comparison.atMillis,
        source = enumNamed(comparison.source),
        appPackage = comparison.appPackage,
        prices = FuelPrices(
            byFuel = prices.associate { enumNamed<Fuel>(it.fuel) to PricePerLiter(it.priceThousandths) },
            cashback = prices.mapNotNull { row ->
                row.cashbackThousandths?.let { enumNamed<Fuel>(row.fuel) to PricePerLiter(it) }
            }.toMap()
        ),
        best = comparison.bestFuel?.let { enumNamed<Fuel>(it) }
    )
}

private inline fun <reified T : Enum<T>> enumNamed(name: String): T =
    requireNotNull(enumValues<T>().firstOrNull { it.name == name }) { "Valor desconhecido" }

/** As regras de coerência moram nos construtores do domínio; aqui a recusa deles vira linha ignorada. */
private inline fun <T> orNullIfIncoherent(build: () -> T): T? = try {
    build()
} catch (_: IllegalArgumentException) {
    null
}
