package com.tanquecerto.app.data.catalog

import com.tanquecerto.app.data.catalog.Transmission.AUTOMATIC
import com.tanquecerto.app.data.catalog.Transmission.MANUAL
import org.junit.Assert.assertEquals
import org.junit.Test

class VersionDetailsTest {

    @Test
    fun readsTransmissionGearsAndEngine() {
        check("10MT HB 1.0 - 12 V M-6", MANUAL, 6, 1.0)
        check("LS1 1.4L-8V MT-5 (MY18)", MANUAL, 5, 1.4)
        check("1.6-16V Stepway MTA-5 E-H", AUTOMATIC, 5, 1.6)
        check("2.0-16V Dynamique A4", AUTOMATIC, 4, 2.0)
        check("1.6 - 16V DCT 7", AUTOMATIC, 7, 1.6)
        check("2.0-16V M35i A-8", AUTOMATIC, 8, 2.0)
    }

    @Test
    fun leavesGearsOutForContinuouslyVariableAndHybrid() {
        check("ALLUR T200 1.0-12V T CVT-7", AUTOMATIC, null, 1.0)
        check("PRO 1.5T -16V CVT", AUTOMATIC, null, 1.5)
        check("HEV1 FLEX 1.5-16V DHT-1A - 2", AUTOMATIC, null, 1.5)
    }

    @Test
    fun readsNotationWithoutGears() {
        check("SENSE AT 1.0 12V DCT", AUTOMATIC, null, 1.0)
        check("PLUS TA 1.0T A", AUTOMATIC, null, 1.0)
    }

    @Test
    fun leavesOutWhatItDoesNotRecognise() {
        check("M Sport Flex", null, null, null)
        check("200TSI Highline", null, null, null)
    }

    private fun check(version: String, transmission: Transmission?, gears: Int?, engine: Double?) {
        assertEquals(version, VersionDetails(transmission, gears, engine), VersionDetails.parse(version))
    }

    @Test
    fun titleLosesTheEngineAndGearboxOnlyWhenTheWholeEndIsKnown() {
        fun title(version: String) = VersionDetails.title(version)

        assertEquals(VersionTitle("10MT HB", turbo = false), title("10MT HB 1.0 - 12 V M-6"))
        assertEquals(VersionTitle("10TAT RS", turbo = true), title("10TAT RS 1.0T - 12 V A-6"))
        assertEquals(VersionTitle("Vision", turbo = true), title("Vision 1.0-12V T A-6"))
        assertEquals(VersionTitle("ALTIS 20", turbo = false), title("ALTIS 20 2.0 - 16V CVT"))
        assertEquals(VersionTitle("DRIVE 1.3-8V M-5 (X)", turbo = false), title("DRIVE 1.3-8V M-5 (X)"))
        assertEquals(VersionTitle("1.6 16V", turbo = false), title("1.6 16V"))
    }
}
