package com.terrapath.app.domain.gis

import com.terrapath.app.domain.model.TrackPoint

sealed class FilterDecision {
    data object Accepted : FilterDecision()
    data class Rejected(val reason: String) : FilterDecision()
}

/**
 * Filters forest-canopy GNSS noise & duplicate provider callbacks by discarding readings with:
 * - horizontal accuracy >= 25 meters
 * - duplicate timestamps (< 1.5 seconds apart from previous accepted point)
 * - displacement < 3.5 meters from previous accepted point
 * - physically impossible hiking teleportation jumps (> 18 m/s ≈ 65 km/h)
 */
class TrackPointFilter(
    private val maxAccuracyMeters: Float = DEFAULT_MAX_ACCURACY_METERS,
    private val minDisplacementMeters: Double = DEFAULT_MIN_DISPLACEMENT_METERS
) {
    fun evaluate(candidate: TrackPoint, lastAccepted: TrackPoint?): FilterDecision {
        if (candidate.accuracy <= 0f || candidate.accuracy >= maxAccuracyMeters) {
            return FilterDecision.Rejected(
                "Akurasi GPS rendah (${"%.1f".format(candidate.accuracy)} m >= $maxAccuracyMeters m)"
            )
        }

        if (lastAccepted != null) {
            val dtMs = candidate.timestamp - lastAccepted.timestamp
            if (dtMs in 0 until MIN_TIME_BETWEEN_POINTS_MS) {
                return FilterDecision.Rejected("Titik duplikat terlalu cepat ($dtMs ms)")
            }

            val displacement = GeoMath.haversineDistanceMeters(
                lastAccepted.latitude, lastAccepted.longitude,
                candidate.latitude, candidate.longitude
            )
            if (displacement < minDisplacementMeters) {
                return FilterDecision.Rejected(
                    "Perpindahan terlalu kecil (${"%.1f".format(displacement)} m < $minDisplacementMeters m)"
                )
            }

            if (dtMs > 0L) {
                val impliedSpeedMps = displacement / (dtMs / 1000.0)
                if (impliedSpeedMps > MAX_HIKING_SPEED_MPS && displacement > 50.0) {
                    return FilterDecision.Rejected(
                        "Lonjakan sinyal GPS tidak wajar (${"%.1f".format(impliedSpeedMps)} m/s)"
                    )
                }
            }
        }

        return FilterDecision.Accepted
    }

    companion object {
        const val DEFAULT_MAX_ACCURACY_METERS = 25f
        const val DEFAULT_MIN_DISPLACEMENT_METERS = 3.5
        private const val MIN_TIME_BETWEEN_POINTS_MS = 1_500L
        private const val MAX_HIKING_SPEED_MPS = 18.0
    }
}
