package com.terrapath.app.domain.gis

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.LineString
import org.locationtech.jts.operation.distance.DistanceOp
import kotlin.math.cos

data class OffTrailEvaluation(
    val distanceToRouteMeters: Double,
    val consecutiveExceedCount: Int,
    val shouldTriggerAlert: Boolean,
    val isCurrentlyOffTrail: Boolean
)

/**
 * Off-Trail Detector powered by JTS Topology Suite.
 *
 * Projects the reference GPX polyline and incoming hiker coordinates into a local
 * tangent-plane metric space (meters) anchored at the route's midpoint, then computes
 * the exact shortest perpendicular distance to the nearest GPX segment using JTS [DistanceOp].
 *
 * Triggers an off-trail alert only after [consecutiveThreshold] (default: 2) consecutive
 * readings exceed [thresholdMeters] (default: 35 meters) to avoid single-fix forest canopy spikes.
 */
class OffTrailDetector(
    private val thresholdMeters: Double = DEFAULT_OFF_TRAIL_THRESHOLD_METERS,
    private val consecutiveThreshold: Int = DEFAULT_CONSECUTIVE_READINGS
) {
    private val geometryFactory = GeometryFactory()

    private var originLat: Double = 0.0
    private var originLng: Double = 0.0
    private var metersPerDegLng: Double = METERS_PER_DEG_LAT
    private var projectedRoute: LineString? = null
    private var consecutiveOffTrailCount: Int = 0
    private var routeName: String? = null

    val hasReferenceRoute: Boolean
        get() = projectedRoute != null

    val activeRouteName: String?
        get() = routeName

    fun loadReferenceRoute(
        name: String,
        coordinatesLatLng: List<Pair<Double, Double>>
    ): Boolean {
        if (coordinatesLatLng.size < 2) {
            clearReferenceRoute()
            return false
        }

        originLat = coordinatesLatLng.map { it.first }.average()
        originLng = coordinatesLatLng.map { it.second }.average()
        metersPerDegLng = METERS_PER_DEG_LAT * cos(Math.toRadians(originLat))

        val projectedCoords = coordinatesLatLng.map { (lat, lng) ->
            toLocalMetersCoordinate(lat, lng)
        }.toTypedArray()

        projectedRoute = geometryFactory.createLineString(projectedCoords)
        routeName = name
        consecutiveOffTrailCount = 0
        return true
    }

    fun clearReferenceRoute() {
        projectedRoute = null
        routeName = null
        consecutiveOffTrailCount = 0
    }

    fun evaluatePosition(latitude: Double, longitude: Double): OffTrailEvaluation? {
        val route = projectedRoute ?: return null
        val currentPoint = geometryFactory.createPoint(toLocalMetersCoordinate(latitude, longitude))
        val distanceMeters = DistanceOp.distance(currentPoint, route)

        val isExceeding = distanceMeters > thresholdMeters
        if (isExceeding) {
            consecutiveOffTrailCount++
        } else {
            consecutiveOffTrailCount = 0
        }

        val shouldTrigger = consecutiveOffTrailCount >= consecutiveThreshold

        return OffTrailEvaluation(
            distanceToRouteMeters = distanceMeters,
            consecutiveExceedCount = consecutiveOffTrailCount,
            shouldTriggerAlert = shouldTrigger,
            isCurrentlyOffTrail = isExceeding
        )
    }

    private fun toLocalMetersCoordinate(lat: Double, lng: Double): Coordinate {
        val x = (lng - originLng) * metersPerDegLng
        val y = (lat - originLat) * METERS_PER_DEG_LAT
        return Coordinate(x, y)
    }

    companion object {
        const val DEFAULT_OFF_TRAIL_THRESHOLD_METERS = 35.0
        const val DEFAULT_CONSECUTIVE_READINGS = 2
        private const val METERS_PER_DEG_LAT = 111_132.92
    }
}
