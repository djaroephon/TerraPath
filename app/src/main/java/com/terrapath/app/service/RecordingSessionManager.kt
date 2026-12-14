package com.terrapath.app.service

import com.terrapath.app.domain.gis.OffTrailDetector
import com.terrapath.app.domain.model.OfflineMapPack
import com.terrapath.app.domain.model.RecordingTelemetry
import com.terrapath.app.domain.model.TrackPoint
import com.terrapath.app.domain.model.Waypoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class ReferenceRouteState(
    val name: String,
    val points: List<TrackPoint>,
    val waypoints: List<Waypoint> = emptyList(),
    val isBacktrack: Boolean = false
)

sealed class NavigationTarget {
    data class WaypointDestination(
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val altitudeMeters: Double? = null
    ) : NavigationTarget()
}

@Singleton
class RecordingSessionManager @Inject constructor(
    val offTrailDetector: OffTrailDetector
) {
    private val _telemetry = MutableStateFlow(RecordingTelemetry())
    val telemetry: StateFlow<RecordingTelemetry> = _telemetry.asStateFlow()

    private val _referenceRoute = MutableStateFlow<ReferenceRouteState?>(null)
    val referenceRoute: StateFlow<ReferenceRouteState?> = _referenceRoute.asStateFlow()

    private val _waypointTarget = MutableStateFlow<NavigationTarget.WaypointDestination?>(null)
    val waypointTarget: StateFlow<NavigationTarget.WaypointDestination?> = _waypointTarget.asStateFlow()

    private val _activeOfflineMap = MutableStateFlow<OfflineMapPack?>(null)
    val activeOfflineMap: StateFlow<OfflineMapPack?> = _activeOfflineMap.asStateFlow()

    fun updateTelemetry(transform: (RecordingTelemetry) -> RecordingTelemetry) {
        _telemetry.update(transform)
    }

    fun resetTelemetry() {
        val currentRefName = _referenceRoute.value?.name
        _telemetry.value = RecordingTelemetry(referenceRouteName = currentRefName)
    }

    fun setReferenceRoute(
        name: String,
        points: List<TrackPoint>,
        waypoints: List<Waypoint> = emptyList(),
        isBacktrack: Boolean = false
    ): Boolean {
        val coords = points.map { it.latitude to it.longitude }
        val loaded = offTrailDetector.loadReferenceRoute(name, coords)
        if (loaded) {
            _waypointTarget.value = null
            _referenceRoute.value = ReferenceRouteState(
                name = name,
                points = points,
                waypoints = waypoints,
                isBacktrack = isBacktrack
            )
            _telemetry.update {
                it.copy(
                    referenceRouteName = name,
                    offTrailDistanceMeters = null,
                    isOffTrailAlertActive = false
                )
            }
        }
        return loaded
    }

    fun setWaypointDestination(
        name: String,
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double? = null
    ) {
        _waypointTarget.value = NavigationTarget.WaypointDestination(
            name = name,
            latitude = latitude,
            longitude = longitude,
            altitudeMeters = altitudeMeters
        )
    }

    fun clearWaypointDestination() {
        _waypointTarget.value = null
    }

    fun clearReferenceRoute() {
        offTrailDetector.clearReferenceRoute()
        _referenceRoute.value = null
        _telemetry.update {
            it.copy(
                referenceRouteName = null,
                offTrailDistanceMeters = null,
                isOffTrailAlertActive = false
            )
        }
    }

    fun setActiveOfflineMap(pack: OfflineMapPack?) {
        _activeOfflineMap.value = pack
    }
}
