package com.terrapath.app.domain.model

enum class WaypointCategory(val label: String, val markerColorHex: String) {
    POS("Pos", "#00E676"),
    SUMBER_AIR("Sumber Air", "#29B6F6"),
    AREA_CAMP("Area Camp", "#FFB300"),
    PERSIMPANGAN("Persimpangan", "#AB47BC"),
    RAWAN("Rawan", "#FF5252")
}

data class Waypoint(
    val id: Long = 0L,
    val trackId: Long,
    val title: String,
    val category: WaypointCategory,
    val notes: String = "",
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val photoPath: String? = null,
    val timestamp: Long
)
