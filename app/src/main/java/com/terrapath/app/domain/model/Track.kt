package com.terrapath.app.domain.model

enum class TrackStatus {
    RECORDING,
    PAUSED,
    COMPLETED
}

data class Track(
    val id: Long = 0L,
    val title: String,
    val mountainName: String,
    val startTime: Long,
    val endTime: Long? = null,
    val totalDistanceMeters: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val maxAltitude: Double = 0.0,
    val status: TrackStatus = TrackStatus.RECORDING
)

data class TrackSummaryStats(
    val totalDistanceMeters: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val maxAltitudeMeters: Double = 0.0,
    val minAltitudeMeters: Double = 0.0,
    val totalDurationMs: Long = 0L,
    val movingDurationMs: Long = 0L,
    val restingDurationMs: Long = 0L,
    val averageMovingSpeedMps: Double = 0.0
)
