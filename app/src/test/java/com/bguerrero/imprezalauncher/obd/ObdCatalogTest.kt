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
    fun estimatesReasonablePowerAtPeakLoad() {
        val hp = ObdCatalog.estimatePowerHp(
            loadPct = 100.0,
            rpm = 6200.0,
            mafGps = null,
            maxPowerHp = 148,
        )
        assertNotNull(hp)
        assertTrue(hp!! in 140.0..150.0)
    }
}
