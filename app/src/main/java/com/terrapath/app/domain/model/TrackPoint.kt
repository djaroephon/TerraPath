package com.terrapath.app.domain.model

data class TrackPoint(
    val id: Long = 0L,
    val trackId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val accuracy: Float,
    val speed: Float,
    val timestamp: Long
)
