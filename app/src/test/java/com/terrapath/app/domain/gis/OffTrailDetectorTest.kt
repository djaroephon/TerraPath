package com.terrapath.app.domain.gis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OffTrailDetectorTest {

    @Test
    fun triggersAlertOnlyAfterTwoConsecutiveReadingsBeyond35Meters() {
        val detector = OffTrailDetector(
            thresholdMeters = 35.0,
            consecutiveThreshold = 2
        )

        val loaded = detector.loadReferenceRoute(
            name = "Jalur Seulawah Agam",
            coordinatesLatLng = listOf(
                5.4400 to 95.6500,
                5.4500 to 95.6500
            )
        )
        assertTrue(loaded)

        val onTrail = detector.evaluatePosition(5.4450, 95.6500)
        assertNotNull(onTrail)
        assertTrue(onTrail!!.distanceToRouteMeters < 1.0)
        assertFalse(onTrail.shouldTriggerAlert)

        val firstOff = detector.evaluatePosition(5.4450, 95.6505)!!
        assertTrue(firstOff.distanceToRouteMeters > 45.0)
        assertEquals(1, firstOff.consecutiveExceedCount)
        assertFalse(firstOff.shouldTriggerAlert)

        val secondOff = detector.evaluatePosition(5.4452, 95.6505)!!
        assertTrue(secondOff.distanceToRouteMeters > 45.0)
        assertEquals(2, secondOff.consecutiveExceedCount)
        assertTrue(secondOff.shouldTriggerAlert)

        val backOnTrail = detector.evaluatePosition(5.4454, 95.65005)!!
        assertTrue(backOnTrail.distanceToRouteMeters < 10.0)
        assertEquals(0, backOnTrail.consecutiveExceedCount)
        assertFalse(backOnTrail.shouldTriggerAlert)
    }
}
