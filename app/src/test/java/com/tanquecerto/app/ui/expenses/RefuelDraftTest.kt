package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.AmountKind
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.RefuelMath
import com.tanquecerto.app.domain.history.noon
import com.tanquecerto.app.domain.history.refuel
import com.tanquecerto.app.domain.history.zone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RefuelDraftTest {
    private val now = noon("2026-12-22")
    private val car = Vehicle("carro", "Onix", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))
    private val truck = Vehicle("diesel", "Hilux", EngineType.DIESEL, Consumption.of())

    private fun new(prefill: RefuelPrefill = RefuelPrefill(), cars: List<Vehicle> = listOf(car, truck)) =
        newRefuelDraft("novo", prefill, cars, inUse = cars.firstOrNull(), nowMillis = now)

    private val filled = new().copy(fuel = Fuel.REGULAR, price = "6,00", amount = "240,00")

    private fun check(draft: RefuelDraft, car: Vehicle? = this.car, original: Refuel? = null) =
        checkRefuel(draft, car, original, now)

    private fun problem(field: RefuelField, draft: RefuelDraft) = check(draft).problems[field]

    @Test
    fun emptyFormAsksOnlyForTheRequired() {
        assertEquals(
            mapOf(
                RefuelField.FUEL to RefuelProblem.MISSING_FUEL,
                RefuelField.PRICE to RefuelProblem.MISSING_PRICE,
                RefuelField.AMOUNT to RefuelProblem.MISSING_TOTAL
            ),
            check(new()).problems
        )
        assertEquals(RefuelProblem.MISSING_CAR, checkRefuel(new(cars = emptyList()), null, null, now).problems[RefuelField.CAR])
    }

    @Test
    fun theOtherAmountIsCalculated() {
        val byTotal = check(filled)
        assertEquals(40_000L, byTotal.amount!!.milliliters)
        assertEquals(40_000L, byTotal.refuel!!.milliliters)

        val byLiters = check(filled.copy(amountKind = AmountKind.LITERS, amount = "40"))
        assertEquals(24_000L, byLiters.refuel!!.totalCents)
    }

    @Test
    fun optionalFieldsGoToTheRefuel() {
        val refuel = check(
            filled.copy(odometer = "45.230", cashback = "0,20", fullTank = true, missedPrevious = true)
        ).refuel!!

        assertEquals(45_230, refuel.odometerKm)
        assertEquals(PricePerLiter(200), refuel.cashback)
        assertTrue(refuel.fullTank && refuel.missedPrevious)
        assertNull(check(filled).refuel!!.odometerKm)
    }

    @Test
    fun eachFieldHasItsOwnProblem() {
        assertEquals(RefuelProblem.PRICE_RANGE, problem(RefuelField.PRICE, filled.copy(price = "60")))
        assertEquals(RefuelProblem.TOTAL_RANGE, problem(RefuelField.AMOUNT, filled.copy(amount = "0,10")))
        val liters = filled.copy(amountKind = AmountKind.LITERS)
        assertEquals(RefuelProblem.LITERS_RANGE, problem(RefuelField.AMOUNT, liters.copy(amount = "900")))
        assertEquals(RefuelProblem.MISSING_LITERS, problem(RefuelField.AMOUNT, liters.copy(amount = "")))
        assertEquals(RefuelProblem.TOO_MANY_LITERS, problem(RefuelField.AMOUNT, filled.copy(amount = "9000")))
        assertEquals(RefuelProblem.ODOMETER_RANGE, problem(RefuelField.ODOMETER, filled.copy(odometer = "45,3")))
        assertEquals(RefuelProblem.CASHBACK_FORMAT, problem(RefuelField.CASHBACK, filled.copy(cashback = "0,2,0")))
        assertEquals(
            RefuelProblem.CASHBACK_NOT_BELOW_PRICE,
            problem(RefuelField.CASHBACK, filled.copy(cashback = "6,00"))
        )
        assertEquals(
            RefuelProblem.OTHER_PRICE_RANGE,
            problem(RefuelField.OTHER_PRICE, filled.withOtherPrice(FuelType.ETHANOL, "49"))
        )
    }

    @Test
    fun futureMomentIsRefusedAndNowIsNot() {
        assertNull(problem(RefuelField.MOMENT, filled))
        assertEquals(
            RefuelProblem.IN_THE_FUTURE,
            problem(RefuelField.MOMENT, filled.withTime(LocalTime.of(12, 1), zone))
        )
    }

    @Test
    fun dateAndTimeChangeSeparately() {
        val moved = filled.withDate(LocalDate.of(2026, 12, 1), zone).withTime(LocalTime.of(8, 42), zone)

        assertEquals(LocalDate.of(2026, 12, 1).atTime(8, 42), moved.moment(zone))
    }

    /** A comum sai mais barata só pelo cashback. */
    private val station = FuelPrices(
        mapOf(
            Fuel.ETHANOL to PricePerLiter(4_190),
            Fuel.REGULAR to PricePerLiter(6_390),
            Fuel.PREMIUM to PricePerLiter(6_290)
        ),
        mapOf(Fuel.ETHANOL to PricePerLiter(200), Fuel.REGULAR to PricePerLiter(300))
    )

    @Test
    fun aComparisonGivesThePriceTheCashbackAndTheOtherOption() {
        val costs = (FuelComparator.compare(station, car) as Comparison.Winner).ranking
        val draft = new(refuelPrefill("carro", costs))

        assertEquals(Fuel.ETHANOL to "4,19", draft.fuel to draft.price)
        val refuel = check(draft.copy(amount = "100")).refuel!!
        assertEquals(PricePerLiter(200), refuel.cashback)
        assertEquals(ComparedFuel(Fuel.REGULAR, PricePerLiter(6_090), 10.0 / 7.0), refuel.compared)
    }

    @Test
    fun changingTheFuelBringsItsOwnPrice() {
        val ethanol = new(RefuelPrefill("carro", Fuel.ETHANOL, station))

        val premium = ethanol.withFuel(Fuel.PREMIUM)
        assertEquals("6,29" to "", premium.price to premium.cashback)
        assertEquals(
            ComparedFuel(Fuel.ETHANOL, PricePerLiter(3_990), 0.7),
            check(premium.copy(amount = "100")).refuel!!.compared
        )
        assertEquals(ethanol, premium.withFuel(Fuel.ETHANOL))
    }

    @Test
    fun changingTheFuelKeepsWhatThePersonWrote() {
        val corrected = new(RefuelPrefill("carro", Fuel.ETHANOL, station)).copy(price = "4,29")

        val changed = corrected.withFuel(Fuel.REGULAR)

        assertEquals("4,29" to "0,30", changed.price to changed.cashback)
        assertEquals("6,00", filled.withFuel(Fuel.ETHANOL).price)
    }

    @Test
    fun prefillThatDoesNotFitTheCarIsIgnored() {
        val draft = new(RefuelPrefill("diesel", Fuel.ETHANOL, station))

        assertEquals("diesel", draft.vehicleId)
        assertNull(draft.fuel)
        assertEquals("" to "", draft.price to draft.cashback)
        assertEquals("carro", new(RefuelPrefill(vehicleId = "sumiu")).vehicleId)
    }

    @Test
    fun movingToACarOfAnotherFuelDropsTheKnownPrice() {
        val draft = new(RefuelPrefill("carro", Fuel.ETHANOL, station)).withCar(truck, original = null)

        assertNull(draft.fuel)
        assertEquals("", draft.price)
    }

    @Test
    fun otherPriceFieldDependsOnTheEngineAndTheConsumption() {
        assertEquals(OtherPriceField.Hidden, check(new()).other)
        assertEquals(OtherPriceField.Asks(Fuel.ETHANOL), check(filled).other)
        assertEquals(OtherPriceField.Asks(Fuel.REGULAR), check(filled.copy(fuel = Fuel.ETHANOL)).other)
        assertEquals(
            OtherPriceField.NeedsConsumption,
            check(filled, car.copy(consumption = Consumption.of(null, 10.0))).other
        )
        assertEquals(OtherPriceField.Hidden, check(filled.copy(fuel = Fuel.DIESEL), truck).other)
    }

    @Test
    fun theOtherOptionUsesTheConsumptionWithPumpFuel() {
        val table = car.copy(usage = UsageProfile.CITY)
        val compared = check(filled.withOtherPrice(FuelType.ETHANOL, "4,19"), table).refuel!!.compared!!

        val expected = table.pumpKmPerLiter(FuelType.ETHANOL)!! / table.pumpKmPerLiter(FuelType.GASOLINE)!!
        assertEquals(expected, compared.relativeYield, 1e-9)
    }

    @Test
    fun editingWithoutTouchingAnythingKeepsTheRefuel() {
        // 100 reais a 5,679 dão 17,609 L; e 38,521 L não saem de um valor redondo.
        val byTotal = RefuelMath.fromTotal(10_000, PricePerLiter(5_679))
        val byLiters = RefuelMath.fromLiters(38_521, PricePerLiter(6_490))
        val compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_190), 0.6543)
        listOf(PricePerLiter(5_679) to byTotal, PricePerLiter(6_490) to byLiters).forEach { (price, amount) ->
            val original = refuel("2026-12-01", km = 45_230, compared = compared).copy(
                price = price,
                cashback = PricePerLiter(205),
                milliliters = amount.milliliters,
                totalCents = amount.totalCents
            )
            assertEquals(original, check(editRefuelDraft(original), original = original).refuel)
        }
    }

    @Test
    fun theStoredYieldSurvivesAChangeInTheCar() {
        val compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_190), 0.65)
        val original = refuel("2026-12-01", compared = compared)
        val changed = car.copy(engine = EngineType.GASOLINE, consumption = Consumption.of())

        assertEquals(compared, check(editRefuelDraft(original), changed, original).refuel!!.compared)
    }

    @Test
    fun editingTheOtherOption() {
        val compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_190), 0.65)
        val original = refuel("2026-12-01", compared = compared)
        val draft = editRefuelDraft(original)

        assertNull(check(draft.withOtherPrice(FuelType.ETHANOL, ""), original = original).refuel!!.compared)
        val repriced = check(draft.withOtherPrice(FuelType.ETHANOL, "4,00"), original = original).refuel!!.compared
        assertEquals(ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_000), 0.65), repriced)
    }

    @Test
    fun changingTheFuelDropsTheStoredComparison() {
        val original = refuel("2026-12-01", compared = ComparedFuel(Fuel.ETHANOL, PricePerLiter(4_190), 0.65))
        val changed = check(editRefuelDraft(original).copy(fuel = Fuel.ETHANOL), original = original)

        assertEquals(OtherPriceField.Asks(Fuel.REGULAR), changed.other)
        assertNull(changed.refuel!!.compared)
    }

    @Test
    fun changingTheCarDropsAFuelItDoesNotTake() {
        assertNull(filled.withCar(truck, original = null).fuel)
        assertEquals(Fuel.REGULAR, filled.copy(vehicleId = "outro").withCar(car, original = null).fuel)
    }

    @Test
    fun editingStillOffersTheRegisteredFuel() {
        val original = refuel("2026-12-01", fuel = Fuel.ETHANOL)
        val corrected = car.copy(engine = EngineType.GASOLINE)

        assertEquals(
            listOf(Fuel.ETHANOL) + EngineType.GASOLINE.fuels,
            fuelOptions(editRefuelDraft(original), corrected, original)
        )
        assertEquals(EngineType.GASOLINE.fuels, fuelOptions(new(), corrected, null))
    }

    @Test
    fun clearingAnOptionalFieldIsNotAChange() {
        val typed = filled.withOtherPrice(FuelType.ETHANOL, "4")

        assertEquals(filled, typed.withOtherPrice(FuelType.ETHANOL, ""))
    }
}
