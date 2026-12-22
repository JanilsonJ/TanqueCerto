package com.tanquecerto.app.ui.home

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompareFormTest {
    private fun form(ethanol: String = "", regular: String = "", premium: String = "") =
        CompareForm(
            mapOf(Fuel.ETHANOL to ethanol, Fuel.REGULAR to regular, Fuel.PREMIUM to premium), EngineType.FLEX
        )

    @Test
    fun needsEthanolAndAtLeastOneGasoline() {
        assertEquals(
            mapOf(Fuel.ETHANOL to PriceError.Missing(FuelType.ETHANOL), Fuel.REGULAR to PriceError.Missing(FuelType.GASOLINE)),
            form().errors()
        )
        assertEquals(mapOf(Fuel.REGULAR to PriceError.Missing(FuelType.GASOLINE)), form(ethanol = "4,09").errors())
        assertEquals(mapOf(Fuel.ETHANOL to PriceError.Missing(FuelType.ETHANOL)), form(regular = "6,19").errors())
        assertNull(form(ethanol = "4,09").prices())
    }

    @Test
    fun premiumAloneIsEnough() {
        val prices = form(ethanol = "4.09", premium = "6,399").prices()!!

        assertEquals(mapOf(Fuel.ETHANOL to PricePerLiter(4090), Fuel.PREMIUM to PricePerLiter(6399)), prices.byFuel)
    }

    @Test
    fun aFilledFieldMustBeInRange() {
        val form = form(ethanol = "0,50", regular = "6,19", premium = "20")

        assertEquals(
            mapOf(Fuel.ETHANOL to PriceError.OutOfRange, Fuel.PREMIUM to PriceError.OutOfRange),
            form.errors()
        )
        assertNull(form.formatError(Fuel.REGULAR))
        assertNull(form(ethanol = "").formatError(Fuel.ETHANOL))
    }

    @Test
    fun anInvalidPremiumDoesNotAlsoAskForGasoline() {
        assertEquals(
            mapOf(Fuel.PREMIUM to PriceError.OutOfRange),
            form(ethanol = "4,09", premium = "99").errors()
        )
    }

    @Test
    fun oneFuelTypeNeedsJustOnePrice() {
        fun diesel(common: String = "", s10: String = "") =
            CompareForm(mapOf(Fuel.DIESEL to common, Fuel.DIESEL_S10 to s10), EngineType.DIESEL)

        assertEquals(mapOf(Fuel.DIESEL to PriceError.Missing(FuelType.DIESEL)), diesel().errors())
        assertEquals(mapOf(Fuel.DIESEL_S10 to PricePerLiter(6190)), diesel(s10 = "6,19").prices()!!.byFuel)
        assertEquals(mapOf(Fuel.DIESEL_S10 to PriceError.OutOfRange), diesel(s10 = "99").errors())
    }
}
