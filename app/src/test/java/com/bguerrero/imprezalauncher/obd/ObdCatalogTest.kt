package com.bguerrero.imprezalauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdCatalogTest {

    @Test
    fun parsesElm327DataLinesAndIgnoresEcho() {
        val raw = "010C\rSEARCHING...\r41 0C 1A F8\rNO DATA\r"
        val lines = Elm327.dataLines(raw, "010C")
        assertEquals(listOf("410C1AF8"), lines)
    }

    @Test
    fun estimatesReasonablePowerAndTorqueAtPeakLoad() {
        val pair = ObdCatalog.estimatePowerAndTorque(
            loadPct = 100.0,
            rpm = 6200.0,
            mafGps = null,
            maxPowerHp = 148,
            maxPowerRpm = 6200,
            maxTorqueNm = 196,
            maxTorqueRpm = 4200,
        )
        assertNotNull(pair)
        assertTrue(pair!!.second in 140.0..150.0)
        assertTrue(pair.first in 160.0..176.0)
    }

    @Test
    fun estimatesAltitudeFromBarometricPressure() {
        val seaLevel = ObdCatalog.estimateAltitudeMeters(101.325)
        assertTrue(seaLevel in -5.0..5.0)
        // A 83 kPa (Cali / Saladito ~1650 m s. n. m.)
        val caliHills = ObdCatalog.estimateAltitudeMeters(83.0)
        assertTrue(caliHills in 1600.0..1700.0)
    }
}
