package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathTest {

    @Test
    fun haversineDistance_oneDegreeLatitudeIsApprox111km() {
        val dist = GeoMath.haversineDistanceMeters(5.0, 95.5, 6.0, 95.5)
        assertEquals(111_195.0, dist, 200.0)
    }

    @Test
    fun computeStats_calculatesDistanceElevationGainAndMovingVsResting() {
        val baseTime = 1_700_000_000_000L
        val points = listOf(
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 1000.0, accuracy = 6f, speed = 1.0f, timestamp = baseTime),
            TrackPoint(trackId = 1, latitude = 5.4410, longitude = 95.6500, altitude = 1025.0, accuracy = 5f, speed = 1.8f, timestamp = baseTime + 60_000L),
            TrackPoint(trackId = 1, latitude = 5.4410, longitude = 95.6500, altitude = 1026.0, accuracy = 5f, speed = 0.0f, timestamp = baseTime + 240_000L),
            TrackPoint(trackId = 1, latitude = 5.4420, longitude = 95.6500, altitude = 1060.0, accuracy = 5f, speed = 1.8f, timestamp = baseTime + 300_000L)
        )

        val stats = GeoMath.computeStats(points)
        assertTrue(stats.totalDistanceMeters in 215.0..230.0)
        assertEquals(60.0, stats.elevationGainMeters, 0.5)
        assertEquals(1060.0, stats.maxAltitudeMeters, 0.1)
        assertEquals(120_000L, stats.movingDurationMs)
        assertEquals(180_000L, stats.restingDurationMs)
    }

    @Test
    fun computeStats_ignoresStationaryGpsVerticalDrift() {
        val baseTime = 1_700_000_000_000L
        val stationaryNoisyPoints = listOf(
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 15.0, accuracy = 8f, speed = 0f, timestamp = baseTime),
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 30.0, accuracy = 8f, speed = 0f, timestamp = baseTime + 5_000L),
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 12.0, accuracy = 8f, speed = 0f, timestamp = baseTime + 10_000L),
            TrackPoint(trackId = 1, latitude = 5.4400, longitude = 95.6500, altitude = 28.0, accuracy = 8f, speed = 0f, timestamp = baseTime + 15_000L)
        )
        val stats = GeoMath.computeStats(stationaryNoisyPoints)
        assertEquals(0.0, stats.elevationGainMeters, 0.01)
    }

    @Test
    fun barometerCalibration_matchesKnownAltitude() {
        val measuredHpa = 845.0f
        val knownMdpl = 1520.0
        val qnh = GeoMath.calibrateSeaLevelPressureHpa(measuredHpa, knownMdpl)
        val computedAlt = GeoMath.pressureToAltitudeMeters(measuredHpa, qnh)
        assertEquals(knownMdpl, computedAlt, 0.5)
    }
}
