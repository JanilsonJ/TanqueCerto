package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.VehicleCodec
import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteConsumptionTest {
    private val entry = CatalogEntry(
        brand = "Chevrolet", model = "Onix", year = "2024", version = "10MT",
        ethanolCity = 9.3, ethanolRoad = 11.3, gasolineCity = 13.3, gasolineRoad = 16.3
    )
    private val city = Consumption.of(ethanol = 9.3, gasoline = 13.3)
    private val road = Consumption.of(ethanol = 11.3, gasoline = 16.3)

    private fun picked() = newDraft("a").pickEntry(entry).copy(name = "Onix")

    private fun typedDraft() = newDraft("a", FormStep.CONSUMPTION).typing("9", "13").copy(name = "Meu")

    @Test
    fun tableCarKeepsBothRoutes() {
        val car = picked().toVehicle(null, null)

        assertEquals(city, car.city)
        assertEquals(road, car.road)
        assertEquals(false, picked().asksRoad(null))
    }

    @Test
    fun handCorrectionDropsTableRoutes() {
        val draft = picked().typing(gasoline = "12")

        val car = draft.toVehicle(null, null)

        assertNull(car.city)
        assertNull(car.road)
        assertEquals(true, draft.asksRoad(null))
    }

    @Test
    fun typedRoadIsStoredAndNeverCorrected() {
        val car = typedDraft().typingRoad(ethanol = "11", gasoline = "15,5").toVehicle(null, null)

        assertNull(car.city)
        assertEquals(Consumption.of(ethanol = 11.0, gasoline = 15.5), car.road)
        assertEquals(15.5, requireNotNull(car.roadPumpKmPerLiter(FuelType.GASOLINE)), 0.0)
        assertEquals(13.0, requireNotNull(car.cityPumpKmPerLiter(FuelType.GASOLINE)), 0.0)
    }

    @Test
    fun roadIsOptionalButNotByHalves() {
        assertNull(typedDraft().toVehicle(null, null).road)
        assertNull(typedDraft().roadIssue(""))
        assertEquals(FieldIssue.MISSING, typedDraft().typingRoad(ethanol = "11").roadIssue(""))
    }

    @Test
    fun editingKeepsTheTypedRoad() {
        val saved = typedDraft().typingRoad(ethanol = "11", gasoline = "15").toVehicle(null, null)

        val again = editDraft(saved, null).toVehicle(saved, null)

        assertEquals(saved, again)
    }

    @Test
    fun editingTableCarWithoutCatalogKeepsItsRoutes() {
        val saved = picked().toVehicle(null, null)

        val again = editDraft(saved, null).toVehicle(saved, null)

        assertEquals(saved.city, again.city)
        assertEquals(saved.road, again.road)
        assertEquals("", editDraft(saved, null).roadConsumption[FuelType.GASOLINE].orEmpty())
    }

    @Test
    fun routesSurviveStorage() {
        val saved = picked().toVehicle(null, null)

        assertEquals(saved, VehicleCodec.decode(VehicleCodec.encode(saved), null))
    }

    @Test
    fun tableRoutesGetTheGasolineCorrection() {
        val car = picked().toVehicle(null, null)

        assertEquals(
            16.3 * FuelRules.PUMP_GASOLINE_YIELD,
            requireNotNull(car.roadPumpKmPerLiter(FuelType.GASOLINE)),
            1e-9
        )
        assertEquals(11.3, requireNotNull(car.roadPumpKmPerLiter(FuelType.ETHANOL)), 0.0)
    }

    @Test
    fun savedTableCarIsCompletedFromTheCatalog() {
        val old = Vehicle("a", "Onix", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), "Chevrolet", "Onix", "10MT • 2024", usage = UsageProfile.CITY)

        val completed = withTableRoutes(old, listOf(entry))

        assertEquals(old.copy(city = city, road = road), completed)
        assertNull(withTableRoutes(requireNotNull(completed), listOf(entry)))
        assertNull(withTableRoutes(old.copy(usage = null), listOf(entry)))
        assertNull(withTableRoutes(old.copy(version = "outra • 2024"), listOf(entry)))
    }
}
