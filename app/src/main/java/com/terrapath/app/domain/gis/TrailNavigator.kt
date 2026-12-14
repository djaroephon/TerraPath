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
    val targetBearingDegrees: Float,
    /**
     * Relative angle from the user's current compass heading to the target direction (-180..+180).
     * 0° = straight ahead, +90° = right, -90° = left, ±180° = behind.
     */
    val relativeTurnDegrees: Float,
    val turnDirection: TurnDirection,
    val isOnTrail: Boolean,
    val offTrailDistanceMeters: Double,
    val targetLat: Double,
    val targetLng: Double
)

/**
 * Computes real-time trail navigation guidance:
 * - Bearing from hiker to next lookahead point along a GPX route (or a specific waypoint / backtrack start)
 * - Relative turn arrow angle against live compass azimuth
 * - Remaining distance to destination and friendly Indonesian turn instruction
 */
object TrailNavigator {

    private const val LOOKAHEAD_METERS = 30.0
    private const val ARRIVAL_THRESHOLD_METERS = 18.0
    private const val ON_TRAIL_TOLERANCE_METERS = 35.0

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

    /**
     * Signed turn angle in [-180, +180]:
     * positive = turn right (clockwise), negative = turn left (counter-clockwise).
     */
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
        for (i in closestIndex until routePoints.lastIndex) {
            remaining += GeoMath.haversineDistanceMeters(
                routePoints[i].latitude, routePoints[i].longitude,
                routePoints[i + 1].latitude, routePoints[i + 1].longitude
            )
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

        return NavigationGuidance(
            targetName = routeName,
            isBacktrackMode = isBacktrack,
            distanceToNextMeters = distToTarget,
            remainingRouteMeters = remaining,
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
        isBacktrack: Boolean = false
    ): NavigationGuidance {
        val dist = GeoMath.haversineDistanceMeters(currentLat, currentLng, targetLat, targetLng)
        val bearing = computeBearingDegrees(currentLat, currentLng, targetLat, targetLng)
        val relativeTurn = relativeTurnDegrees(currentHeadingDeg, bearing)
        val turn = classifyTurn(relativeTurn, dist)

        return NavigationGuidance(
            targetName = targetName,
            isBacktrackMode = isBacktrack,
            distanceToNextMeters = dist,
            remainingRouteMeters = dist,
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
