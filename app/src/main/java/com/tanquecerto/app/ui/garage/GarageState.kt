package com.tanquecerto.app.ui.garage

import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.SavedVersion
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.carCutoff

/** O carro em uso. [description] é a ficha ("Chevrolet Onix 2024, 10MT HB"), nula quando não há. */
data class FeaturedCar(val vehicle: Vehicle, val description: String?, val cutoff: CarCutoff)

sealed interface GarageState {
    data object Empty : GarageState

    /** [others] na ordem do cadastro. */
    data class Cars(val featured: FeaturedCar, val others: List<Vehicle>) : GarageState
}

/** Como a loja, sem seleção válida o carro em uso é o primeiro. */
fun garageState(cars: List<Vehicle>, selectedId: String?): GarageState {
    val selected = cars.firstOrNull { it.id == selectedId } ?: cars.firstOrNull() ?: return GarageState.Empty
    return GarageState.Cars(
        featured = FeaturedCar(selected, description(selected), carCutoff(selected)),
        others = cars.filterNot { it.id == selected.id }
    )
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
