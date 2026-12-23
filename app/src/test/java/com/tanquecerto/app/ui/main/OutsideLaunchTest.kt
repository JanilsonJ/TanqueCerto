package com.tanquecerto.app.ui.main

import com.tanquecerto.app.ui.about.AboutActivity
import com.tanquecerto.app.ui.backup.ImportActivity
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.history.PriceHistoryActivity
import com.tanquecerto.app.ui.result.ResultActivity
import com.tanquecerto.app.ui.screenshot.ScreenshotActivity
import com.tanquecerto.app.ui.settings.SettingsActivity
import com.tanquecerto.app.ui.trip.TripActivity
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutsideLaunchTest {
    private fun unfinished(top: Class<*>) = hasUnfinishedWork(OpenScreens(top.name, topIsOurs = true))

    @Test
    fun aClosedAppHasNothingToLose() {
        assertFalse(hasUnfinishedWork(null))
    }

    @Test
    fun screensThatOnlyShowThingsCanBeClosed() {
        assertFalse(unfinished(MainActivity::class.java))
        assertFalse(unfinished(SettingsActivity::class.java))
        assertFalse(unfinished(AboutActivity::class.java))
    }

    @Test
    fun whatThePersonStartedIsNeverClosed() {
        listOf(
            VehicleFormActivity::class.java,
            RefuelActivity::class.java,
            ScreenshotActivity::class.java,
            ImportActivity::class.java,
            TripActivity::class.java
        ).forEach { assertTrue(it.simpleName, unfinished(it)) }
    }

    @Test
    fun aPickerOfAnotherAppBelongsToTheScreenThatCalledIt() {
        assertTrue(hasUnfinishedWork(OpenScreens("com.galeria.Picker", topIsOurs = false)))
    }

    @Test
    fun screensThatOpenThePriceFieldsMayHaveTypedPrices() {
        assertTrue(unfinished(ResultActivity::class.java))
        assertTrue(unfinished(PriceHistoryActivity::class.java))
    }
}
