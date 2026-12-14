package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class TurnDirection(val label: String) {
    STRAIGHT("Lurus ke depan"),
    SLIGHT_RIGHT("Serong kanan"),
    TURN_RIGHT("Belok kanan"),
    SHARP_RIGHT("Belok tajam kanan"),
    SLIGHT_LEFT("Serong kiri"),
    TURN_LEFT("Belok kiri"),
    SHARP_LEFT("Belok tajam kiri"),
    U_TURN("Putar balik"),
    ARRIVED("Sudah tiba di tujuan!")
}

data class NavigationGuidance(
    val targetName: String,
    val isBacktrackMode: Boolean = false,
    val distanceToNextMeters: Double,
    val remainingRouteMeters: Double,
    val remainingElevationGainMeters: Double = 0.0,
    val estimatedTimeRemainingMs: Long = 0L,
    val targetBearingDegrees: Float,
    val relativeTurnDegrees: Float,
    val turnDirection: TurnDirection,
    val isOnTrail: Boolean,
    val offTrailDistanceMeters: Double,
    val targetLat: Double,
    val targetLng: Double
)

object TrailNavigator {

    private const val LOOKAHEAD_METERS = 30.0
    private const val ARRIVAL_THRESHOLD_METERS = 18.0
    private const val ON_TRAIL_TOLERANCE_METERS = 35.0
    private const val NAISMITH_FLAT_SPEED_KMH = 4.0
    private const val NAISMITH_CLIMB_METERS_PER_HOUR = 600.0
    private const val ETA_ELEVATION_HYSTERESIS_METERS = 5.0

    fun computeBearingDegrees(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): Float {
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val dLng = Math.toRadians(toLng - fromLng)

        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        val bearingRad = atan2(y, x)
        return ((Math.toDegrees(bearingRad).toFloat()) + 360f) % 360f
    }

    fun relativeTurnDegrees(currentHeadingDeg: Float, targetBearingDeg: Float): Float {
        var diff = (targetBearingDeg - currentHeadingDeg + 540f) % 360f - 180f
        if (diff == -180f) diff = 180f
        return diff
    }

    fun classifyTurn(relativeDegrees: Float, distanceMeters: Double): TurnDirection {
        if (distanceMeters <= ARRIVAL_THRESHOLD_METERS) return TurnDirection.ARRIVED
        return when {
            relativeDegrees in -22f..22f -> TurnDirection.STRAIGHT
            relativeDegrees in 22f..65f -> TurnDirection.SLIGHT_RIGHT
            relativeDegrees in 65f..125f -> TurnDirection.TURN_RIGHT
            relativeDegrees in 125f..155f -> TurnDirection.SHARP_RIGHT
            relativeDegrees in -65f..-22f -> TurnDirection.SLIGHT_LEFT
            relativeDegrees in -125f..-65f -> TurnDirection.TURN_LEFT
            relativeDegrees in -155f..-125f -> TurnDirection.SHARP_LEFT
            else -> TurnDirection.U_TURN
        }
    }

    /**
     * Estimates hiking duration using Naismith's Rule:
     * 4.0 km/h horizontal walking pace + 1 hour per 600 meters of ascent.
     */
    fun estimateHikingDurationMs(
        distanceMeters: Double,
        elevationGainMeters: Double
    ): Long {
        if (distanceMeters <= ARRIVAL_THRESHOLD_METERS && elevationGainMeters <= 0.0) return 0L
        val horizontalHours = (distanceMeters.coerceAtLeast(0.0) / 1000.0) / NAISMITH_FLAT_SPEED_KMH
        val climbHours = elevationGainMeters.coerceAtLeast(0.0) / NAISMITH_CLIMB_METERS_PER_HOUR
        val totalHours = horizontalHours + climbHours
        return (totalHours * 3_600_000.0).toLong().coerceAtLeast(60_000L)
    }

    fun navigateAlongRoute(
        routeName: String,
        routePoints: List<TrackPoint>,
        currentLat: Double,
        currentLng: Double,
        currentHeadingDeg: Float,
        isBacktrack: Boolean = false
    ): NavigationGuidance? {
        if (routePoints.isEmpty()) return null

        if (routePoints.size == 1) {
            val pt = routePoints.first()
            return navigateToPoint(
                targetName = routeName,
                targetLat = pt.latitude,
                targetLng = pt.longitude,
                currentLat = currentLat,
                currentLng = currentLng,
                currentHeadingDeg = currentHeadingDeg,
                isBacktrack = isBacktrack
            )
        }

        var closestIndex = 0
        var minDistance = Double.MAX_VALUE
        for (i in routePoints.indices) {
            val d = GeoMath.haversineDistanceMeters(
                currentLat, currentLng,
                routePoints[i].latitude, routePoints[i].longitude
            )
            if (d < minDistance) {
                minDistance = d
                closestIndex = i
            }
        }

        val isOnTrail = minDistance <= ON_TRAIL_TOLERANCE_METERS
        var targetIndex = closestIndex
        if (isOnTrail) {
            var accumulated = 0.0
            while (targetIndex < routePoints.lastIndex && accumulated < LOOKAHEAD_METERS) {
                val p1 = routePoints[targetIndex]
                val p2 = routePoints[targetIndex + 1]
                accumulated += GeoMath.haversineDistanceMeters(
                    p1.latitude, p1.longitude,
                    p2.latitude, p2.longitude
                )
                targetIndex++
            }
        }

        val targetPt = routePoints[targetIndex]
        val distToTarget = GeoMath.haversineDistanceMeters(
            currentLat, currentLng,
            targetPt.latitude, targetPt.longitude
        )

        var remaining = minDistance
        var remainingGain = 0.0
        var refAlt = routePoints[closestIndex].altitude
        for (i in closestIndex until routePoints.lastIndex) {
            val p1 = routePoints[i]
            val p2 = routePoints[i + 1]
            remaining += GeoMath.haversineDistanceMeters(
                p1.latitude, p1.longitude,
                p2.latitude, p2.longitude
            )
            val deltaAlt = p2.altitude - refAlt
            if (deltaAlt >= ETA_ELEVATION_HYSTERESIS_METERS) {
                remainingGain += deltaAlt
                refAlt = p2.altitude
            } else if (deltaAlt <= -ETA_ELEVATION_HYSTERESIS_METERS) {
                refAlt = p2.altitude
            }
        }

        val distToFinalEnd = GeoMath.haversineDistanceMeters(
            currentLat, currentLng,
            routePoints.last().latitude, routePoints.last().longitude
        )

        val bearing = computeBearingDegrees(currentLat, currentLng, targetPt.latitude, targetPt.longitude)
        val relativeTurn = relativeTurnDegrees(currentHeadingDeg, bearing)
        val turn = if (closestIndex >= routePoints.lastIndex - 1 && distToFinalEnd <= ARRIVAL_THRESHOLD_METERS) {
            TurnDirection.ARRIVED
        } else {
            classifyTurn(relativeTurn, distToFinalEnd)
        }

        val etaMs = if (turn == TurnDirection.ARRIVED) {
            0L
        } else {
            estimateHikingDurationMs(remaining, remainingGain)
        }

        return NavigationGuidance(
            targetName = routeName,
            isBacktrackMode = isBacktrack,
            distanceToNextMeters = distToTarget,
            remainingRouteMeters = remaining,
            remainingElevationGainMeters = remainingGain,
            estimatedTimeRemainingMs = etaMs,
            targetBearingDegrees = bearing,
            relativeTurnDegrees = relativeTurn,
            turnDirection = turn,
            isOnTrail = isOnTrail,
            offTrailDistanceMeters = minDistance,
            targetLat = targetPt.latitude,
            targetLng = targetPt.longitude
        )
    }

    fun navigateToPoint(
        targetName: String,
        targetLat: Double,
        targetLng: Double,
        currentLat: Double,
        currentLng: Double,
        currentHeadingDeg: Float,
        targetAltitudeMeters: Double? = null,
        currentAltitudeMeters: Double? = null,
        isBacktrack: Boolean = false
    ): NavigationGuidance {
        val dist = GeoMath.haversineDistanceMeters(currentLat, currentLng, targetLat, targetLng)
        val bearing = computeBearingDegrees(currentLat, currentLng, targetLat, targetLng)
        val relativeTurn = relativeTurnDegrees(currentHeadingDeg, bearing)
        val turn = classifyTurn(relativeTurn, dist)
        val climb = if (targetAltitudeMeters != null && currentAltitudeMeters != null) {
            (targetAltitudeMeters - currentAltitudeMeters).coerceAtLeast(0.0)
        } else {
            0.0
        }
        val etaMs = if (turn == TurnDirection.ARRIVED) 0L else estimateHikingDurationMs(dist, climb)

        return NavigationGuidance(
            targetName = targetName,
            isBacktrackMode = isBacktrack,
            distanceToNextMeters = dist,
            remainingRouteMeters = dist,
            remainingElevationGainMeters = climb,
            estimatedTimeRemainingMs = etaMs,
            targetBearingDegrees = bearing,
            relativeTurnDegrees = relativeTurn,
            turnDirection = turn,
            isOnTrail = true,
            offTrailDistanceMeters = 0.0,
            targetLat = targetLat,
            targetLng = targetLng
        )
    }
}
