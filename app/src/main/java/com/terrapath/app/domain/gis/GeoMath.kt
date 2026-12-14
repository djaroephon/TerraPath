package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.TrackSummaryStats
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val ELEVATION_HYSTERESIS_METERS = 7.0
    private const val MIN_HORIZONTAL_MOVE_FOR_ELEVATION_METERS = 4.0
    private const val MOVING_SPEED_THRESHOLD_MPS = 0.35

    /**
     * Haversine great-circle distance between two WGS84 coordinates in meters.
     */
    fun haversineDistanceMeters(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Computes aggregated hike statistics from ordered track points, including
     * cumulative Haversine distance, 7m hysteresis-filtered elevation gain (ignoring stationary
     * GPS vertical drift), and moving vs resting time.
     */
    fun computeStats(points: List<TrackPoint>): TrackSummaryStats {
        if (points.isEmpty()) return TrackSummaryStats()

        var totalDistance = 0.0
        var elevationGain = 0.0
        var maxAlt = points.first().altitude
        var minAlt = points.first().altitude
        var referenceAlt = points.first().altitude
        var movingDurationMs = 0L
        var restingDurationMs = 0L

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]

            val segmentDist = haversineDistanceMeters(
                prev.latitude, prev.longitude,
                curr.latitude, curr.longitude
            )
            totalDistance += segmentDist

            maxAlt = max(maxAlt, curr.altitude)
            minAlt = min(minAlt, curr.altitude)

            if (segmentDist >= MIN_HORIZONTAL_MOVE_FOR_ELEVATION_METERS) {
                val altDelta = curr.altitude - referenceAlt
                if (altDelta >= ELEVATION_HYSTERESIS_METERS) {
                    elevationGain += altDelta
                    referenceAlt = curr.altitude
                } else if (altDelta <= -ELEVATION_HYSTERESIS_METERS) {
                    referenceAlt = curr.altitude
                }
            }

            val dtMs = (curr.timestamp - prev.timestamp).coerceAtLeast(0L)
            if (dtMs > 0L) {
                val derivedSpeed = segmentDist / (dtMs / 1000.0)
                val effectiveSpeed = if (curr.speed > 0f) max(curr.speed.toDouble(), derivedSpeed) else derivedSpeed
                if (effectiveSpeed >= MOVING_SPEED_THRESHOLD_MPS && dtMs <= 120_000L) {
                    movingDurationMs += dtMs
                } else {
                    restingDurationMs += dtMs
                }
            }
        }

        val totalDurationMs = (points.last().timestamp - points.first().timestamp).coerceAtLeast(0L)
        val avgMovingSpeed = if (movingDurationMs > 0L) {
            totalDistance / (movingDurationMs / 1000.0)
        } else {
            0.0
        }

        return TrackSummaryStats(
            totalDistanceMeters = totalDistance,
            elevationGainMeters = elevationGain,
            maxAltitudeMeters = maxAlt,
            minAltitudeMeters = minAlt,
            totalDurationMs = totalDurationMs,
            movingDurationMs = movingDurationMs,
            restingDurationMs = restingDurationMs,
            averageMovingSpeedMps = avgMovingSpeed
        )
    }

    fun pressureToAltitudeMeters(
        pressureHpa: Float,
        seaLevelPressureHpa: Float = 1013.25f
    ): Double {
        if (pressureHpa <= 0f || seaLevelPressureHpa <= 0f) return 0.0
        return 44330.0 * (1.0 - (pressureHpa / seaLevelPressureHpa).toDouble().pow(1.0 / 5.255))
    }

    fun calibrateSeaLevelPressureHpa(
        measuredPressureHpa: Float,
        knownAltitudeMeters: Double
    ): Float {
        if (measuredPressureHpa <= 0f) return 1013.25f
        val denominator = (1.0 - knownAltitudeMeters / 44330.0).pow(5.255)
        return if (denominator > 0.0) (measuredPressureHpa / denominator).toFloat() else 1013.25f
    }

    fun azimuthToIndonesianCardinal(degrees: Float): String {
        val normalized = ((degrees % 360f) + 360f) % 360f
        return when {
            normalized >= 337.5f || normalized < 22.5f -> "U"
            normalized < 67.5f -> "TL"
            normalized < 112.5f -> "T"
            normalized < 157.5f -> "TG"
            normalized < 202.5f -> "S"
            normalized < 247.5f -> "BD"
            normalized < 292.5f -> "B"
            else -> "BL"
        }
    }
}
