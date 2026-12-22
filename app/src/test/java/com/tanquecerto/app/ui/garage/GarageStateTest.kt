package com.tanquecerto.app.ui.garage

import com.tanquecerto.app.domain.CarCutoff
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.withKmPerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GarageStateTest {
    private val onix = Vehicle(
        "onix", "Onix 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3),
        brand = "Chevrolet", model = "Onix", version = "10MT HB"
    )
    private val hb20 = Vehicle("hb20", "HB20X 1.6", EngineType.FLEX, Consumption.of(ethanol = 7.7, gasoline = 10.9))
    private val argo = Vehicle("argo", "Argo 1.0", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.2))

    private fun cars(vararg list: Vehicle, selected: String? = null) =
        garageState(list.toList(), selected) as GarageState.Cars

    @Test
    fun noCarIsTheEmptyGarage() {
        assertEquals(GarageState.Empty, garageState(emptyList(), null))
        assertEquals(GarageState.Empty, garageState(emptyList(), "onix"))
    }

    @Test
    fun selectedCarIsFeaturedAndTheOthersKeepTheirOrder() {
        val state = cars(onix, hb20, argo, selected = "hb20")

        assertEquals(hb20, state.featured.vehicle)
        assertEquals(listOf(onix, argo), state.others)
    }

    @Test
    fun invalidSelectionFeaturesTheFirstCar() {
        assertEquals(onix, cars(onix, hb20, selected = "sumiu").featured.vehicle)
        assertEquals(onix, cars(onix, hb20).featured.vehicle)
    }

    @Test
    fun aSingleCarHasNoOthers() {
        assertEquals(emptyList<Vehicle>(), cars(onix).others)
    }

    @Test
    fun descriptionJoinsBrandModelAndVersionAndSkipsWhatIsBlank() {
        assertEquals("Chevrolet Onix, 10MT HB", cars(onix).featured.description)
        assertEquals("Onix", cars(onix.copy(brand = "", version = " ")).featured.description)
        assertEquals("10MT HB", cars(onix.copy(brand = "", model = "")).featured.description)
        assertNull(cars(hb20).featured.description)
        assertEquals(
            "Chevrolet Onix 2024, LT",
            cars(onix.copy(version = "LT 1.0 - 12V MT - 6 • 2024")).featured.description
        )
    }

    @Test
    fun cutoffComesFromBothConsumptions() {
        val cutoff = cars(onix).featured.cutoff as CarCutoff.Known

        assertEquals(9.3 / 13.3, cutoff.ratio, 1e-9)
    }

    @Test
    fun aVehicleOfOneFuelHasNoCutoff() {
        val biz = Vehicle("biz", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0))

        assertEquals(CarCutoff.SingleFuel(FuelType.GASOLINE, 50.0), cars(biz).featured.cutoff)
        assertEquals(
            CarCutoff.Missing(setOf(FuelType.GASOLINE)),
            cars(biz.copy(consumption = Consumption())).featured.cutoff
        )
    }

    @Test
    fun missingConsumptionSaysWhichOnes() {
        fun missing(car: Vehicle) = (cars(car).featured.cutoff as CarCutoff.Missing).types

        assertEquals(setOf(FuelType.ETHANOL), missing(onix.withKmPerLiter(FuelType.ETHANOL, null)))
        assertEquals(setOf(FuelType.GASOLINE), missing(onix.withKmPerLiter(FuelType.GASOLINE, 0.0)))
        assertEquals(
            setOf(FuelType.ETHANOL, FuelType.GASOLINE),
            missing(Vehicle("x", "Sem consumo", EngineType.FLEX, Consumption()))
        )
    }

    @Test
    fun deletingTheCarInUseAnnouncesTheFirstOfTheOthers() {
        assertEquals(onix, substituteAfterDelete(listOf(onix, hb20, argo), "hb20", "hb20"))
        assertEquals(hb20, substituteAfterDelete(listOf(onix, hb20), null, "onix"))
    }

    @Test
    fun deletingAnotherCarOrTheOnlyOneHasNoSubstitute() {
        assertNull(substituteAfterDelete(listOf(onix, hb20), "onix", "hb20"))
        assertNull(substituteAfterDelete(listOf(onix), "onix", "onix"))
        assertNull(substituteAfterDelete(emptyList(), null, "onix"))
    }
}
