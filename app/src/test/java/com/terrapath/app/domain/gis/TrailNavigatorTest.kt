package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailNavigatorTest {

    @Test
    fun bearingDueNorthIsZeroAndDueEastIsNinety() {
        val north = TrailNavigator.computeBearingDegrees(5.0, 95.5, 5.1, 95.5)
        assertEquals(0f, north, 1.0f)

        val east = TrailNavigator.computeBearingDegrees(5.0, 95.5, 5.0, 95.6)
        assertEquals(90f, east, 1.0f)
    }

    @Test
    fun classifiesStraightRightLeftAndUTurnCorrectly() {
        assertEquals(TurnDirection.STRAIGHT, TrailNavigator.classifyTurn(10f, 100.0))
        assertEquals(TurnDirection.TURN_RIGHT, TrailNavigator.classifyTurn(90f, 100.0))
        assertEquals(TurnDirection.TURN_LEFT, TrailNavigator.classifyTurn(-90f, 100.0))
        assertEquals(TurnDirection.U_TURN, TrailNavigator.classifyTurn(175f, 100.0))
        assertEquals(TurnDirection.ARRIVED, TrailNavigator.classifyTurn(0f, 10.0))
    }

    @Test
    fun navigateAlongRoute_guidesBackWhenOffTrailAndAheadWhenOnTrail() {
        val route = listOf(
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 100.0, accuracy = 5f, speed = 1f, timestamp = 1000L),
            TrackPoint(trackId = 1, latitude = 5.4410, longitude = 95.6500, altitude = 120.0, accuracy = 5f, speed = 1f, timestamp = 2000L),
            TrackPoint(trackId = 1, latitude = 5.4420, longitude = 95.6500, altitude = 140.0, accuracy = 5f, speed = 1f, timestamp = 3000L)
        )

        val onTrail = TrailNavigator.navigateAlongRoute(
            routeName = "Jalur Puncak",
            routePoints = route,
            currentLat = 5.4405,
            currentLng = 95.6500,
            currentHeadingDeg = 0f
        )
        assertNotNull(onTrail)
        assertTrue(onTrail!!.isOnTrail)
        assertEquals(TurnDirection.STRAIGHT, onTrail.turnDirection)

        val offTrail = TrailNavigator.navigateAlongRoute(
            routeName = "Jalur Puncak",
            routePoints = route,
            currentLat = 5.4410,
            currentLng = 95.6505,
            currentHeadingDeg = 0f
        )!!
        assertFalse(offTrail.isOnTrail)
        assertTrue(offTrail.offTrailDistanceMeters > 45.0)
        assertEquals(TurnDirection.TURN_LEFT, offTrail.turnDirection)
    }

    @Test
    fun estimateHikingDuration_followsNaismithRule() {
        val twoHoursMs = TrailNavigator.estimateHikingDurationMs(
            distanceMeters = 4_000.0,
            elevationGainMeters = 600.0
        )
        assertEquals(7_200_000L, twoHoursMs)
    }
}
