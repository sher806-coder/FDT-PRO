package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldWorkflowHelpersTest {

    @Test
    fun incrementChainage_handlesPlusAndKmRollover() {
        assertEquals("0+125", FieldWorkflowHelpers.incrementChainage("0+100", 25.0))
        assertEquals("Ch 2+005 CL", FieldWorkflowHelpers.incrementChainage("Ch 1+980 CL", 25.0))
        assertEquals("125m", FieldWorkflowHelpers.incrementChainage("100m", 25.0))
        assertEquals("", FieldWorkflowHelpers.incrementChainage("   ", 25.0))
    }

    @Test
    fun parseVoiceDensityReading_extractsKeywordsAndSpokenNumbers() {
        val r1 = FieldWorkflowHelpers.parseVoiceDensityReading("wet 2.28 moisture 7.5")
        assertEquals(2.28, r1.wetDensity ?: 0.0, 0.001)
        assertEquals(7.5, r1.moistureContentPct ?: 0.0, 0.01)

        val r2 = FieldWorkflowHelpers.parseVoiceDensityReading("wet density two point three one water 6.4 mdd 2.20")
        assertEquals(2.31, r2.wetDensity ?: 0.0, 0.01)
        assertEquals(6.4, r2.moistureContentPct ?: 0.0, 0.01)
        assertEquals(2.20, r2.mdd ?: 0.0, 0.01)

        val r3 = FieldWorkflowHelpers.parseVoiceDensityReading("2.29 8.2")
        assertEquals(2.29, r3.wetDensity ?: 0.0, 0.001)
        assertEquals(8.2, r3.moistureContentPct ?: 0.0, 0.01)

        val empty = FieldWorkflowHelpers.parseVoiceDensityReading("hello world")
        assertTrue(!empty.hasAnyValue)
        assertNull(empty.wetDensity)
    }
}
