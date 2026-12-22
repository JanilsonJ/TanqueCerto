package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.VehicleCodec
import com.tanquecerto.app.data.catalog.entry
import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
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
        gasolineKmPerLiter = 13.333,
        ethanolKmPerLiter = 9.305,
        brand = "Chevrolet",
        model = "Onix",
        version = "10MT HB 1.0 - 12 V M-6 • 2024",
        tankLiters = null,
        usage = null,
        body = CarBody.SEDAN,
        color = CarColor.BLUE,
        photoPath = "/fotos/a.jpg"
    )

    private fun save(draft: VehicleDraft, original: Vehicle? = saved) = draft.toVehicle(original, draft.photoPath)

    private fun typed(ethanol: String, gasoline: String) =
        newDraft("n").chooseManual(null).copy(ethanol = ethanol, gasoline = gasoline, name = "Meu")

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
            .copy(name = "Branco", color = CarColor.WHITE, ethanol = "", gasoline = "99")
        assertEquals(saved.copy(name = "Branco", color = CarColor.WHITE), save(appearance))

        val consumption = editDraft(saved, FormStep.CONSUMPTION)
            .copy(tank = "44", name = "", color = CarColor.WHITE)
        assertEquals(saved.copy(tankLiters = 44), save(consumption))
    }

    @Test
    fun aCarWithImpossibleConsumptionKeepsItWhileOnlyItsLookChanges() {
        val odd = saved.copy(gasolineKmPerLiter = 39.3, ethanolKmPerLiter = null)
        val draft = editDraft(odd, FormStep.APPEARANCE).copy(body = CarBody.SUV)

        assertEquals(odd.copy(body = CarBody.SUV), save(draft, odd))
        assertEquals(FieldIssue.OUT_OF_RANGE, consumptionIssue(editDraft(odd, FormStep.CONSUMPTION).gasoline))
        assertEquals(FieldIssue.MISSING, consumptionIssue(editDraft(odd, FormStep.CONSUMPTION).ethanol))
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
        assertEquals("9,3" to "13,3", draft.ethanol to draft.gasoline)
        assertEquals("Onix 1.0", draft.name)
        val car = draft.toVehicle(null, null)
        assertEquals(UsageProfile.CITY, car.usage)
        assertEquals("10MT HB 1.0 - 12 V M-6 • 2024", car.version)
        assertEquals("Chevrolet" to "Onix", car.brand to car.model)
    }

    @Test
    fun pickingTheSameVersionAgainKeepsTheCorrectionsAndANameTheUserTypedStays() {
        val corrected = newDraft("n").pickEntry(onix).copy(ethanol = "8,5", name = "Meu", nameTouched = true)

        val again = corrected.copy(step = FormStep.MODEL).pickEntry(onix)
        val other = corrected.pickEntry(entry(model = "Prisma"))

        assertEquals("8,5", again.ethanol)
        assertEquals("9,3", other.ethanol)
        assertEquals("Meu", other.name)
    }

    @Test
    fun changingUsageOnlyAsksWhenTheUserCorrectedAValue() {
        val filled = newDraft("n").pickEntry(onix)
        assertFalse(filled.wouldOverwrite(UsageProfile.ROAD))
        assertEquals("11,4" to "16,5", filled.applyUsage(UsageProfile.ROAD).run { ethanol to gasoline })

        val corrected = filled.copy(ethanol = "8,5")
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
        assertEquals(listOf("", "", ""), listOf(untouched.ethanol, untouched.gasoline, untouched.name))
        assertNull(untouched.entry)

        val corrected = newDraft("n").pickEntry(onix).copy(ethanol = "8,5").chooseManual(null)
        assertEquals("8,5", corrected.ethanol)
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
        assertEquals(9.3 to 13.3, car.ethanolKmPerLiter to car.gasolineKmPerLiter)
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
        val car = saved.copy(gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3, brand = "CHEVROLET")
        val namesake = onix.copy(ethanolCity = 8.0)

        assertEquals(onix, findEntry(listOf(namesake, onix), car))
        assertEquals(onix, findEntry(listOf(onix), car.copy(gasolineKmPerLiter = 12.0)))
        assertNull(findEntry(listOf(namesake, onix), car.copy(gasolineKmPerLiter = 12.0)))
        assertNull(findEntry(listOf(onix), car.copy(version = "digitada")))
    }

    /** É o que o Android faz com o estado salvo quando encerra o processo. */
    @Test
    fun theDraftSurvivesBeingSerialized() {
        val draft = newDraft("n").pickEntry(onix).applyUsage(UsageProfile.ROAD).copy(tank = "44")
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(draft) }

        val restored = ObjectInputStream(bytes.toByteArray().inputStream()).use { it.readObject() }

        assertEquals(draft, restored)
    }

    @Test
    fun recognizesTheWritingOfTheOldTable() {
        val car = saved.copy(gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3, brand = "VW", model = "Doblo")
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
        assertFalse(opened.copy(ethanol = "8").overwritesUntouchedValues)
        assertFalse(newDraft("n").pickEntry(onix).copy(ethanol = "8").overwritesUntouchedValues)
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
            gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3, brand = "FORD",
            model = "KA (5 Portas) (MY19)", version = "1.0-12V SE M-5 • 2024"
        )

        assertEquals(entry, findEntry(listOf(entry), car))
        assertNull(findEntry(listOf(entry), car.copy(gasolineKmPerLiter = 12.0)))
    }

    @Test
    fun recognizesAVersionThatWasInTheModelField() {
        val entry = onix.copy(model = "Novo Onix", version = "1.0MT LT 1.0L - 8V M-6")
        val car = saved.copy(
            gasolineKmPerLiter = 16.5, ethanolKmPerLiter = 11.4, model = "1.0MT LT",
            version = "1.0L - 8V M-6 • 2024"
        )

        assertEquals(entry, findEntry(listOf(entry), car))
    }

    @Test
    fun refusesToChooseBetweenTablesThatOnlyDifferElsewhere() {
        val car = saved.copy(gasolineKmPerLiter = 13.3, ethanolKmPerLiter = 9.3, version = "1.6 • 2024")
        val first = onix.copy(version = "1.6")
        val second = first.copy(gasolineRoad = 12.2)

        assertNull(findEntry(listOf(first, second), car))
        assertEquals(first, findEntry(listOf(first, first.copy()), car))
    }

    @Test
    fun fieldsAreValidatedByTheDocumentedRanges() {
        assertNull(consumptionIssue("3"))
        assertEquals(FieldIssue.OUT_OF_RANGE, consumptionIssue("30,1"))
        assertNull(tankIssue(""))
        assertEquals(FieldIssue.OUT_OF_RANGE, tankIssue("251"))
        assertEquals(FieldIssue.MISSING, nameIssue("  "))
    }
}
