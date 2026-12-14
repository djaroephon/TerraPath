package com.terrapath.app.ui.map

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terrapath.app.data.map.BaseMapMode
import com.terrapath.app.data.map.MapStyleSpec
import com.terrapath.app.data.map.OfflineMapStyleBuilder
import com.terrapath.app.domain.gis.GpxParserExporter
import com.terrapath.app.domain.gis.NavigationGuidance
import com.terrapath.app.domain.gis.TrailNavigator
import com.terrapath.app.domain.model.OfflineMapPack
import com.terrapath.app.domain.model.RecordingTelemetry
import com.terrapath.app.domain.model.SensorTelemetry
import com.terrapath.app.domain.model.Waypoint
import com.terrapath.app.domain.model.WaypointCategory
import com.terrapath.app.domain.repository.OfflineMapRepository
import com.terrapath.app.domain.repository.WaypointRepository
import com.terrapath.app.service.NavigationTarget
import com.terrapath.app.service.RecordingSessionManager
import com.terrapath.app.service.ReferenceRouteState
import com.terrapath.app.service.SensorTelemetryManager
import com.terrapath.app.service.TrackRecorderService
import com.terrapath.app.util.PhotoCompressionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val sessionManager: RecordingSessionManager,
    private val sensorTelemetryManager: SensorTelemetryManager,
    private val waypointRepository: WaypointRepository,
    offlineMapRepository: OfflineMapRepository,
    private val styleBuilder: OfflineMapStyleBuilder,
    val photoCompressionHelper: PhotoCompressionHelper
) : ViewModel() {

    val telemetry: StateFlow<RecordingTelemetry> = sessionManager.telemetry
    val sensorTelemetry: StateFlow<SensorTelemetry> = sensorTelemetryManager.telemetry
    val referenceRoute: StateFlow<ReferenceRouteState?> = sessionManager.referenceRoute
    val waypointTarget: StateFlow<NavigationTarget.WaypointDestination?> = sessionManager.waypointTarget
    val activeOfflineMap: StateFlow<OfflineMapPack?> = sessionManager.activeOfflineMap

    private val _baseMapMode = MutableStateFlow(BaseMapMode.VECTOR)
    val baseMapMode: StateFlow<BaseMapMode> = _baseMapMode.asStateFlow()

    val savedOfflineMaps: StateFlow<List<OfflineMapPack>> = offlineMapRepository
        .observeOfflineMaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeWaypoints: StateFlow<List<Waypoint>> = telemetry
        .flatMapLatest { state ->
            val trackId = state.activeTrackId
            if (trackId != null) {
                waypointRepository.observeWaypointsForTrack(trackId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Real-time turn-by-turn trail & waypoint navigator combining live GPS + compass heading.
     */
    val navigationGuidance: StateFlow<NavigationGuidance?> = combine(
        telemetry,
        sensorTelemetry,
        referenceRoute,
        waypointTarget
    ) { rec, sensor, refRoute, wptTarget ->
        val lat = sensor.liveLatitude ?: rec.currentPoint?.latitude ?: return@combine null
        val lng = sensor.liveLongitude ?: rec.currentPoint?.longitude ?: return@combine null
        val heading = sensor.effectiveHeadingDegrees

        when {
            wptTarget != null -> TrailNavigator.navigateToPoint(
                targetName = wptTarget.name,
                targetLat = wptTarget.latitude,
                targetLng = wptTarget.longitude,
                currentLat = lat,
                currentLng = lng,
                currentHeadingDeg = heading
            )

            refRoute != null && refRoute.points.isNotEmpty() -> TrailNavigator.navigateAlongRoute(
                routeName = refRoute.name,
                routePoints = refRoute.points,
                currentLat = lat,
                currentLng = lng,
                currentHeadingDeg = heading,
                isBacktrack = refRoute.isBacktrack
            )

            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        sensorTelemetryManager.start()
    }

    fun buildStyle(pack: OfflineMapPack?, mode: BaseMapMode): MapStyleSpec =
        styleBuilder.buildStyle(pack, mode)

    fun setBaseMapMode(mode: BaseMapMode) {
        _baseMapMode.value = mode
        _statusMessage.value = "Tampilan peta: ${mode.label}"
    }

    fun refreshLiveLocation() {
        sensorTelemetryManager.startLiveLocationUpdates()
    }

    fun startRecording(title: String, mountainName: String) {
        TrackRecorderService.start(appContext, title, mountainName)
        _statusMessage.value = "Perekaman jalur dimulai."
    }

    fun pauseRecording() {
        TrackRecorderService.pause(appContext)
    }

    fun resumeRecording() {
        TrackRecorderService.resume(appContext)
    }

    fun stopRecording() {
        TrackRecorderService.stop(appContext)
        _statusMessage.value = "Jalur selesai & otomatis tersimpan ke Peta Offline."
    }

    fun calibrateManualMdpl(knownMdpl: Double) {
        sensorTelemetryManager.calibrateManualAltitude(knownMdpl)
        _statusMessage.value = "MDPL dikalibrasi ke ${knownMdpl.toInt()} mdpl."
    }

    fun resetMdplCalibration() {
        sensorTelemetryManager.resetManualCalibration()
        _statusMessage.value = "Kalibrasi manual direset ke otomatis (satelit GPS)."
    }

    /**
     * Activates Backtrack ("Pandu Pulang") along the currently recorded breadcrumbs in reverse,
     * guiding the hiker step-by-step back to their starting point.
     */
    fun startBacktrackNavigation() {
        val points = telemetry.value.recordedPoints
        if (points.size < 2) {
            val startPt = points.firstOrNull()
            if (startPt != null) {
                sessionManager.setWaypointDestination("Titik Awal", startPt.latitude, startPt.longitude)
                _statusMessage.value = "Navigator aktif: menuju Titik Awal."
            } else {
                _statusMessage.value = "Mulai rekam jalur terlebih dahulu untuk mengaktifkan Pandu Pulang."
            }
            return
        }
        val reversed = points.reversed()
        sessionManager.setReferenceRoute(
            name = "Pandu Pulang (Titik Awal)",
            points = reversed,
            isBacktrack = true
        )
        _statusMessage.value = "Navigator Pandu Pulang aktif! Ikuti panah untuk kembali ke titik awal."
    }

    fun navigateToWaypoint(waypoint: Waypoint) {
        sessionManager.setWaypointDestination(
            name = waypoint.title,
            latitude = waypoint.latitude,
            longitude = waypoint.longitude
        )
        _statusMessage.value = "Navigator mengarah ke '${waypoint.title}'."
    }

    fun stopNavigation() {
        sessionManager.clearWaypointDestination()
        sessionManager.clearReferenceRoute()
        _statusMessage.value = "Navigasi dihentikan."
    }

    fun saveWaypoint(
        title: String,
        category: WaypointCategory,
        notes: String,
        photoPath: String?
    ) {
        val currentState = telemetry.value
        val trackId = currentState.activeTrackId
        if (trackId == null) {
            _statusMessage.value = "Mulai rekam perjalanan dulu untuk menandai titik."
            return
        }

        val lastPoint = currentState.currentPoint
        val sensorState = sensorTelemetry.value
        val lat = sensorState.liveLatitude ?: lastPoint?.latitude ?: activeOfflineMap.value?.centerLat ?: 5.4480
        val lng = sensorState.liveLongitude ?: lastPoint?.longitude ?: activeOfflineMap.value?.centerLng ?: 95.6580
        val alt = sensorState.effectiveAltitudeMeters ?: lastPoint?.altitude ?: 0.0

        viewModelScope.launch {
            val finalPhotoPath = if (!photoPath.isNullOrBlank()) {
                val compressed = photoCompressionHelper.compressInPlace(File(photoPath))
                compressed.absolutePath
            } else {
                null
            }

            waypointRepository.insertWaypoint(
                Waypoint(
                    trackId = trackId,
                    title = title.ifBlank { category.label },
                    category = category,
                    notes = notes,
                    latitude = lat,
                    longitude = lng,
                    altitude = alt,
                    photoPath = finalPhotoPath,
                    timestamp = System.currentTimeMillis()
                )
            )
            _statusMessage.value = "Titik '${title.ifBlank { category.label }}' tersimpan di peta."
        }
    }

    fun importReferenceGpx(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        GpxParserExporter.parse(stream, fallbackName = "Rute GPX")
                    } ?: error("Gagal membuka file GPX.")
                }
            }
            result.onSuccess { parsed ->
                val ok = sessionManager.setReferenceRoute(parsed.name, parsed.trackPoints)
                _statusMessage.value = if (ok) {
                    "Navigator rute '${parsed.name}' (${parsed.trackPoints.size} titik) aktif!"
                } else {
                    "File GPX minimal harus memiliki 2 titik koordinat."
                }
            }.onFailure { err ->
                _statusMessage.value = "Gagal membaca GPX: ${err.message}"
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        if (!telemetry.value.hasActiveSession) {
            sensorTelemetryManager.stop()
        }
        super.onCleared()
    }
}
