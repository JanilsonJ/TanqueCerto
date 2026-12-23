package com.tanquecerto.app.ui.garage

import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.SavedVersion
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.carCutoff
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.home.ReadingMoment
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Os abastecimentos de um carro, como o banco os devolveu. */
data class VehicleRefuels(val vehicleId: String, val refuels: List<Refuel>)

/**
 * O carro em uso. [description] é a ficha ("Chevrolet Onix 2024, 10MT HB"), nula quando não há.
 * [odometerKm] e [refueled] vêm dos abastecimentos, e são nulos sem registro.
 */
data class FeaturedCar(
    val vehicle: Vehicle,
    val description: String?,
    val cutoff: CarCutoff,
    val consumption: ConsumptionBlock,
    val odometerKm: Int?,
    val refueled: ReadingMoment.OnDate?
)

sealed interface GarageState {
    data object Empty : GarageState

    /** [others] na ordem do cadastro. */
    data class Cars(val featured: FeaturedCar, val others: List<Vehicle>) : GarageState
}

/**
 * Como a loja, sem seleção válida o carro em uso é o primeiro. [records] de outro carro, como os do que
 * estava em uso antes da troca, não entram: o cartão fica sem eles até chegarem os certos.
 */
fun garageState(
    cars: List<Vehicle>,
    selectedId: String?,
    records: VehicleRefuels? = null,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
): GarageState {
    val selected = cars.firstOrNull { it.id == selectedId } ?: cars.firstOrNull() ?: return GarageState.Empty
    val refuels = records?.takeIf { it.vehicleId == selected.id }?.refuels
    val ordered = refuels.orEmpty().sortedWith(Refuel.chronological)
    return GarageState.Cars(
        featured = FeaturedCar(
            vehicle = selected,
            description = description(selected),
            cutoff = carCutoff(selected),
            consumption = consumptionBlock(selected, refuels),
            odometerKm = ordered.mapNotNull { it.odometerKm }.lastOrNull(),
            refueled = ordered.lastOrNull()?.let { dateOf(it, today, zone) }
        ),
        others = cars.filterNot { it.id == selected.id }
    )
}

private fun dateOf(refuel: Refuel, today: LocalDate, zone: ZoneId): ReadingMoment.OnDate {
    val date = Instant.ofEpochMilli(refuel.atMillis).atZone(zone).toLocalDate()
    return ReadingMoment.OnDate(date, showYear = date.year != today.year)
}

/** O carro que passa a ser usado se [id] for excluído; nulo se o excluído não é o em uso ou é o único. */
fun substituteAfterDelete(cars: List<Vehicle>, selectedId: String?, id: String): Vehicle? {
    val state = garageState(cars, selectedId) as? GarageState.Cars ?: return null
    return state.others.firstOrNull().takeIf { state.featured.vehicle.id == id }
}

private fun description(car: Vehicle): String? {
    // Carro da tabela: o ano acompanha o modelo, e a versão aparece sem a ficha técnica do fim.
    val saved = SavedVersion.parse(car.version)
    val name = listOf(car.brand, car.model, saved?.year.orEmpty()).filter(String::isNotBlank).joinToString(" ")
    val version = saved?.let { VersionDetails.title(it.label).name } ?: car.version
    return listOf(name, version).filter(String::isNotBlank).joinToString(", ").ifEmpty { null }
}
