package com.terrapath.app.domain.gis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AltitudeFilterTest {

    @Test
    fun parsesNmeaGgaTrueMslAltitude() {
        val gngga = "\$GNGGA,123519,0533.123,N,09519.456,E,1,08,0.9,14.2,M,-33.5,M,,*47"
        val parsed = AltitudeFilter.parseNmeaGgaMslAltitude(gngga)
        assertNotNull(parsed)
        assertEquals(14.2, parsed!!, 0.01)

        val noFix = "\$GNGGA,123519,0533.123,N,09519.456,E,0,00,99.9,14.2,M,-33.5,M,,*47"
        assertNull(AltitudeFilter.parseNmeaGgaMslAltitude(noFix))
    }

    @Test
    fun smoothsOutSingleMultipathSpikeAndClampsCoastalNegativeNoise() {
        val filter = AltitudeFilter()
        val baseTime = 1_700_000_000_000L

        val first = filter.update(-4.5, verticalAccuracyMeters = 8f, timestampMs = baseTime)!!
        assertEquals(0.0, first, 0.01)

        filter.reset()
        filter.update(100.0, verticalAccuracyMeters = 6f, timestampMs = baseTime)
        filter.update(101.0, verticalAccuracyMeters = 6f, timestampMs = baseTime + 3000L)
        val afterSpike = filter.update(280.0, verticalAccuracyMeters = 6f, timestampMs = baseTime + 6000L)!!
        assertTrue("Spike should not jump altitude above 110m, got $afterSpike", afterSpike < 110.0)
    }
}
