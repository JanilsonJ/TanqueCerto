package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.VehicleCodec
import com.tanquecerto.app.data.catalog.entry
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.VehicleKind
import com.tanquecerto.app.domain.withKmPerLiter
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDraftTest {

    /** A tabela de teste: etanol 9,3 e 11,4; gasolina 13,3 e 16,5. */
    private val onix = entry()

    /** Valores que o formulário não saberia reescrever: casas a mais, nome longo, sem tanque. */
    private val saved = Vehicle(
        id = "a",
        name = "  Um apelido antigo com bem mais de trinta letras ",
        engine = EngineType.FLEX,
        consumption = Consumption.of(ethanol = 9.305, gasoline = 13.333),
        brand = "Chevrolet",
        model = "Onix",
        version = "10MT HB 1.0 - 12 V M-6 • 2024",
        tankLiters = null,
        usage = null,
        body = VehicleBody.SEDAN,
        color = CarColor.BLUE,
        photoPath = "/fotos/a.jpg"
    )

    private fun save(draft: VehicleDraft, original: Vehicle? = saved) = draft.toVehicle(original, draft.photoPath)

    private fun typed(ethanol: String, gasoline: String) =
        newDraft("n").chooseManual(null).typing(ethanol, gasoline).copy(name = "Meu")

    @Test
    fun savingWithoutTouchingAnythingChangesNothing() {
        listOf(null, FormStep.MODEL, FormStep.CONSUMPTION, FormStep.APPEARANCE).forEach { step ->
            val car = save(editDraft(saved, step))

            assertEquals("$step", saved, car)
            assertEquals("$step", VehicleCodec.encode(saved), VehicleCodec.encode(car))
        }
    }

    @Test
    fun aStepAloneOnlyChangesWhatItShows() {
        val appearance = editDraft(saved, FormStep.APPEARANCE)
            .typing(ethanol = "", gasoline = "99").copy(name = "Branco", color = CarColor.WHITE)
        assertEquals(saved.copy(name = "Branco", color = CarColor.WHITE), save(appearance))

        val consumption = editDraft(saved, FormStep.CONSUMPTION)
            .copy(tank = "44", name = "", color = CarColor.WHITE)
        assertEquals(saved.copy(tankLiters = 44), save(consumption))
    }

    @Test
    fun aCarWithImpossibleConsumptionKeepsItWhileOnlyItsLookChanges() {
        val odd = saved.copy(consumption = Consumption.of(ethanol = null, gasoline = 39.3))
        val draft = editDraft(odd, FormStep.APPEARANCE).copy(body = VehicleBody.SUV)

        assertEquals(odd.copy(body = VehicleBody.SUV), save(draft, odd))
        assertEquals(FieldIssue.OUT_OF_RANGE, consumptionIssue(editDraft(odd, FormStep.CONSUMPTION).gasolineText, VehicleKind.CAR))
        assertEquals(FieldIssue.MISSING, consumptionIssue(editDraft(odd, FormStep.CONSUMPTION).ethanolText, VehicleKind.CAR))
    }

    @Test
    fun editWithoutAStepStartsAtConsumptionAndAStepEditHasNoOtherSteps() {
        assertEquals(FormStep.CONSUMPTION, editDraft(saved, null).step)
        assertNull(editDraft(saved, null).only)
        assertEquals(FormStep.APPEARANCE, editDraft(saved, FormStep.APPEARANCE).only)
        assertNull(editDraft(saved, FormStep.APPEARANCE).back())
    }

    @Test
    fun pickingAVersionFillsTheCityValuesAndSuggestsTheName() {
        val draft = newDraft("n").pickEntry(onix)

        assertEquals(FormStep.CONSUMPTION, draft.step)
        assertEquals("9,3" to "13,3", draft.ethanolText to draft.gasolineText)
        assertEquals("Onix 1.0", draft.name)
        val car = draft.toVehicle(null, null)
        assertEquals(UsageProfile.CITY, car.usage)
        assertEquals("10MT HB 1.0 - 12 V M-6 • 2024", car.version)
        assertEquals("Chevrolet" to "Onix", car.brand to car.model)
    }

    @Test
    fun pickingTheSameVersionAgainKeepsTheCorrectionsAndANameTheUserTypedStays() {
        val corrected = newDraft("n").pickEntry(onix).typing(ethanol = "8,5").copy(name = "Meu", nameTouched = true)

        val again = corrected.copy(step = FormStep.MODEL).pickEntry(onix)
        val other = corrected.pickEntry(entry(model = "Prisma"))

        assertEquals("8,5", again.ethanolText)
        assertEquals("9,3", other.ethanolText)
        assertEquals("Meu", other.name)
    }

    @Test
    fun changingUsageOnlyAsksWhenTheUserCorrectedAValue() {
        val filled = newDraft("n").pickEntry(onix)
        assertFalse(filled.wouldOverwrite(UsageProfile.ROAD))
        assertEquals("11,4" to "16,5", filled.applyUsage(UsageProfile.ROAD).run { ethanolText to gasolineText })

        val corrected = filled.typing(ethanol = "8,5")
        assertTrue(corrected.wouldOverwrite(UsageProfile.ROAD))
        assertNull(corrected.toVehicle(null, null).usage)
    }

    @Test
    fun aSavedCarWhoseValuesDidNotComeFromTheTableIsAskedBeforeBeingOverwritten() {
        val draft = editDraft(saved, FormStep.CONSUMPTION).copy(entry = onix)

        assertTrue(draft.wouldOverwrite(UsageProfile.ROAD))
    }

    @Test
    fun manualEntryDropsWhatCameFromTheVersionButKeepsWhatWasTyped() {
        val untouched = newDraft("n").pickEntry(onix).chooseManual(null)
        assertEquals(listOf("", "", ""), listOf(untouched.ethanolText, untouched.gasolineText, untouched.name))
        assertNull(untouched.entry)

        val corrected = newDraft("n").pickEntry(onix).typing(ethanol = "8,5").chooseManual(null)
        assertEquals("8,5", corrected.ethanolText)
        assertEquals("", corrected.toVehicle(null, null).brand.also { assertFalse(corrected.picked) })
    }

    @Test
    fun askingForTheConsumptionStepOfANewCarIsTypingByHand() {
        val draft = newDraft("n", FormStep.CONSUMPTION)

        assertEquals(FormStep.CONSUMPTION to true, draft.step to draft.manual)
        assertNull(draft.only)
        assertEquals(FormStep.MODEL, draft.back()?.step)
        assertFalse(draft.hasChanges(null))
    }

    @Test
    fun manualEntryOnASavedCarKeepsItAsItWas() {
        val manual = editDraft(saved, null).chooseManual(saved)
        val regretted = editDraft(saved, null).pickEntry(entry(model = "Prisma")).chooseManual(saved)

        assertEquals(saved, save(manual))
        assertEquals(saved, save(regretted))
    }

    @Test
    fun typedCarHasNoUsageAndAcceptsCommaOrDot() {
        val car = typed("9.3", "13,3").toVehicle(null, null)

        assertNull(car.usage)
        assertEquals(9.3 to 13.3, car.kmPerLiter(FuelType.ETHANOL) to car.kmPerLiter(FuelType.GASOLINE))
        assertNull(car.tankLiters)
    }

    @Test
    fun leavingOnlyAsksWhenSomethingWouldBeLost() {
        assertFalse(newDraft("n").copy(query = "onix", browseBrand = "Fiat").hasChanges(null))
        assertTrue(newDraft("n").copy(tank = "4").hasChanges(null))
        assertFalse(editDraft(saved, FormStep.APPEARANCE).hasChanges(saved))
        assertTrue(editDraft(saved, FormStep.APPEARANCE).copy(photoSelected = false).hasChanges(saved))
    }

    @Test
    fun backGoesUpOneLevelAtATime() {
        var draft: VehicleDraft? = newDraft("n").copy(
            step = FormStep.APPEARANCE, browseBrand = "Fiat", browseModel = "Argo", browseYear = "2024"
        )
        val visited = generateSequence { draft?.back().also { draft = it } }
            .map { listOf(it.step, it.browseBrand, it.browseModel, it.browseYear) }
            .toList()

        assertEquals(
            listOf(
                listOf(FormStep.CONSUMPTION, "Fiat", "Argo", "2024"),
                listOf(FormStep.MODEL, "Fiat", "Argo", "2024"),
                listOf(FormStep.MODEL, "Fiat", "Argo", null),
                listOf(FormStep.MODEL, "Fiat", null, null),
                listOf(FormStep.MODEL, null, null, null)
            ),
            visited
        )
    }

    @Test
    fun backFromAResultReturnsToTheSearchAndThenClearsIt() {
        val opened = newDraft("n").copy(query = "onix", browseBrand = "Chevrolet", browseModel = "Onix", browseYear = "2024")

        val results = requireNotNull(opened.back())
        assertEquals("onix" to null, results.query to results.browseBrand)
        assertEquals("", results.back()?.query)
    }

    @Test
    fun findsTheVersionOfASavedCarOnlyWhenItCanTellWhichOne() {
        val car = saved.copy(consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3), brand = "CHEVROLET")
        val namesake = onix.copy(ethanolCity = 8.0)

        assertEquals(onix, findEntry(listOf(namesake, onix), car))
        assertEquals(onix, findEntry(listOf(onix), car.withKmPerLiter(FuelType.GASOLINE, 12.0)))
        assertNull(findEntry(listOf(namesake, onix), car.withKmPerLiter(FuelType.GASOLINE, 12.0)))
        assertNull(findEntry(listOf(onix), car.copy(version = "digitada")))
    }

    /** É o que o Android faz com o estado salvo quando encerra o processo. */
    @Test
    fun theDraftSurvivesBeingSerialized() {
        val draft = newDraft("n").withKind(VehicleKind.MOTORCYCLE)
            .copy(engine = EngineType.GASOLINE, tank = "12", remindsGasoline = true, reminderText = "5000")
            .typing(gasoline = "42")
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(draft) }

        val restored = ObjectInputStream(bytes.toByteArray().inputStream()).use { it.readObject() }

        assertEquals(draft, restored)
    }

    /** Uma atualização do app no meio de um cadastro devolve o rascunho que a versão 1.0 gravou. */
    @Test
    fun aDraftSavedByTheFirstVersionIsStillRead() {
        val file = requireNotNull(javaClass.getResourceAsStream("/vehicle_draft_1_0.ser"))

        val restored = ObjectInputStream(file).use { it.readObject() } as VehicleDraft

        val expected = newDraft("antigo").pickEntry(onix).typingRoad(ethanol = "11")
            .copy(tank = "44", listScroll = ListScroll(SearchInput("onix"), 3, -8))
        assertEquals(expected, restored)
        assertEquals("10000", restored.reminderInterval)
    }

    @Test
    fun recognizesTheWritingOfTheOldTable() {
        val car = saved.copy(consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3), brand = "VW", model = "Doblo")
        val entry = onix.copy(brand = "Volkswagen", model = "Dobló", version = "1.4 - 16V A-6")

        assertEquals(entry, findEntry(listOf(entry), car.copy(version = "1.4-16V A -6 E-H • 2024")))
        assertNull(findEntry(listOf(entry), car.copy(version = "1.4-16V A-4 • 2024")))
        assertNull(findEntry(listOf(entry), car.copy(version = "1.4-16V A-6 • 2023")))
    }

    @Test
    fun theExactWritingWinsOverTheTolerantOne() {
        val plain = onix.copy(version = "Life 1.6")
        val marked = onix.copy(version = "Life 1.6 E-H", gasolineCity = 12.0)

        assertEquals(marked, findEntry(listOf(plain, marked), saved.copy(version = "Life 1.6 E-H • 2024")))
    }

    @Test
    fun onlyUntouchedSavedValuesAreCalledSaved() {
        val opened = editDraft(saved, null).copy(entry = onix)

        assertTrue(opened.overwritesUntouchedValues)
        assertFalse(opened.typing(ethanol = "8").overwritesUntouchedValues)
        assertFalse(newDraft("n").pickEntry(onix).typing(ethanol = "8").overwritesUntouchedValues)
    }

    @Test
    fun aCarTypedByHandIsStillTypedWhenEdited() {
        val typed = saved.copy(version = "")

        assertTrue(editDraft(typed, null).isTyped(typed))
        assertFalse(editDraft(saved, null).isTyped(saved))
        assertTrue(newDraft("n", FormStep.CONSUMPTION).isTyped(null))
        assertFalse(newDraft("n").pickEntry(onix).isTyped(null))
    }

    @Test
    fun lookingAtThePhotoTabIsNotAChange() {
        val drawing = saved.copy(photoPath = null)

        assertFalse(editDraft(drawing, FormStep.APPEARANCE).copy(photoSelected = true).hasChanges(drawing))
    }

    @Test
    fun recognizesAModelThatLostItsYearMark() {
        val entry = onix.copy(brand = "Ford", model = "Ka", version = "(5 Portas) 1.0-12V SE M-5")
        val car = saved.copy(
            consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3), brand = "FORD",
            model = "KA (5 Portas) (MY19)", version = "1.0-12V SE M-5 • 2024"
        )

        assertEquals(entry, findEntry(listOf(entry), car))
        assertNull(findEntry(listOf(entry), car.withKmPerLiter(FuelType.GASOLINE, 12.0)))
    }

    @Test
    fun recognizesAVersionThatWasInTheModelField() {
        val entry = onix.copy(model = "Novo Onix", version = "1.0MT LT 1.0L - 8V M-6")
        val car = saved.copy(
            consumption = Consumption.of(ethanol = 11.4, gasoline = 16.5), model = "1.0MT LT",
            version = "1.0L - 8V M-6 • 2024"
        )

        assertEquals(entry, findEntry(listOf(entry), car))
    }

    @Test
    fun refusesToChooseBetweenTablesThatOnlyDifferElsewhere() {
        val car = saved.copy(consumption = Consumption.of(ethanol = 9.3, gasoline = 13.3), version = "1.6 • 2024")
        val first = onix.copy(version = "1.6")
        val second = first.copy(gasolineRoad = 12.2)

        assertNull(findEntry(listOf(first, second), car))
        assertEquals(first, findEntry(listOf(first, first.copy()), car))
    }

    /** Quem passou a usar o consumo medido não tem tipo de uso, mas veio da tabela. */
    @Test
    fun savingAMeasuredCarWithoutTouchingItChangesNothing() {
        val fromTable = newDraft("n").pickEntry(onix).toVehicle(null, null)
        val measured = fromTable.withMeasuredConsumption(FuelType.ETHANOL, 8.4)

        listOf(null, FormStep.MODEL, FormStep.CONSUMPTION, FormStep.APPEARANCE).forEach { step ->
            val opened = editDraft(measured, step)
            assertEquals("$step", measured, save(opened, measured))
            // O catálogo chega depois e reconhece a versão.
            assertEquals("$step", measured, save(opened.copy(entry = onix), measured))
            assertFalse("$step", opened.asksRoad(measured))
        }
    }

    @Test
    fun correctingAMeasuredCarByHandDropsTheTableRoutes() {
        val measured = newDraft("n").pickEntry(onix).toVehicle(null, null)
            .withMeasuredConsumption(FuelType.ETHANOL, 8.4)
        val corrected = editDraft(measured, null).typing(ethanol = "8")

        assertTrue(corrected.asksRoad(measured))
        assertNull(save(corrected, measured).city)
    }

    @Test
    fun editingAVehicleWithAnotherEngineKeepsWhatItIs() {
        val biz = saved.copy(
            engine = EngineType.GASOLINE,
            consumption = Consumption.of(gasoline = 52.345),
            road = Consumption.of(gasoline = 58.0),
            body = VehicleBody.SCOOTER,
            tankLiters = 5
        )
        val hilux = saved.copy(engine = EngineType.DIESEL, consumption = Consumption.of(diesel = 10.55), tankLiters = 80)

        listOf(biz, hilux).forEach { vehicle ->
            listOf(null, FormStep.CONSUMPTION, FormStep.APPEARANCE).forEach { step ->
                assertEquals("$step", vehicle, save(editDraft(vehicle, step), vehicle))
            }
        }
        val measured = editDraft(hilux, FormStep.CONSUMPTION).typing(diesel = "9,8")
        assertEquals(hilux.copy(consumption = Consumption.of(diesel = 9.8)), save(measured, hilux))
        assertNull(findEntry(listOf(onix), biz))
    }

    @Test
    fun pickingATableVersionMakesAnyVehicleAFlexCarUntilTheUserGivesUp() {
        val biz = saved.copy(
            engine = EngineType.GASOLINE, consumption = Consumption.of(gasoline = 52.0), body = VehicleBody.SCOOTER
        )
        val picked = editDraft(biz, null).pickEntry(onix)

        val car = save(picked, biz)
        assertEquals(EngineType.FLEX to VehicleBody.HATCH, car.engine to car.body)
        assertEquals(biz, save(picked.chooseManual(biz), biz))
    }

    @Test
    fun aMotorcycleIsRegisteredByHand() {
        val chosen = newDraft("n").withKind(VehicleKind.MOTORCYCLE)
        assertTrue(chosen.choosesKind)
        assertFalse(chosen.hasChanges(null))

        val biz = chosen.chooseManual(null).copy(engine = EngineType.GASOLINE, body = VehicleBody.SCOOTER, name = "Biz", tank = "5")
            .typing(gasoline = "52")
        assertTrue(biz.hasChanges(null))
        assertEquals(
            Vehicle("n", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 52.0), body = VehicleBody.SCOOTER, tankLiters = 5),
            biz.toVehicle(null, null)
        )
    }

    @Test
    fun changingTheKindKeepsWhatWasTypedAndDropsWhatTheOtherKindDoesNotHave() {
        val car = newDraft("n").chooseManual(null).typing(diesel = "10,5")
            .copy(engine = EngineType.DIESEL, tank = "80", body = VehicleBody.PICKUP, color = CarColor.BLACK)

        val motorcycle = car.withKind(VehicleKind.MOTORCYCLE)

        assertEquals(EngineType.FLEX to VehicleBody.STREET, motorcycle.engine to motorcycle.body)
        assertEquals("80" to CarColor.BLACK, motorcycle.tank to motorcycle.color)
        assertEquals("10,5", motorcycle.consumption[FuelType.DIESEL])
        assertEquals(car, car.withKind(VehicleKind.CAR))
    }

    @Test
    fun aTableVersionDoesNotFollowToAMotorcycle() {
        val back = requireNotNull(newDraft("n").pickEntry(onix).back()).withKind(VehicleKind.MOTORCYCLE)

        assertEquals(FormStep.MODEL, back.step)
        assertNull(back.entry)
        assertFalse(back.picked)
        assertEquals(listOf("", "", ""), listOf(back.ethanolText, back.gasolineText, back.name))
    }

    @Test
    fun theKindIsOnlyChosenOnANewVehicleWithoutATableVersion() {
        assertTrue(newDraft("n", FormStep.CONSUMPTION).choosesKind)
        assertFalse(newDraft("n").pickEntry(onix).choosesKind)
        assertFalse(editDraft(saved, null).copy(step = FormStep.MODEL).choosesKind)
        assertFalse(editDraft(saved, null).chooseManual(saved).choosesKind)
    }

    @Test
    fun backFromTheMotorcycleSkipsTheHiddenSearch() {
        assertNull(newDraft("n").copy(query = "onix", browseBrand = "Fiat").withKind(VehicleKind.MOTORCYCLE).back())
    }

    @Test
    fun changingTheEngineWarnsAboutWhatWillNotBeSavedAndGivesItBack() {
        val flex = typed("9,3", "13,3")
        assertFalse(flex.leavesConsumptionOut)

        val gasoline = flex.copy(engine = EngineType.GASOLINE)

        assertTrue(gasoline.leavesConsumptionOut)
        assertEquals(Consumption.of(gasoline = 13.3), gasoline.toVehicle(null, null).consumption)
        assertEquals(flex, gasoline.copy(engine = EngineType.FLEX))
        assertFalse(newDraft("n").chooseManual(null).copy(engine = EngineType.DIESEL).leavesConsumptionOut)
    }

    /** O campo escondido de outro motor não pode cobrar os que estão à vista. */
    @Test
    fun roadOfAnotherEngineDoesNotMakeThisOneRequired() {
        val draft = newDraft("n").chooseManual(null).typingRoad(ethanol = "11").copy(engine = EngineType.GASOLINE)

        assertNull(draft.roadIssue(""))
        assertEquals(FieldIssue.MISSING, draft.copy(engine = EngineType.FLEX).roadIssue(""))
    }

    @Test
    fun aVehicleThatIsNotFlexWasTypedEvenWithATableVersion() {
        val diesel = saved.copy(engine = EngineType.DIESEL, consumption = Consumption.of(diesel = 10.0))

        assertTrue(editDraft(diesel, null).isTyped(diesel))
    }

    @Test
    fun theReminderIsOffUntilAskedAndSuggestsAnInterval() {
        val draft = typed("9,3", "13,3")
        assertNull(draft.toVehicle(null, null).gasolineReminderKm)

        val on = draft.copy(remindsGasoline = true)
        assertTrue(on.hasChanges(null))
        assertEquals(10_000, on.toVehicle(null, null).gasolineReminderKm)
        assertEquals(5_000, on.copy(reminderText = "5000").toVehicle(null, null).gasolineReminderKm)
    }

    @Test
    fun onlyAFlexEngineIsReminded() {
        val draft = typed("9,3", "13,3").copy(remindsGasoline = true, reminderText = "")

        assertNull(draft.copy(engine = EngineType.GASOLINE).toVehicle(null, null).gasolineReminderKm)
    }

    @Test
    fun reminderIntervalIsValidated() {
        assertEquals(FieldIssue.MISSING, reminderIssue(" "))
        assertEquals(FieldIssue.OUT_OF_RANGE, reminderIssue("999"))
        assertNull(reminderIssue("10000"))
    }

    @Test
    fun aSavedReminderComesBackAsItWas() {
        val reminded = saved.copy(gasolineReminderKm = 5_000)

        assertEquals(reminded, save(editDraft(reminded, FormStep.CONSUMPTION), reminded))
        assertFalse(editDraft(reminded, null).hasChanges(reminded))
    }

    @Test
    fun rangesFollowTheKindOfVehicle() {
        assertNull(consumptionIssue("52", VehicleKind.MOTORCYCLE))
        assertEquals(FieldIssue.OUT_OF_RANGE, tankIssue("50", VehicleKind.MOTORCYCLE))
    }

    @Test
    fun fieldsAreValidatedByTheDocumentedRanges() {
        assertNull(consumptionIssue("3", VehicleKind.CAR))
        assertEquals(FieldIssue.OUT_OF_RANGE, consumptionIssue("30,1", VehicleKind.CAR))
        assertNull(tankIssue("", VehicleKind.CAR))
        assertEquals(FieldIssue.OUT_OF_RANGE, tankIssue("251", VehicleKind.CAR))
        assertEquals(FieldIssue.MISSING, nameIssue("  "))
    }
}
