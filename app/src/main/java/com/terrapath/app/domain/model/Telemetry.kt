package com.terrapath.app.domain.model

data class RecordingTelemetry(
    val activeTrackId: Long? = null,
    val trackTitle: String = "",
    val mountainName: String = "",
    val status: TrackStatus? = null,
    val currentPoint: TrackPoint? = null,
    val recordedPoints: List<TrackPoint> = emptyList(),
    val totalDistanceMeters: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val maxAltitudeMeters: Double = 0.0,
    val elapsedDurationMs: Long = 0L,
    val movingDurationMs: Long = 0L,
    val restingDurationMs: Long = 0L,
    val latestAccuracyMeters: Float? = null,
    val filteredOutCount: Int = 0,
    val offTrailDistanceMeters: Double? = null,
    val isOffTrailAlertActive: Boolean = false,
    val referenceRouteName: String? = null
) {
    val isRecording: Boolean get() = status == TrackStatus.RECORDING
    val isPaused: Boolean get() = status == TrackStatus.PAUSED
    val hasActiveSession: Boolean get() = activeTrackId != null && status != TrackStatus.COMPLETED
}

data class SensorTelemetry(
    val azimuthDegrees: Float = 0f,
    val cardinalDirection: String = "U",
    val pressureHpa: Float? = null,
    val barometricAltitudeMeters: Double? = null,
    val seaLevelPressureHpa: Float = 1013.25f,
    val hasCompassSensor: Boolean = false,
    val hasBarometerSensor: Boolean = false,
    val liveLatitude: Double? = null,
    val liveLongitude: Double? = null,
    val liveGnssAltitudeMeters: Double? = null,
    val liveAccuracyMeters: Float? = null,
    val liveSpeedMps: Float = 0f,
    val liveGpsBearingDegrees: Float? = null,
    val isBarometerAutoCalibrated: Boolean = false,
    val hasManualCalibration: Boolean = false
) {
    /**
     * Best heading to rotate the user's directional cone on the map:
     * uses magnetometer compass when available, falling back to GPS travel bearing.
     */
    val effectiveHeadingDegrees: Float
        get() = when {
            hasCompassSensor -> azimuthDegrees
            liveGpsBearingDegrees != null -> liveGpsBearingDegrees
            else -> 0f
        }

    /**
     * Best MDPL altitude:
     * Only trusts hardware barometer AFTER it is calibrated (avoids wrong QNH 1013.25 offset).
     * Otherwise uses true-MSL smoothed GNSS satellite altitude.
     */
    val effectiveAltitudeMeters: Double?
        get() = when {
            hasBarometerSensor && isBarometerAutoCalibrated && barometricAltitudeMeters != null ->
                barometricAltitudeMeters
            liveGnssAltitudeMeters != null -> liveGnssAltitudeMeters
            else -> null
        }

    val altitudeSourceLabel: String
        get() = when {
            hasManualCalibration -> "Kalibrasi"
            hasBarometerSensor && isBarometerAutoCalibrated && barometricAltitudeMeters != null -> "Baro"
            liveGnssAltitudeMeters != null -> "GPS"
            else -> "Mencari GPS…"
        }
}
